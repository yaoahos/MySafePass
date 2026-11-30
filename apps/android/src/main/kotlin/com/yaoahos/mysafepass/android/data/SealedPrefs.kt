package com.yaoahos.mysafepass.android.data

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * 基于 Android Keystore 的加密设置存储。
 *
 * 只加密值、不加密键名：键名都是本应用的固定常量，不含敏感信息。每条值用
 * AES-256-GCM 独立加密（密钥存在 Keystore 里，不可导出），落盘格式为
 * Base64(iv ‖ 密文 ‖ tag)。
 *
 * 换机或从系统备份恢复后 Keystore 里没有对应密钥，解密会失败：此时丢弃该条旧值
 * 并重新开始，只影响本机设置；密码库文件本身是独立加密的 .spv，不受影响。
 *
 * Keystore 不可用（极少数设备）时不落盘明文，值只保留在内存中，并通过
 * [encrypted] 告知上层拒绝保存主密码、WebDAV 口令等敏感内容。
 */
internal class SealedPrefs private constructor(
    private val prefs: SharedPreferences,
    private val key: SecretKey?
) {
    /** 加密存储是否可用。为 false 时本对象只在内存里读写，不会把明文写到磁盘。 */
    val encrypted: Boolean
        get() = key != null

    private val memory = HashMap<String, String>()

    fun getString(name: String): String? {
        memory[name]?.let { return it }
        val secretKey = key ?: return null
        val sealed = prefs.getString(name, null) ?: return null
        val plain = unseal(secretKey, sealed)
        // 解不开说明密钥已随换机/清数据失效，删掉这条旧密文，避免每次读取都失败。
        if (plain == null) prefs.edit().remove(name).apply()
        return plain
    }

    fun getInt(name: String, default: Int): Int = getString(name)?.toIntOrNull() ?: default

    fun getLong(name: String, default: Long): Long = getString(name)?.toLongOrNull() ?: default

    fun putString(name: String, value: String?) {
        if (value == null) {
            remove(name)
            return
        }
        val secretKey = key
        if (secretKey == null) {
            memory[name] = value
            return
        }
        val sealed = seal(secretKey, value)
        if (sealed == null) {
            // 加密失败（Keystore 异常）：本次进程内仍然可用，只是这次不落盘。
            memory[name] = value
            return
        }
        memory.remove(name)
        prefs.edit().putString(name, sealed).apply()
    }

    fun putInt(name: String, value: Int) = putString(name, value.toString())

    fun putLong(name: String, value: Long) = putString(name, value.toString())

    fun remove(name: String) {
        memory.remove(name)
        prefs.edit().remove(name).apply()
    }

    private fun seal(key: SecretKey, plain: String): String? = runCatching {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val body = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        Base64.encodeToString(cipher.iv + body, Base64.NO_WRAP)
    }.onFailure { Log.w(TAG, "设置项加密失败，已跳过写入", it) }.getOrNull()

    private fun unseal(key: SecretKey, sealed: String): String? = runCatching {
        val raw = Base64.decode(sealed, Base64.NO_WRAP)
        val iv = raw.copyOfRange(0, IV_BYTES)
        val body = raw.copyOfRange(IV_BYTES, raw.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        String(cipher.doFinal(body), Charsets.UTF_8)
    }.getOrNull()

    companion object {
        private const val TAG = "SealedPrefs"
        private const val ALIAS = "mysafepass.prefs"
        private const val KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_BYTES = 12
        private const val TAG_BITS = 128

        fun open(context: Context, name: String): SealedPrefs = SealedPrefs(
            context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE),
            secretKey()
        )

        fun secretKey(): SecretKey? = runCatching {
            val store = KeyStore.getInstance(KEYSTORE).apply { load(null) }
            (store.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey?.let { return@runCatching it }

            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).run {
                init(
                    KeyGenParameterSpec.Builder(
                        ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                    )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .build()
                )
                generateKey()
            }
        }.onFailure { Log.w(TAG, "Keystore 不可用，设置只在内存中生效", it) }.getOrNull()
    }
}
