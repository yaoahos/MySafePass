package com.yaoahos.mysafepass.android.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest

@Serializable
data class GitHubAsset(
    val name: String = "",
    @SerialName("browser_download_url") val downloadUrl: String = "",
    val size: Long = 0,
    /** GitHub Release API 提供 `sha256:<hex>`；Gitee 的 Release API 不提供。 */
    val digest: String = ""
)

@Serializable
data class GitHubRelease(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    @SerialName("published_at") val publishedAt: String = "",
    /** Gitee 用 `created_at` 表示发布时间。 */
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val assets: List<GitHubAsset> = emptyList()
)

/**
 * 检查更新的失败原因。
 *
 * 与桌面端 `UpdateFailure` 一一对应：每种原因都有自己的提示语，
 * 不要再用「检查更新失败，请检查网络后重试」把限流、404、服务端故障混成一句。
 */
sealed class UpdateException(message: String) : Exception(message)

/** GitHub 限流（未登录每 IP 每小时 60 次）。[resetEpoch] 是可重试的 Unix 秒，拿不到时为空。 */
class RateLimitedException(val resetEpoch: Long? = null) : UpdateException("更新检查已被限制")

/** 仓库里还没有发布过正式版本（HTTP 404）。 */
class NoReleaseException : UpdateException("还没有可更新的版本")

/** 更新服务返回了 4xx/5xx（除限流与 404 外）。 */
class UpdateUnavailableException(val status: Int) : UpdateException("更新服务暂时不可用：HTTP $status")

/** 返回内容不是预期的 JSON，多半被代理或认证页改写了。 */
class BadPayloadException : UpdateException("更新服务返回内容异常")

/** 下载安装包失败（地址不合法、被劫持、内容不像 APK）。消息可直接展示给用户。 */
class UpdateDownloadException(message: String) : UpdateException(message)

/** 通过 Gitee / GitHub Releases 检查并下载新版本；首选渠道失败自动回退。 */
object GitHubUpdater {
    const val REPO = "yaoahos/MySafePass"
    const val RELEASES_PAGE = "https://github.com/$REPO/releases"

    private const val USER_AGENT = "MySafePass-Android"

    /** 安装包至少这么大；被劫持成错误页时不可能达到。 */
    private const val MIN_APK_BYTES = 512L * 1024L

    /** 下载硬上限，防止恶意服务端用无限流撑爆存储。 */
    private const val MAX_APK_BYTES = 150L * 1024L * 1024L

    /** 最多允许 5 跳重定向，每跳都复核域名。 */
    private const val MAX_REDIRECTS = 5

    /** Release JSON 上限，防止代理/错误页返回无限流。 */
    private const val MAX_JSON_BYTES = 4L * 1024 * 1024

    /**
     * 只允许从 Gitee / GitHub 的白名单域名取安装包；每一跳重定向都复核。
     *
     * `gitee.com` 的 releases/download 会 302 到 `attach_files`，再 302 到
     * `foruda.gitee.com`；GitHub 会 302 到 `release-assets.githubusercontent.com`。
     * 采用精确域名匹配，避免 `https://gitee.com@evil.com` 一类伪装绕过。
     */
    private val ALLOWED_HOSTS = setOf(
        "github.com",
        "api.github.com",
        "objects.githubusercontent.com",
        "github-releases.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "gitee.com",
        "api.gitee.com",
        "foruda.gitee.com"
    )

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /** 按渠道顺序拉取最新版本（单条），首选渠道无发布或没有可用 APK 时自动回退。 */
    fun fetchLatest(channel: UpdateChannel = UpdateChannel.GITHUB, attempts: Int = 3): CheckedRelease {
        var lastError: Exception? = null
        for (ch in UpdateChannel.orderedFrom(channel)) {
            try {
                val release = fetchLatestOne(ch, attempts)
                val apk = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                if (apk == null || !isAllowedDownloadUrl(apk.downloadUrl)) {
                    lastError = UpdateDownloadException("${ch.label} 没有提供可用的安装包")
                    continue
                }
                return CheckedRelease(release, ch)
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: NoReleaseException()
    }

    private fun fetchLatestOne(channel: UpdateChannel, attempts: Int): GitHubRelease {
        val text = fetchWithRetry(channel.api, attempts)
        return runCatching { json.decodeFromString<GitHubRelease>(text) }
            .getOrElse { throw BadPayloadException() }
    }

    /** 拉取发布列表（更新日志用），首选渠道失败自动回退。 */
    fun fetchReleases(channel: UpdateChannel = UpdateChannel.GITHUB, attempts: Int = 3): List<GitHubRelease> {
        var lastError: Exception? = null
        for (ch in UpdateChannel.orderedFrom(channel)) {
            try {
                val text = fetchWithRetry(ch.releasesApi, attempts)
                val list = runCatching { json.decodeFromString<List<GitHubRelease>>(text) }
                    .getOrElse { throw BadPayloadException() }
                if (list.isNotEmpty()) return list
                lastError = NoReleaseException()
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: NoReleaseException()
    }

    /**
     * 网络抖动重试两三次就够；限流、404、4xx/5xx、内容异常都不重试——
     * 重试不会变好，只会多烧一份配额。
     */
    private fun fetchWithRetry(url: String, attempts: Int): String {
        var lastError: Exception? = null
        for (attempt in 1..attempts) {
            try {
                return requestBody(url)
            } catch (e: UpdateException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                if (attempt < attempts) {
                    // 700ms → 1400ms，给网络栈一点时间把 DNS/连接准备好。
                    Thread.sleep(700L * attempt)
                }
            }
        }
        throw lastError ?: IllegalStateException("检查更新失败")
    }

    private fun requestBody(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            val code = connection.responseCode
            if (code == 404) {
                connection.errorStream?.close()
                throw NoReleaseException()
            }
            if (code == 403 || code == 429) {
                val reset = connection.getHeaderField("X-RateLimit-Reset")?.trim()?.toLongOrNull()
                connection.errorStream?.close()
                throw RateLimitedException(reset)
            }
            if (code !in 200..299) {
                // 不回显/记录服务端响应体：内容不可信，且可能被代理改写成大段 HTML。
                connection.errorStream?.close()
                throw UpdateUnavailableException(code)
            }
            return readLimited(connection.inputStream, MAX_JSON_BYTES)
        } finally {
            connection.disconnect()
        }
    }

    private fun readLimited(input: InputStream, maxBytes: Long): String {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(32 * 1024)
        var total = 0L
        input.use { stream ->
            while (true) {
                val read = stream.read(buffer)
                if (read <= 0) break
                total += read
                if (total > maxBytes) throw BadPayloadException()
                out.write(buffer, 0, read)
            }
        }
        return out.toString(Charsets.UTF_8.name())
    }

    fun releaseNotes(releases: List<GitHubRelease>, limit: Int = 10): List<ReleaseNote> =
        releases
            .filter { !it.draft && !it.prerelease && it.tagName.isNotBlank() }
            .take(limit)
            .map { release ->
                val version = normalize(release.tagName)
                ReleaseNote(
                    version = version,
                    name = release.name.ifBlank { "MySafePass $version" },
                    notes = release.body.trim(),
                    date = publishedDate(release).take(10).replace('-', '/')
                )
            }

    fun toUpdateInfo(
        release: GitHubRelease,
        channel: UpdateChannel = UpdateChannel.GITHUB
    ): UpdateInfo {
        val version = normalize(release.tagName)
        val apk = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
        return UpdateInfo(
            version = version,
            tag = release.tagName,
            name = release.name.ifBlank { "MySafePass $version" },
            notes = release.body.trim(),
            apkUrl = apk?.downloadUrl.orEmpty(),
            apkDigest = apk?.digest.orEmpty(),
            // Gitee 的 Release API 不返回 html_url，按渠道拼接发布页。
            pageUrl = release.htmlUrl.ifBlank { "${channel.pageBase}/releases/tag/${release.tagName}" },
            size = apk?.size ?: 0L,
            channel = channel
        )
    }

    private fun publishedDate(release: GitHubRelease): String =
        release.publishedAt.ifBlank { release.createdAt }

    /**
     * 下载安装包。
     *
     * 校验链：
     * 1. 地址必须 https 且落在 Gitee / GitHub 白名单域名；重定向逐跳复核，不跟随到第三方；
     * 2. 流式下载并限额，头两字节必须是 ZIP（APK 就是 zip）；
     * 3. GitHub 资产额外逐字节比对 SHA-256 与大小；Gitee API 不提供 digest/size，
     *    依赖白名单与 [verifyDownloadedApk] 的包名、签名、防降级校验。
     */
    fun download(info: UpdateInfo, target: File, onProgress: (Int) -> Unit) {
        var currentUrl = info.apkUrl
        requireDownloadUrl(currentUrl)
        val expectedHash = sha256FromDigest(info.apkDigest)
        if (info.channel == UpdateChannel.GITHUB && expectedHash == null) {
            throw UpdateDownloadException("更新源未提供安装包校验值，请到下载页手动安装")
        }
        val expectedSize = info.size.takeIf { it > 0 }
        if (expectedSize != null && expectedSize > MAX_APK_BYTES) {
            throw UpdateDownloadException("安装包大小信息异常，已取消下载")
        }

        var redirects = 0
        var connection: HttpURLConnection? = null
        try {
            while (true) {
                val url = URL(currentUrl)
                connection = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20_000
                    readTimeout = 60_000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", USER_AGENT)
                    setRequestProperty("Accept", "application/octet-stream")
                }
                val code = connection.responseCode
                if (code in 300..399) {
                    val location = connection.getHeaderField("Location")
                        ?: throw UpdateDownloadException("下载地址被重定向但没有目标")
                    val next = URL(url, location).toString()
                    connection.disconnect()
                    connection = null
                    if (++redirects > MAX_REDIRECTS) {
                        throw UpdateDownloadException("下载地址重定向次数过多")
                    }
                    requireDownloadUrl(next)
                    currentUrl = next
                    continue
                }
                if (code !in 200..299) throw UpdateDownloadException("下载失败，HTTP $code")

                val total = connection.contentLengthLong.takeIf { it > 0 }
                val md = MessageDigest.getInstance("SHA-256")
                target.parentFile?.mkdirs()
                var downloaded = 0L
                var lastPercent = -1
                connection.inputStream.use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            downloaded += read
                            if (downloaded > MAX_APK_BYTES ||
                                (expectedSize != null && downloaded > expectedSize)
                            ) {
                                throw UpdateDownloadException("安装包大小异常，已取消下载")
                            }
                            md.update(buffer, 0, read)
                            output.write(buffer, 0, read)
                            if (total != null) {
                                val percent = ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    onProgress(percent)
                                }
                            }
                        }
                        output.flush()
                    }
                }
                val actualHash = md.digest().joinToString("") { byte ->
                    (byte.toInt() and 0xff).toString(16).padStart(2, '0')
                }
                if (downloaded < MIN_APK_BYTES || !looksLikeZip(target)) {
                    throw UpdateDownloadException("安装包校验失败，已取消下载")
                }
                if (expectedHash != null && actualHash != expectedHash) {
                    throw UpdateDownloadException("安装包校验失败，已取消下载")
                }
                if (expectedSize != null && downloaded != expectedSize) {
                    throw UpdateDownloadException("安装包校验失败，已取消下载")
                }
                onProgress(100)
                break
            }
        } catch (e: Exception) {
            target.delete()
            throw e
        } finally {
            connection?.disconnect()
        }
    }

    /** 只有 https 且精确命中 [ALLOWED_HOSTS] 的地址才放行；下载的每一跳都要过这一关。 */
    internal fun isAllowedDownloadUrl(url: String): Boolean = runCatching {
        val uri = URI.create(url)
        uri.scheme?.equals("https", ignoreCase = true) == true &&
            ALLOWED_HOSTS.any { uri.host?.equals(it, ignoreCase = true) == true }
    }.getOrDefault(false)

    private fun requireDownloadUrl(url: String) {
        if (!isAllowedDownloadUrl(url)) throw UpdateDownloadException("安装包地址无效")
    }

    private fun sha256FromDigest(digest: String): String? {
        if (!digest.startsWith("sha256:")) return null
        val hex = digest.removePrefix("sha256:")
        if (hex.length != 64 || hex.any { it !in '0'..'9' && it !in 'a'..'f' && it !in 'A'..'F' }) {
            return null
        }
        return hex.lowercase()
    }

    private fun looksLikeZip(file: File): Boolean = runCatching {
        file.inputStream().use { input ->
            val head = ByteArray(2)
            input.read(head) == 2 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte()
        }
    }.getOrDefault(false)

    fun isNewer(candidate: String, current: String): Boolean = compare(candidate, current) > 0

    fun normalize(version: String): String =
        version.trim().removePrefix("v").removePrefix("V").ifBlank { version.trim() }

    /**
     * 下载完成后核对安装包：包名必须一致，签名证书必须与当前应用相同。
     *
     * 系统安装时也会校验签名，但那一步的报错是「应用未安装」这种无信息量的结果；
     * 这里提前拦下，能明确告诉用户包不对。签名不一致通常意味着资产被替换过。
     *
     * @return 校验失败的原因；通过时返回 null。
     */
    fun verifyDownloadedApk(context: Context, file: File): String? {
        val pm = context.packageManager
        // API 28 起才有 GET_SIGNING_CERTIFICATES；26/27 只能读已废弃的 signatures 字段。
        @Suppress("DEPRECATION")
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val archive = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    file.absolutePath,
                    PackageManager.PackageInfoFlags.of(flags.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(file.absolutePath, flags)
            }
        }.getOrNull() ?: return "下载的安装包无法解析，请重试"

        if (archive.packageName != context.packageName) {
            return "下载的安装包不是本应用，已丢弃"
        }

        val current = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(flags.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, flags)
            }
        }.getOrNull() ?: return "无法读取本应用签名，已丢弃该安装包"

        // 防降级：同一把签名的旧包也能通过系统安装，但这里必须拒绝。
        // minSdk 26，longVersionCode 从 API 28 才有，低版本回退到 versionCode。
        fun PackageInfo.versionCodeCompat(): Long =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) longVersionCode
            else @Suppress("DEPRECATION") versionCode.toLong()
        if (archive.versionCodeCompat() <= current.versionCodeCompat()) {
            return "下载的安装包版本不高于当前版本，已丢弃"
        }

        val mine = current.primarySignature() ?: return "无法读取本应用签名，已丢弃该安装包"
        val theirs = archive.primarySignature() ?: return "无法读取下载包的签名，已丢弃"

        return if (mine.contentEquals(theirs)) null else "下载的安装包签名与本应用不一致，已丢弃"
    }

    /**
     * 取主签名。`signingInfo` 是 API 28 才有的字段，minSdk 26 上直接读会抛 NoSuchFieldError，
     * 所以在 Android 8.x 上回退到已废弃但仍可用的 `signatures`。
     */
    @Suppress("DEPRECATION")
    private fun PackageInfo.primarySignature(): ByteArray? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
        } else {
            signatures?.firstOrNull()?.toByteArray()
        }

    private fun compare(a: String, b: String): Int {
        val left = numbers(a)
        val right = numbers(b)
        val size = maxOf(left.size, right.size)
        for (index in 0 until size) {
            val l = left.getOrElse(index) { 0 }
            val r = right.getOrElse(index) { 0 }
            if (l != r) return l.compareTo(r)
        }
        return 0
    }

    private fun numbers(version: String): List<Int> =
        normalize(version)
            .split('.', '-', '+', ' ')
            .mapNotNull { part -> part.takeWhile { it.isDigit() }.toIntOrNull() }
}
