package com.yaoahos.mysafepass.core.crypto

import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

object Crypto {
    /**
     * Argon2id 固定参数，与桌面端 `sp/crypto.rs` 逐位一致。
     * 64 MiB / t=3 / p=1：显著提高 GPU/ASIC 暴力破解成本。
     */
    const val ARGON2_M_COST_KIB = 65_536
    const val ARGON2_T_COST = 3
    const val ARGON2_P_COST = 1

    private const val ARGON2_MAX_M_COST_KIB = 131_072
    private const val KEY_BITS = 256
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    private val random = SecureRandom()

    fun randomBytes(size: Int): ByteArray = ByteArray(size).also { random.nextBytes(it) }

    /**
     * Argon2id v1.3 派生，输出 32 字节 AES 密钥。
     * 口令按 UTF-8 字节输入，两端一致；参数来自固定格式，不接受文件头指定值。
     */
    fun deriveKeyArgon2id(
        password: CharArray,
        salt: ByteArray,
        mCostKib: Int = ARGON2_M_COST_KIB,
        tCost: Int = ARGON2_T_COST,
        pCost: Int = ARGON2_P_COST
    ): SecretKey {
        require(mCostKib in 8..ARGON2_MAX_M_COST_KIB) { "Argon2 内存参数异常" }
        require(tCost in 1..64) { "Argon2 迭代次数异常" }
        require(pCost in 1..64) { "Argon2 并行度异常" }

        val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
            .withVersion(Argon2Parameters.ARGON2_VERSION_13)
            .withIterations(tCost)
            .withMemoryAsKB(mCostKib)
            .withParallelism(pCost)
            .withSalt(salt)
            .build()
        val generator = Argon2BytesGenerator()
        generator.init(params)
        val raw = String(password).toByteArray(Charsets.UTF_8)
        val out = ByteArray(KEY_BITS / 8)
        try {
            generator.generateBytes(raw, out)
            // SecretKeySpec 会复制入参，构造后再擦掉临时数组不会影响返回密钥。
            return SecretKeySpec(out, "AES").also { java.util.Arrays.fill(out, 0) }
        } finally {
            raw.fill(0)
        }
    }

    fun encrypt(key: SecretKey, plaintext: ByteArray, aad: ByteArray): ByteArray {
        val iv = randomBytes(IV_BYTES)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(aad)
        val ciphertext = cipher.doFinal(plaintext)
        return iv + ciphertext
    }

    fun decrypt(key: SecretKey, blob: ByteArray, aad: ByteArray): ByteArray {
        require(blob.size >= IV_BYTES + TAG_BITS / 8) { "密文长度无效" }
        val iv = blob.copyOfRange(0, IV_BYTES)
        val ciphertext = blob.copyOfRange(IV_BYTES, blob.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(aad)
        return cipher.doFinal(ciphertext)
    }

    /** AAD 由容器头生成，绑定 KDF 参数与全部头字段。 */
    fun wrapDek(kek: SecretKey, dek: SecretKey, aad: ByteArray): ByteArray {
        val raw = dek.encoded
        try {
            return encrypt(kek, raw, aad)
        } finally {
            raw.fill(0)
        }
    }

    fun unwrapDek(kek: SecretKey, wrapped: ByteArray, aad: ByteArray): SecretKey {
        val raw = decrypt(kek, wrapped, aad)
        try {
            require(raw.size == 32) { "数据密钥长度无效" }
            return SecretKeySpec(raw, "AES").also { raw.fill(0) }
        } finally {
            raw.fill(0)
        }
    }

    fun sha1(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-1").digest(bytes)

    fun toHex(bytes: ByteArray): String = bytes.joinToString("") { "%02X".format(it) }

    fun toBase64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

    fun fromBase64(text: String): ByteArray = Base64.getDecoder().decode(text)
}
