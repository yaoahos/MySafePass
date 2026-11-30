package com.yaoahos.mysafepass.android.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** 更新弹窗对 GitHub Release 正文的解析：标题要丢掉，正常变更条目不能被误过滤。 */
class UpdateDialogsTest {
    private val body = """
        **2026/11/29 · 1.0.0**
        - 变更：云端清单改用条件写，两个设备同时同步不再互相覆盖
        - 变更：密码库文件名只由内容密钥决定，改名后仍同步同一个云端文件
        - 变更：请勿让多个客户端同时开启自动同步并连接同一 WebDAV 目录，避免互相同步同一批文件产生覆盖或冲突
        - 优化：检测更新时只接受当前平台的文件名
    """.trimIndent()

    @Test
    fun `conciseNotes 保留多端同步提示并过滤版本标题`() {
        val notes = conciseNotes(body, limit = 6)
        assertEquals(4, notes.size)
        assertFalse(notes.any { it.contains("2026/11/29") })
        assertEquals(
            "变更：密码库文件名只由内容密钥决定，改名后仍同步同一个云端文件",
            notes[1]
        )
    }

    /** 检测弹窗不再截条数、也不截单行，内容超出由滚动区承载。 */
    @Test
    fun `conciseNotes 不限制条数与单行长度`() {
        val longLine = "优化：" + "这是一段很长的更新说明".repeat(12)
        val many = (1..12).joinToString("\n") { "- 变更：第 $it 条" }
        val notes = conciseNotes("$many\n- $longLine")

        assertEquals(13, notes.size)
        assertEquals(longLine, notes[12])
        assertEquals(true, longLine.length > 80)
    }
}
