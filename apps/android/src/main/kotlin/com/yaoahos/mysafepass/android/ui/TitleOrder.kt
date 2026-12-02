package com.yaoahos.mysafepass.android.ui

import com.yaoahos.mysafepass.core.model.Label
import java.text.Collator
import java.util.Locale

/**
 * 条目标题、标签名的排序规则。
 *
 * 中文按拼音、英文按字母、不分大小写——这几点 [Collator] 自己就能做（zh 的默认
 * 排序规则就是拼音）。它做不到的是「数字」：整串比较是字典序，
 * `"11"` 会排在 `"2"` 前面，标题或文件名里带编号（1、2、…、10、11）时顺序就乱了。
 *
 * 所以这里先把字符串切成「文本段 / 数字段」逐段比较：
 * - 文本段交给 Collator，保留拼音与字母序；
 * - 数字段按数值比（`"2" < "11"`，`"01"` 与 `"1"` 视为相同）；
 * - 数字段对文本段时，数字整体排前面（「2024 账单」在「支付宝」前）。
 *
 * 桌面端用 `localeCompare(..., { numeric: true, sensitivity: "base" })` 实现同一套语义。
 */
internal object TitleOrder {

    /**
     * 标题比较器。每次排序新建一个：Collator 不是线程安全对象，
     * 不能在多次排序之间共享。
     */
    fun comparator(): Comparator<String> {
        val collator = Collator.getInstance(Locale.CHINA).apply {
            // PRIMARY：只比主序，大小写与全半角不参与排序，"ABC" 与 "abc"、'Ａ' 与 'A' 视为同名。
            strength = Collator.PRIMARY
        }
        return Comparator { a, b -> compareNatural(a, b, collator) }
    }

    /** 标签：先按手动排序位 [Label.sortOrder]，同一位再按名字（拼音 + 数字）。 */
    fun labelComparator(): Comparator<Label> =
        compareBy<Label> { it.sortOrder }.thenBy(comparator()) { it.name }

    private fun compareNatural(a: String, b: String, collator: Collator): Int {
        var i = 0
        var j = 0
        while (i < a.length && j < b.length) {
            val aDigit = a[i].isDigit09()
            val bDigit = b[j].isDigit09()
            when {
                aDigit && bDigit -> {
                    val startA = i
                    val startB = j
                    while (i < a.length && a[i].isDigit09()) i++
                    while (j < b.length && b[j].isDigit09()) j++
                    val byNumber = a.compareNumberRange(startA, i, b, startB, j)
                    if (byNumber != 0) return byNumber
                }

                !aDigit && !bDigit -> {
                    val startA = i
                    val startB = j
                    while (i < a.length && !a[i].isDigit09()) i++
                    while (j < b.length && !b[j].isDigit09()) j++
                    val byText = collator.compare(a.substring(startA, i), b.substring(startB, j))
                    if (byText != 0) return byText
                }

                // 一段数字、一段文字：数字在前。
                else -> return if (aDigit) -1 else 1
            }
        }
        // 有一边先用完：短的在前（"abc" < "abc1"）。
        if (i < a.length) return 1
        if (j < b.length) return -1
        // 主序完全相同（"01" 与 "1"、"ABC" 与 "abc"）：用原始串定序，
        // 保证同一份数据每次排序结果都一样，不会在两条之间来回跳。
        return a.compareTo(b)
    }

    /** 比较两段纯数字（不含符号）：去掉前导零后先比位数、再逐位比。 */
    private fun String.compareNumberRange(
        startA: Int,
        endA: Int,
        other: String,
        startB: Int,
        endB: Int
    ): Int {
        var i = startA
        var j = startB
        while (i < endA && this[i] == '0') i++
        while (j < endB && other[j] == '0') j++
        val lengthA = endA - i
        val lengthB = endB - j
        // 位数不同直接比位数：位数一定远小于 Int.MAX_VALUE，不会溢出。
        if (lengthA != lengthB) return lengthA - lengthB
        while (i < endA) {
            if (this[i] != other[j]) return this[i].code - other[j].code
            i++
            j++
        }
        return 0
    }

    private fun Char.isDigit09(): Boolean = this in '0'..'9'
}
