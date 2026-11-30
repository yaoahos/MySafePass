package com.yaoahos.mysafepass.core.crypto

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 中文口令的编码语义。
 *
 * 口令最终必须按 UTF-8 变成字节喂给 Argon2id。只要两端对同一串汉字的编码不同，
 * 同一把主密码就会派生出两个不同的密钥——库能建、却谁都打不开。所以这里把「UTF-8」
 * 这一条假设钉成断言，而不是留给运行时去碰运气。
 *
 * 参考值来自第三方 Python argon2-cffi：`hash_secret_raw("中文密码Abc123".encode("utf-8"),
 * salt, time_cost=3, memory_cost=65536, parallelism=1, hash_len=32, type=ID)`。
 * 与当前容器固定参数一致；两端都显式使用 UTF-8 字节。
 */
class CryptoEncodingTest {
    private val password = "中文密码Abc123"

    private fun hex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02X".format(it.toInt() and 0xFF) }

    @Test
    fun argon2idHashesChinesePasswordAsUtf8WithCurrentParams() {
        val salt = ByteArray(16) { it.toByte() }
        val key = Crypto.deriveKeyArgon2id(
            password.toCharArray(),
            salt,
            Crypto.ARGON2_M_COST_KIB,
            Crypto.ARGON2_T_COST,
            Crypto.ARGON2_P_COST
        )
        assertEquals(
            "684F8733E8BF6129518805888E124D501CA4BBE57D6AE01CD7F7E751B33C8948",
            hex(key.encoded)
        )
    }
}
