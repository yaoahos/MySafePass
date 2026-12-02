package com.yaoahos.mysafepass.android.ui

import com.yaoahos.mysafepass.core.model.Label
import java.text.Collator
import java.util.Locale

/**
 * 条目标题、标签名的排序规则，与桌面端 `titleOrder.ts` 保持同构。
 *
 * 规则：符号 < 数字 < 汉字 < 拉丁字母 < 其它文字。
 *
 * 为什么把跨语种顺序写死：[Collator] 的 zh 规则会把汉字整体重排到拉丁字母之前
 * （ICU 的 reorder Hani），但 JDK 自带的实现没有这一步——同一份比较代码在真机和
 * 单元测试里会排出一正一反两种结果。级别由本文件决定后，结果只取决于代码，
 * 不再取决于运行环境的排序数据。
 *
 * 同语种内部仍交给 [Collator]：汉字按拼音、字母按字母序、大小写不参与比较。
 * 它做不到的是数字：整串比较是字典序，`"11"` 会排在 `"2"` 前面，所以数字单独切段，
 * 按数值比较（全角数字一并处理）。
 */
internal object TitleOrder {

    /** 段级别：数值越小越靠前。 */
    private const val RANK_SYMBOL = 0
    private const val RANK_NUMBER = 1
    private const val RANK_HAN = 2
    private const val RANK_LATIN = 3
    private const val RANK_LETTER = 4

    /**
     * 标题比较器。每次排序新建一个：Collator 不是线程安全对象，
     * 不能在多次排序之间共享。
     */
    fun comparator(): Comparator<String> {
        val collator = Collator.getInstance(Locale.CHINA).apply {
            // PRIMARY：只比主序，大小写不参与排序，"ABC" 与 "abc" 视为同名。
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
            val aDigit = a[i].digitValue() >= 0
            val bDigit = b[j].digitValue() >= 0
            when {
                aDigit && bDigit -> {
                    val startA = i
                    val startB = j
                    while (i < a.length && a[i].digitValue() >= 0) i++
                    while (j < b.length && b[j].digitValue() >= 0) j++
                    val byNumber = a.compareNumberRange(startA, i, b, startB, j)
                    if (byNumber != 0) return byNumber
                }

                aDigit || bDigit -> {
                    // 一段数字、一段文本：数字级别固定为 1，文本按其首字符定级别。
                    val rankA = if (aDigit) RANK_NUMBER else textRank(a, i)
                    val rankB = if (bDigit) RANK_NUMBER else textRank(b, j)
                    return rankA - rankB
                }

                else -> {
                    val startA = i
                    val startB = j
                    while (i < a.length && a[i].digitValue() < 0) i++
                    while (j < b.length && b[j].digitValue() < 0) j++
                    val textA = a.substring(startA, i)
                    val textB = b.substring(startB, j)
                    val rankA = textRank(textA, 0)
                    val rankB = textRank(textB, 0)
                    if (rankA != rankB) return rankA - rankB
                    val byText = collator.compare(textA, textB)
                    if (byText != 0) return byText
                }
            }
        }
        // 有一边先用完：短的在前（"abc" < "abc1"）。
        if (i < a.length) return 1
        if (j < b.length) return -1
        // 主序完全相同（"01" 与 "1"、"ABC" 与 "abc"）：用原始串定序，
        // 保证同一份数据每次排序结果都一样，不会在两条之间来回跳。
        return a.compareTo(b)
    }

    /** 文本段的级别由首字符决定；空段按符号处理。 */
    private fun textRank(s: String, start: Int): Int {
        if (start >= s.length) return RANK_SYMBOL
        val cp = s.codePointAt(start)
        if (!Character.isLetter(cp)) return RANK_SYMBOL
        return when (Character.UnicodeScript.of(cp)) {
            Character.UnicodeScript.HAN -> RANK_HAN
            Character.UnicodeScript.LATIN -> RANK_LATIN
            else -> RANK_LETTER
        }
    }

    /** 比较两段纯数字：去掉前导零后先比位数、再逐位比。 */
    private fun String.compareNumberRange(
        startA: Int,
        endA: Int,
        other: String,
        startB: Int,
        endB: Int
    ): Int {
        var i = startA
        var j = startB
        while (i < endA && this[i].digitValue() == 0) i++
        while (j < endB && other[j].digitValue() == 0) j++
        val lengthA = endA - i
        val lengthB = endB - j
        // 位数不同直接比位数：位数一定远小于 Int.MAX_VALUE，不会溢出。
        if (lengthA != lengthB) return lengthA - lengthB
        while (i < endA) {
            val diff = this[i].digitValue() - other[j].digitValue()
            if (diff != 0) return diff
            i++
            j++
        }
        return 0
    }

    /** 全角数字也算数字（中文输入法下常见），与桌面端同一套判定。 */
    private fun Char.digitValue(): Int = when (this) {
        in '0'..'9' -> this - '0'
        in '\uFF10'..'\uFF19' -> this - '\uFF10'
        else -> -1
    }
}
