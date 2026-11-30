package com.yaoahos.mysafepass.core.crypto

import com.yaoahos.mysafepass.core.model.Vault
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 连续修改主密码。
 *
 * 改密会换新的随机盐、用 Argon2id 重新派生 KEK 再包裹同一个 DEK，所以理论上次数不限，
 * 每次改完都仍是 v1。这里把这条行为钉成断言：只有最后一个口令能打开，之前用过的都不能。
 */
class VaultContainerRepeatChangeTest {

    @Test
    fun repeatedPasswordChangesStayReadable() {
        var container = VaultContainer.create(Vault(name = "重复改密"), "First!Pass1".toCharArray())
        assertEquals(1, container.version())

        val later = listOf("Second!Pass2", "Third!Pass3", "Fourth!Pass4")
        for (pw in later) {
            container = container.changePassword(pw.toCharArray())
            assertEquals("改密后仍应写 v1", 1, container.version())
        }
        val bytes = container.toBytes()

        // 只有最后一次的口令有效，中途用过的全部失效
        for (stale in listOf("First!Pass1") + later.dropLast(1)) {
            assertFalse("旧口令 $stale 不应能打开改密后的库", canOpen(bytes, stale))
        }
        assertTrue(canOpen(bytes, "Fourth!Pass4"))
        assertEquals("重复改密", VaultContainer.open(bytes, "Fourth!Pass4".toCharArray()).vault.name)
    }

    @Test
    fun changingToSamePasswordStillWorks() {
        val same = "Same!Pass1"
        val current = VaultContainer.create(Vault(name = "同口令改密"), same.toCharArray())
        val again = current.changePassword(same.toCharArray())
        assertEquals(1, again.version())
        assertTrue(canOpen(again.toBytes(), same))
    }

    private fun canOpen(bytes: ByteArray, password: String): Boolean =
        try {
            VaultContainer.open(bytes, password.toCharArray())
            true
        } catch (_: Exception) {
            false
        }
}
