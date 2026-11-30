package com.yaoahos.mysafepass.core.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 与桌面端 `sp/policy.rs`、前端 `tests/passwordPolicy.test.ts` 逐条对齐的用例表。
 * 三处实现只要有一处偏离，这套用例就会失败。
 */
class PasswordPolicyTest {
    private val accept = listOf(
        "Abc123!@",                              // 8 位 4 类
        "Tr0ub4dor&3",                           // 11 位 4 类
        "thequickbrownfoxjumpsoverthelazydog",   // 35 位，仅 1 类但达到豁免线
        "aB3!xY7@",                              // 8 位 4 类
        "TheQuickBrownFox2026"                   // 20 位，3 类
    )

    private val reject = listOf(
        "Abc123!" to "至少 8 位",
        "12345678" to "不能只用数字",
        "123456789012" to "不能只用数字",
        "password" to "过于简单",
        "P@ssw0rd" to "过于简单",
        "aaaaaaaa" to "重复片段",
        "abcabcabc" to "重复片段",
        "abcdefgh" to "3 类",
        "abcdefg1" to "3 类",
        "我的密码" to "英文字母",
        "我的密码库主密码" to "英文字母",
        "密码Abc123" to "英文字母",
        // 含空格一律拒绝：末尾空格看不见，安卓密码键盘也打不出来
        "correct horse battery staple" to "不能包含空格",
        "Abc 123!@" to "不能包含空格",
        "Abc123!@ " to "不能包含空格"
    )

    @Test
    fun `accept cases`() {
        accept.forEach { password ->
            assertNull("应通过却被拒绝：$password → ${PasswordPolicy.validate(password)}", PasswordPolicy.validate(password))
        }
    }

    @Test
    fun `reject cases`() {
        reject.forEach { (password, needle) ->
            val error = PasswordPolicy.validate(password)
            assertNotNull("应拒绝却通过：$password", error)
            assertTrue("$password 的错误消息不含「$needle」：$error", error!!.contains(needle))
        }
    }

    /**
     * 汉字、全角字母、兼容汉字、emoji 都必须被字符集挡下：它们与半角/统一汉字视觉相同、
     * 字节不同，是「库能建却打不开」的根源。
     */
    @Test
    fun `rejects non ascii lookalikes`() {
        val bad = listOf(
            "Ａbc123!@",        // 全角 A
            "Abc123!@\uFF21",   // 末尾全角 A
            "Abc123!@😀",
            "Abc123!@\u3000",   // 全角空格
            "Abc123!@é"
        )
        bad.forEach { password ->
            assertTrue("应被判为非 ASCII：$password", !PasswordPolicy.isAsciiPrintable(password))
            assertNotNull("应被拒绝：$password", PasswordPolicy.validate(password))
        }
    }

    /** 半角空格不在允许区间：末尾空格肉眼不可见，安卓密码键盘也没有空格键。 */
    @Test
    fun `rejects spaces`() {
        listOf("Abc 123!@", "Abc123!@ ", " Abc123!@", "correct horse battery staple").forEach { password ->
            assertTrue("应被判为字符集外：$password", !PasswordPolicy.isAsciiPrintable(password))
            assertEquals("主密码不能包含空格", PasswordPolicy.validate(password))
        }
        // Tab、换行同样不在区间内，走的是字符集那条提示
        assertNotNull(PasswordPolicy.validate("Abc123!@\t"))
    }

    @Test
    fun `length is plain character count`() {
        // 不再有汉字折算：8 个 ASCII 字符即达标，7 个不够
        assertNotNull(PasswordPolicy.validate("aB3!xY7"))
        assertNull(PasswordPolicy.validate("aB3!xY7@"))
    }

    @Test
    fun `categories are ascii based`() {
        assertEquals(1, PasswordPolicy.categories("abc"))
        assertEquals(3, PasswordPolicy.categories("aB1"))
        assertEquals(4, PasswordPolicy.categories("aB1!"))
    }

    @Test
    fun `leet variants hit the weak list`() {
        assertTrue(PasswordPolicy.isCommon("p@ssw0rd"))
        assertTrue(PasswordPolicy.isCommon("PASSWORD"))
        assertTrue(PasswordPolicy.isCommon("MySafePass"))
        assertTrue(!PasswordPolicy.isCommon("Tr0ub4dor&3"))
    }

    @Test
    fun `repeated pattern detection`() {
        assertTrue(PasswordPolicy.isRepeatedPattern("abcabcabc"))
        assertTrue(PasswordPolicy.isRepeatedPattern("Aa1!Aa1!"))
        assertTrue(!PasswordPolicy.isRepeatedPattern("Aa1!xY7@"))
    }
}
