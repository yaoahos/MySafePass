package com.yaoahos.mysafepass.core.crypto

import com.yaoahos.mysafepass.core.io.AtomicFiles
import com.yaoahos.mysafepass.core.json.AppJson
import com.yaoahos.mysafepass.core.model.Vault
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.file.Files
import java.nio.file.Path
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

class WrongPasswordException : Exception("主密码错误，或数据库文件已损坏")
class VaultFormatException(message: String) : Exception(message)

/**
 * 加密保险库容器，当前格式 v1（magic `SPV1`）。`version` 是头部里的显式字段，后续格式演进按它分派。
 *
 * 文件结构（大端）：
 *   magic(4) | version(4) | kdf_id(4) | m/t/p(4×3) | salt_len | salt
 *   | wrapped_len | wrapped_dek | payload_len | payload
 *
 * - KDF 固定 Argon2id 64 MiB / t=3 / p=1；头中参数必须逐项等于固定值，否则拒绝。
 * - salt 固定 16 字节，wrapped_dek 固定 60 字节，payload 至少 28 字节（IV + tag）。
 * - DEK 包裹的 AAD = KDF 头；payload 的 AAD = 整个头（含 salt、wrapped、长度声明）。
 *   任何头字段被替换都会让解密失败。
 * - magic、版本号、KDF、参数与长度都要校验：magic/KDF/参数不符视为无效文件，未知版本报「不支持」。
 */
class VaultContainer private constructor(
    var vault: Vault,
    private val dek: SecretKey,
    private var salt: ByteArray,
    private var wrappedDek: ByteArray
) {
    val contentKey: SecretKey
        get() {
            if (vault.contentKey.isBlank()) {
                vault.contentKey = Crypto.toBase64(Crypto.randomBytes(32))
            }
            return SecretKeySpec(Crypto.fromBase64(vault.contentKey), "AES")
        }

    /** 写盘时使用的容器版本号。 */
    fun version(): Int = VERSION

    fun toBytes(): ByteArray {
        ensureContentKey()
        val json = AppJson.instance.encodeToString(Vault.serializer(), vault).toByteArray(Charsets.UTF_8)
        val plain = try {
            gzip(json)
        } finally {
            json.fill(0)
        }
        val aad = payloadAad(salt, wrappedDek, IV_BYTES + plain.size + TAG_BYTES)
        val payload = try {
            Crypto.encrypt(dek, plain, aad)
        } finally {
            plain.fill(0)
        }
        val out = ByteArrayOutputStream()
        DataOutputStream(out).use { data ->
            data.write(kdfHeader())
            data.writeInt(salt.size)
            data.write(salt)
            data.writeInt(wrappedDek.size)
            data.write(wrappedDek)
            data.writeInt(payload.size)
            data.write(payload)
        }
        return out.toByteArray()
    }

    fun saveTo(path: Path) {
        AtomicFiles.writeAtomic(path, toBytes())
    }

    /** 修改主密码：生成新 salt 重新包裹同一个 DEK（payload 不动）。 */
    fun changePassword(newPassword: CharArray): VaultContainer {
        val newSalt = Crypto.randomBytes(SALT_BYTES)
        val newKek = deriveKek(newPassword, newSalt)
        val newWrapped = Crypto.wrapDek(newKek, dek, kdfHeader())
        return VaultContainer(vault, dek, newSalt, newWrapped)
    }

    fun withVault(newVault: Vault): VaultContainer =
        VaultContainer(newVault, dek, salt, wrappedDek)

    fun ensureContentKey() {
        if (vault.contentKey.isBlank()) {
            vault.contentKey = Crypto.toBase64(Crypto.randomBytes(32))
        }
    }

    companion object {
        private val MAGIC = byteArrayOf('S'.code.toByte(), 'P'.code.toByte(), 'V'.code.toByte(), '1'.code.toByte())
        private const val VERSION = 1
        private const val KDF_ARGON2ID = 2

        /** 解压后的明文上限，防压缩炸弹。 */
        private const val MAX_PLAINTEXT_BYTES = 256 * 1024 * 1024
        private const val SALT_BYTES = 16
        /** 单个库文件的密文上限，防止伪造头部把内存撑爆。 */
        private const val MAX_PAYLOAD_BYTES = 64 * 1024 * 1024
        private const val IV_BYTES = 12
        private const val TAG_BYTES = 16
        private const val WRAPPED_DEK_BYTES = IV_BYTES + 32 + TAG_BYTES

        /** KDF 头（AAD 的一部分）：magic + version + kdf_id + m/t/p。 */
        private fun kdfHeader(): ByteArray {
            val out = ByteArrayOutputStream(24)
            DataOutputStream(out).use { data ->
                data.write(MAGIC)
                data.writeInt(VERSION)
                data.writeInt(KDF_ARGON2ID)
                data.writeInt(Crypto.ARGON2_M_COST_KIB)
                data.writeInt(Crypto.ARGON2_T_COST)
                data.writeInt(Crypto.ARGON2_P_COST)
            }
            return out.toByteArray()
        }

        /** payload 完整头 AAD：KDF 头 + 所有长度字段与 salt/wrapped。 */
        private fun payloadAad(salt: ByteArray, wrapped: ByteArray, payloadLen: Int): ByteArray {
            val out = ByteArrayOutputStream()
            DataOutputStream(out).use { data ->
                data.write(kdfHeader())
                data.writeInt(salt.size)
                data.write(salt)
                data.writeInt(wrapped.size)
                data.write(wrapped)
                data.writeInt(payloadLen)
            }
            return out.toByteArray()
        }

        private fun deriveKek(password: CharArray, salt: ByteArray): SecretKey =
            Crypto.deriveKeyArgon2id(
                password,
                salt,
                Crypto.ARGON2_M_COST_KIB,
                Crypto.ARGON2_T_COST,
                Crypto.ARGON2_P_COST
            )

        fun create(vault: Vault, password: CharArray): VaultContainer {
            val salt = Crypto.randomBytes(SALT_BYTES)
            val kek = deriveKek(password, salt)
            val dek = SecretKeySpec(Crypto.randomBytes(32), "AES")
            val wrapped = Crypto.wrapDek(kek, dek, kdfHeader())
            if (vault.contentKey.isBlank()) {
                vault.contentKey = Crypto.toBase64(Crypto.randomBytes(32))
            }
            return VaultContainer(vault, dek, salt, wrapped)
        }

        fun open(path: Path, password: CharArray): VaultContainer =
            open(Files.readAllBytes(path), password)

        fun open(bytes: ByteArray, password: CharArray): VaultContainer {
            val header = try {
                readHeader(bytes)
            } catch (e: Exception) {
                throw VaultFormatException("无法读取数据库文件：${e.message}")
            }
            val kek = try {
                deriveKek(password, header.salt)
            } catch (e: Exception) {
                throw VaultFormatException("无法读取数据库文件：${e.message}")
            }
            val dek = try {
                Crypto.unwrapDek(kek, header.wrappedDek, kdfHeader())
            } catch (_: Exception) {
                throw WrongPasswordException()
            }
            val aad = payloadAad(header.salt, header.wrappedDek, header.payload.size)
            val sealed = try {
                Crypto.decrypt(dek, header.payload, aad)
            } catch (_: Exception) {
                throw WrongPasswordException()
            }
            val plain = try {
                gunzip(sealed)
            } catch (e: Exception) {
                throw VaultFormatException("数据库内容解压失败：${e.message}")
            } finally {
                sealed.fill(0)
            }
            val vault = try {
                AppJson.instance.decodeFromString(Vault.serializer(), plain.toString(Charsets.UTF_8))
            } catch (e: Exception) {
                throw VaultFormatException("数据库内容无法解析：${e.message}")
            } finally {
                plain.fill(0)
            }
            if (vault.contentKey.isBlank()) {
                vault.contentKey = Crypto.toBase64(Crypto.randomBytes(32))
            }
            return VaultContainer(vault, dek, header.salt, header.wrappedDek)
        }

        private data class Header(
            val salt: ByteArray,
            val wrappedDek: ByteArray,
            val payload: ByteArray
        )

        private fun readHeader(bytes: ByteArray): Header {
            DataInputStream(ByteArrayInputStream(bytes)).use { data ->
                val magic = ByteArray(MAGIC.size)
                data.readFully(magic)
                if (!magic.contentEquals(MAGIC)) throw VaultFormatException("不是有效的保险库文件")
                val version = data.readInt()
                if (version != VERSION) throw VaultFormatException("不支持的数据库版本：$version")
                val kdfId = data.readInt()
                if (kdfId != KDF_ARGON2ID) throw VaultFormatException("不支持的密钥派生算法：$kdfId")
                val m = data.readInt()
                val t = data.readInt()
                val p = data.readInt()
                if (m != Crypto.ARGON2_M_COST_KIB) throw VaultFormatException("Argon2 内存参数与当前格式不一致")
                if (t != Crypto.ARGON2_T_COST) throw VaultFormatException("Argon2 迭代次数与当前格式不一致")
                if (p != Crypto.ARGON2_P_COST) throw VaultFormatException("Argon2 并行度与当前格式不一致")
                val salt = data.readExact(SALT_BYTES, "salt")
                val wrapped = data.readExact(WRAPPED_DEK_BYTES, "密钥包裹")
                val payload = data.readChunk(IV_BYTES + TAG_BYTES, MAX_PAYLOAD_BYTES, "密文")
                if (data.available() != 0) throw VaultFormatException("文件尾部有多余数据")
                return Header(salt, wrapped, payload)
            }
        }

        /** 读取“长度 + 内容”字段：先校验长度范围与剩余可读字节数，再分配数组。 */
        private fun DataInputStream.readChunk(min: Int, max: Int, name: String): ByteArray {
            val size = readInt()
            if (size < min || size > max) throw VaultFormatException("$name 长度异常")
            if (size > available()) throw VaultFormatException("$name 长度超出文件实际大小")
            return ByteArray(size).also { readFully(it) }
        }

        /** 固定长度字段：长度必须与当前格式完全一致。 */
        private fun DataInputStream.readExact(expected: Int, name: String): ByteArray {
            val size = readInt()
            if (size != expected) throw VaultFormatException("$name 长度异常")
            if (size > available()) throw VaultFormatException("$name 长度超出文件实际大小")
            return ByteArray(size).also { readFully(it) }
        }

        private fun gzip(bytes: ByteArray): ByteArray {
            val out = ByteArrayOutputStream(bytes.size / 4 + 64)
            java.util.zip.GZIPOutputStream(out).use { it.write(bytes) }
            return out.toByteArray()
        }

        private fun gunzip(bytes: ByteArray): ByteArray {
            val out = ByteArrayOutputStream(bytes.size * 4)
            java.util.zip.GZIPInputStream(ByteArrayInputStream(bytes)).use { gz ->
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val read = gz.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_PLAINTEXT_BYTES) throw VaultFormatException("数据库内容解压后过大")
                    out.write(buffer, 0, read)
                }
            }
            return out.toByteArray()
        }
    }
}
