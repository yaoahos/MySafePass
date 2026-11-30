package com.yaoahos.mysafepass.core.sync

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.providers.BasicAuthCredentials
import io.ktor.client.plugins.auth.providers.basic
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLBuilder
import io.ktor.http.Url
import io.ktor.http.appendPathSegments
import io.ktor.http.contentType
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

@Serializable
data class WebDavConfig(
    var baseUrl: String = "",
    var username: String = "",
    var password: String = "",
    var remoteDir: String = "MySafePass",
    var enabled: Boolean = false,
    /** 用户明确确认后才允许公网明文 HTTP；Basic 凭据在链路上等同明文。 */
    var allowInsecureHttp: Boolean = false
) {
    fun normalizedBaseUrl(): String = baseUrl.trim().trimEnd('/') + "/"

    fun normalizedDir(): String = remoteDir.trim().trim('/').ifBlank { "MySafePass" }

    /** 兜底净化：非法键返回空串，拼出的文件名不会含 ../ 。 */
    private fun safeKey(key: String): String {
        val prefix = key.firstOrNull() ?: return ""
        if (prefix != 'v' && prefix != 'k') return ""
        val hex = key.substring(1).filter { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }.take(16)
        return if (hex.length == 16) "$prefix$hex" else ""
    }


    /** 每个密码库一个云端文件：MySafePass-<ASCII 键>.spv，避免中文文件名与多库互相覆盖。 */
    fun remotePath(vaultKey: String): String = "${normalizedDir()}/MySafePass-${safeKey(vaultKey)}.spv"

    /** 云端密码库清单（key → 显示名）。 */
    fun manifestPath(): String = "${normalizedDir()}/MySafePass-index.json"

    fun isConfigured(): Boolean =
        baseUrl.startsWith("http://") || baseUrl.startsWith("https://")
}

class WebDavException(message: String, val status: Int? = null) : Exception(message)

/** 远端文件的轻量元数据，用于判断“云端是否被别的设备改过”，避免每次都全量下载。 */
data class RemoteStat(
    val lastModified: Long,
    val size: Long,
    val etag: String?
)

/** 目录列举出来的一个文件。 */
data class RemoteEntry(val name: String)

private const val MAX_VAULT_BYTES = 64L * 1024 * 1024
private const val MAX_LIST_BYTES = 2L * 1024 * 1024

/** 云端清单只应很小；超过这个大小视为异常响应，避免把整块内存交给服务端。 */
const val MAX_MANIFEST_BYTES = 2L * 1024 * 1024

class WebDavClient(
    private val config: WebDavConfig,
    engine: HttpClientEngine
) {
    /**
     * 只对用户配置的主机附带 Basic 凭据。
     * 之前是无条件 `sendWithoutRequest { true }`，一旦服务器 3xx 跳到别的主机，
     * ktor 会把用户名密码重新附加过去，等于把凭据送给第三方。
     */
    private val authHost: String = runCatching { Url(config.baseUrl).host }.getOrDefault("")

    private val client = HttpClient(engine) {
        expectSuccess = false
        followRedirects = true
        install(Auth) {
            basic {
                credentials {
                    BasicAuthCredentials(config.username, config.password)
                }
                sendWithoutRequest { request ->
                    authHost.isNotBlank() && request.url.host.equals(authHost, ignoreCase = true)
                }
            }
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 60_000
            connectTimeoutMillis = 20_000
            socketTimeoutMillis = 60_000
        }
    }

    suspend fun test() {
        val response = client.request(url("")) {
            method = HttpMethod("PROPFIND")
            header("Depth", "0")
            contentType(ContentType.Application.Xml)
            setBody(PROPFIND_BODY)
        }
        when (response.status.value) {
            in 200..299 -> Unit
            401, 403 -> throw WebDavException("认证失败，请检查用户名和密码", response.status.value)
            404 -> throw WebDavException("服务器地址或远程目录不存在", 404)
            // 绝不回显服务端返回体：其内容不可信，可能含脚本/链接或泄露服务端信息。
            else -> throw WebDavException(
                "连接失败（HTTP ${response.status.value}），请检查服务器地址或稍后重试",
                response.status.value
            )
        }
    }

    suspend fun get(path: String, maxBytes: Long = MAX_VAULT_BYTES): ByteArray? {
        var lastStatus = 0
        repeat(2) { attempt ->
            val response = client.request(url(path)) {
                method = HttpMethod.Get
                header(HttpHeaders.Accept, "*/*")
                header(HttpHeaders.UserAgent, "MySafePass-Android/1.0")
            }
            lastStatus = response.status.value
            when {
                response.status == HttpStatusCode.NotFound -> return null
                response.status == HttpStatusCode.Conflict -> {
                    // Some WebDAV servers (notably 坚果云) answer GET for a not-yet-created
                    // vault with 409 instead of 404. Distinguish that from a real path
                    // conflict (usually a same-named collection) with a cheap HEAD probe.
                    val exists = runCatching { exists(path) }.getOrDefault(false)
                    if (!exists) return null
                    throw WebDavException(
                        "下载失败（HTTP 409）：远端路径存在冲突，通常是同名目录。" +
                            "请在 WebDAV 中删除该目录，或更换远程目录后重试",
                        409
                    )
                }
                response.status.value in 200..299 -> {
                    val bytes = response.readLimitedBytes(maxBytes)
                    if (bytes.isEmpty()) {
                        throw WebDavException("下载失败：服务器返回了空文件", lastStatus)
                    }
                    return bytes
                }
                response.status.value in 500..599 && attempt == 0 -> delay(600)
                response.status.value == 401 || response.status.value == 403 ->
                    throw WebDavException("WebDAV 认证失败，请检查用户名、密码或应用专用密码", lastStatus)
                // 服务端 body / Location 都不可信，只保留状态码与固定中文提示。
                else -> throw WebDavException(
                    "下载失败（HTTP $lastStatus），请检查远程目录或稍后重试",
                    lastStatus
                )
            }
        }
        throw WebDavException("下载失败（HTTP $lastStatus），服务器暂时不可用，请稍后重试", lastStatus)
    }

    suspend fun exists(path: String): Boolean {
        val response = client.request(url(path)) { method = HttpMethod.Head }
        return response.status.value in 200..299
    }

    /**
     * 读取远端文件的 Last-Modified / Content-Length / ETag。
     * 服务器未返回这些头时对应字段为 0 / -1 / null，调用方应把 lastModified 为 0 视为“无法判断是否变化”。
     */
    suspend fun stat(path: String): RemoteStat? {
        val response = client.request(url(path)) { method = HttpMethod.Head }
        if (response.status.value !in 200..299) return null
        val lastModified = response.headers[HttpHeaders.LastModified]?.let(::parseHttpDate) ?: 0L
        val size = response.headers[HttpHeaders.ContentLength]?.toLongOrNull() ?: -1L
        return RemoteStat(lastModified, size, response.headers[HttpHeaders.ETag])
    }

    private fun parseHttpDate(value: String): Long = runCatching {
        ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()
    }.getOrElse {
        runCatching { Instant.parse(value).toEpochMilli() }.getOrDefault(0L)
    }

    suspend fun put(path: String, bytes: ByteArray) = putIfMatch(path, bytes, null)

    /** 带 If-Match 的条件写：多设备共用清单时避免后写者覆盖先写者的条目。 */
    suspend fun putIfMatch(path: String, bytes: ByteArray, etag: String?) {
        ensureParent(path)
        val response = client.request(url(path)) {
            method = HttpMethod.Put
            contentType(ContentType.Application.OctetStream)
            if (!etag.isNullOrBlank()) header(HttpHeaders.IfMatch, etag)
            setBody(bytes)
        }
        if (response.status.value !in 200..299) {
            throw WebDavException(
                "上传失败（HTTP ${response.status.value}），请检查远程目录权限或稍后重试",
                response.status.value
            )
        }
    }

    suspend fun delete(path: String) {
        val response = client.request(url(path)) { method = HttpMethod.Delete }
        if (response.status.value !in 200..299 && response.status != HttpStatusCode.NotFound) {
            throw WebDavException("删除失败（HTTP ${response.status.value}）", response.status.value)
        }
    }

    suspend fun ensureParent(path: String) {
        val segments = path.split('/').filter { it.isNotBlank() }.dropLast(1)
        var current = ""
        for (segment in segments) {
            current = if (current.isBlank()) segment else "$current/$segment"
            mkcol(current)
        }
    }

    private suspend fun mkcol(path: String) {
        val response = client.request(url(path)) { method = HttpMethod("MKCOL") }
        when (response.status.value) {
            in 200..299 -> Unit
            405 -> Unit
            401, 403 -> throw WebDavException("没有创建目录的权限", response.status.value)
            else -> throw WebDavException(
                "创建目录失败（HTTP ${response.status.value}），请检查远程目录权限或稍后重试",
                response.status.value
            )
        }
    }

    /**
     * 列出目录下的文件（PROPFIND Depth 1）。清单文件缺失时用它兜底，
     * 这样按名称命名的云端文件也能被「从云端恢复」发现。
     */
    suspend fun list(path: String): List<RemoteEntry> {
        val response = client.request(url(path)) {
            method = HttpMethod("PROPFIND")
            header("Depth", "1")
            contentType(ContentType.Application.Xml)
            setBody(LIST_BODY)
        }
        when (response.status.value) {
            in 200..299 -> Unit
            401, 403 -> throw WebDavException("认证失败，请检查用户名和密码", response.status.value)
            404 -> return emptyList()
            else -> throw WebDavException(
                "列举云目录失败（HTTP ${response.status.value}）",
                response.status.value
            )
        }
        val text = response.readLimitedBytes(MAX_LIST_BYTES).toString(Charsets.UTF_8)
        val entries = mutableListOf<RemoteEntry>()
        HREF.findAll(text).forEach { match ->
            val href = match.groupValues[1]
            if (href.endsWith("/")) return@forEach
            val name = href.substringAfterLast('/').ifBlank { return@forEach }
            entries += RemoteEntry(name = name)
        }
        return entries
    }

    /**
     * 流式读取并强制上限：恶意或故障服务端不能用超长响应/分块传输撑爆内存。
     * 同时检查 Content-Length 与累计读取量，任一超限立即中止。
     */
    private suspend fun HttpResponse.readLimitedBytes(maxBytes: Long): ByteArray {
        val declared = headers[HttpHeaders.ContentLength]?.toLongOrNull()
        if (declared != null && declared > maxBytes) {
            throw WebDavException("服务器响应过大，已取消下载", status.value)
        }
        val channel = bodyAsChannel()
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val read = channel.readAvailable(buffer, 0, buffer.size)
            if (read < 0) break
            if (read == 0) continue
            total += read
            if (total > maxBytes) throw WebDavException("服务器响应过大，已取消下载", status.value)
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    fun close() {
        client.close()
    }

    private fun url(path: String): String {
        val base = config.baseUrl.trim()
        if (base.startsWith("http://", ignoreCase = true)) {
            val host = runCatching { Url(base).host }.getOrDefault("")
            val local = host.equals("localhost", true) || host == "127.0.0.1" || host == "::1"
            if (!local && !config.allowInsecureHttp) {
                throw IllegalArgumentException("WebDAV 服务器必须使用 HTTPS；如确需明文 HTTP，请在设置中确认风险")
            }
        }
        val builder = URLBuilder(config.normalizedBaseUrl())
        path.split('/').filter { it.isNotBlank() }.forEach { segment ->
            // "." / ".." 段即使混进来也当普通文件名，不能被标准化成目录穿越。
            builder.appendPathSegments(if (segment == "." || segment == "..") "%2E" else segment)
        }
        return builder.buildString()
    }

    companion object {
        private const val PROPFIND_BODY =
            "<?xml version=\"1.0\" encoding=\"utf-8\"?><D:propfind xmlns:D=\"DAV:\"><D:prop><D:resourcetype/></D:prop></D:propfind>"

        private const val LIST_BODY =
            "<?xml version=\"1.0\" encoding=\"utf-8\"?><D:propfind xmlns:D=\"DAV:\"><D:prop>" +
                "<D:resourcetype/><D:getcontentlength/><D:getlastmodified/></D:prop></D:propfind>"

        private val HREF = Regex("<[Dd]:href>([^<]+)</[Dd]:href>")
    }
}
