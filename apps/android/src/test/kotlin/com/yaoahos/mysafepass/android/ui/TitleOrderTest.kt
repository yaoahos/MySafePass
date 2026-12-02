package com.yaoahos.mysafepass.android.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class TitleOrderTest {

    private fun sorted(vararg titles: String): List<String> =
        titles.toList().sortedWith(TitleOrder.comparator())

    @Test
    fun `数字按数值排序而不是字典序`() {
        assertEquals(
            listOf("1", "2", "3", "11", "12", "13"),
            sorted("11", "12", "13", "2", "3", "1")
        )
    }

    @Test
    fun `带编号的标题按编号大小排`() {
        assertEquals(
            listOf("条目1", "条目2", "条目10", "条目20"),
            sorted("条目10", "条目2", "条目20", "条目1")
        )
    }

    @Test
    fun `中文按拼音排序`() {
        // 拼音：li < wang < zhang < zhi
        assertEquals(listOf("李", "王", "张", "支付宝"), sorted("张", "支付宝", "李", "王"))
    }

    @Test
    fun `汉字整体排在英文之前`() {
        // 跨语种顺序由 TitleOrder 自己决定，不依赖 ICU / JDK 的 reorder 差异。
        assertEquals(listOf("张", "apple", "Zebra"), sorted("apple", "Zebra", "张"))
    }

    @Test
    fun `符号与数字排在汉字之前`() {
        assertEquals(
            listOf("#标签", "2024 账单", "微信", "支付宝"),
            sorted("支付宝", "2024 账单", "#标签", "微信")
        )
    }

    @Test
    fun `完整优先级 符号 数字 汉字 英文 其它文字`() {
        assertEquals(
            listOf("#tag", "2024", "阿", "Zebra", "Привет"),
            sorted("Zebra", "阿", "2024", "#tag", "Привет")
        )
    }

    @Test
    fun `大小写不参与主序`() {
        // 两者主序相同，应排在 "abd" 之前，且不会因为大小写被拆到列表两端。
        val list = sorted("abd", "ABC", "abc")
        assertEquals("abd", list.last())
        assertEquals(setOf("ABC", "abc"), list.take(2).toSet())
    }

    @Test
    fun `前导零按数值相等处理`() {
        val list = sorted("1", "01", "2")
        assertEquals("2", list.last())
        assertEquals(setOf("1", "01"), list.take(2).toSet())
    }

    @Test
    fun `全角数字按数值排序`() {
        assertEquals(listOf("1", "２", "３", "１１"), sorted("１１", "２", "３", "1"))
    }

    @Test
    fun `标签先按排序位再按名字`() {
        val labels = listOf(
            com.yaoahos.mysafepass.core.model.Label(id = "a", name = "条目11", sortOrder = 0),
            com.yaoahos.mysafepass.core.model.Label(id = "b", name = "条目2", sortOrder = 0),
            com.yaoahos.mysafepass.core.model.Label(id = "c", name = "置顶", sortOrder = -1)
        )
        val ordered = labels.sortedWith(TitleOrder.labelComparator()).map { it.name }
        assertEquals(listOf("置顶", "条目2", "条目11"), ordered)
    }
}
