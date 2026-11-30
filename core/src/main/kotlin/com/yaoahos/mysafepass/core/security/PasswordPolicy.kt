package com.yaoahos.mysafepass.core.security

/**
 * 主密码策略。
 *
 * 三处实现语义必须完全一致（共享同一组测试用例）：
 * 本文件、桌面端 `sp/policy.rs`、前端 `src/security.ts`。
 *
 * **字符集只允许 ASCII 可打印字符（0x21–0x7E），且不含空格**，也不含汉字、全角字母、兼容汉字
 * 与变体选择符。原因不是编码——两端都按 UTF-8 派生，汉字本身能跨端互读；问题出在输入侧：同一把
 * 中文主密码在不同输入法、不同设备上可能产生肉眼相同但码点不同的字节序列（兼容汉字 U+F900–FAFF
 * 与统一汉字、全角 `Ａ` 与半角 `A`、IVS 变体选择符）。一旦如此，库能建、却再也打不开。限制字符集
 * 从根上消除这一类不可恢复的故障。
 *
 * 空格单独禁掉的理由与编码无关，是「看不见」：末尾空格界面上不可见，复制粘贴时被带入或被编辑器
 * 裁掉都无从察觉；安卓密码键盘多数没有空格键，同一把含空格的密码在手机上根本敲不出来。
 *
 * 既有库解锁、导入、云端恢复只校验密码非空，不走本策略。
 *
 * 规则顺序（先报最具体的问题）：
 * 1. 不含空格
 * 2. 只含 ASCII 可打印字符
 * 3. 长度 ≥ 8
 * 4. 不是纯数字
 * 5. 不在弱口令表（leet 变体归一化后比较）
 * 6. 不是周期重复片段
 * 7. 长度 < 12 时，字符类别 ≥ 3
 */
object PasswordPolicy {
    /**
     * 界面上常驻的规则说明，共三行：长度与字符集、短密码的复杂度、全长度适用的禁止项。
     * 第三行写明「任意长度」是为了和第二行的「不足 12 位」形成对照——两者不是重复：
     * 第二行 12 位以上豁免，第三行不豁免。与 Rust `sp/policy.rs`、前端 `security.ts` 逐字一致。
     */
    val RULE_HINTS = listOf(
        "至少 8 位，只用英文字母、数字和符号",
        "不足 12 位需含数字、大写、小写、符号中的 3 类",
        "任意长度均不可为纯数字、常见弱口令或重复片段"
    )

    const val MIN_LENGTH = 8

    /** 达到这个长度就豁免类别要求。 */
    const val EXEMPT_LENGTH = 12

    const val MIN_CATEGORIES = 3

    /** 与产品相关、用户最容易顺手写成主密码的词。归一化后比较，所以只写规范形式。 */
    private val PRODUCT_WEAK = setOf(
        "mysafepass", "safepassword", "spvpassword", "changeme", "secret", "default"
    )

    /** `!` 到 `~` 的 ASCII 可打印区间，**不含空格**。汉字、全角字符、emoji 都不在其中。 */
    fun isAsciiPrintable(password: String): Boolean = password.all { it in '!'..'~' }

    /**
     * 校验新设的主密码，返回可直接展示给用户的错误消息；`null` 表示通过。
     *
     * 注意：只用于「设置/修改主密码」。解锁、导入、从云端恢复时输入的是既有密码，
     * 不能套用这条策略，否则既有库可能打不开。
     */
    fun validate(password: String): String? {
        // 空格单独先判，给出比「只允许字母数字符号」更直接的提示。
        if (password.contains(' ')) return "主密码不能包含空格"
        if (!isAsciiPrintable(password)) return "主密码只能包含英文字母、数字和符号"
        // 字符集已限定为 ASCII，length 与字符数相同。
        if (password.length < MIN_LENGTH) return "主密码至少 $MIN_LENGTH 位"
        if (password.isNotEmpty() && password.all { it in '0'..'9' }) return "主密码不能只用数字"
        if (isCommon(password)) return "主密码过于简单"
        if (isRepeatedPattern(password)) return "主密码不能由重复片段构成"
        if (password.length < EXEMPT_LENGTH && categories(password) < MIN_CATEGORIES) {
            // 走到这里说明长度不足 12，豁免条件不成立，提示里不再复述豁免规则。
            return "主密码需含数字、大写、小写、符号中的 3 类"
        }
        return null
    }

    /** 数字 / 小写 / 大写 / 其它（符号）。字符集已排除空格，这里的「其它」只剩符号。 */
    fun categories(password: String): Int {
        var lower = false
        var upper = false
        var digit = false
        var other = false
        for (c in password) {
            when {
                c in 'a'..'z' -> lower = true
                c in 'A'..'Z' -> upper = true
                c in '0'..'9' -> digit = true
                else -> other = true
            }
        }
        return listOf(lower, upper, digit, other).count { it }
    }

    /** 小写 + leet 还原 + 去掉非字母数字，让 `P@ssw0rd` 与 `password` 落到同一个形状。 */
    private fun normalize(password: String): String {
        val sb = StringBuilder(password.length)
        for (c in password) {
            val mapped = when (val lower = c.lowercaseChar()) {
                '0' -> 'o'
                '1' -> 'i'
                '3' -> 'e'
                '4' -> 'a'
                '5' -> 's'
                '7' -> 't'
                '@' -> 'a'
                '$' -> 's'
                '!' -> 'i'
                else -> lower
            }
            if (mapped in 'a'..'z' || mapped in '0'..'9') sb.append(mapped)
        }
        return sb.toString()
    }

    fun isCommon(password: String): Boolean {
        val shape = normalize(password)
        if (shape.isEmpty()) return false
        if (shape in PRODUCT_WEAK) return true
        return PasswordStrength.commonPasswords.any { normalize(it) == shape }
    }

    /** 整个口令由更短的片段重复构成，如 `abcabcabc`、`Aa1!Aa1!`。 */
    fun isRepeatedPattern(password: String): Boolean {
        val points = toCodePoints(password)
        val length = points.size
        if (length < 2) return false
        for (period in 1..length / 2) {
            if (length % period == 0 && (period until length).all { points[it] == points[it % period] }) {
                return true
            }
        }
        return false
    }

    /** 手写代理对展开，避免依赖 Java 9 的 String.codePoints() 流接口。 */
    private fun toCodePoints(password: String): IntArray {
        val out = IntArray(password.length)
        var i = 0
        var n = 0
        while (i < password.length) {
            val cp = password.codePointAt(i)
            out[n++] = cp
            i += Character.charCount(cp)
        }
        return out.copyOf(n)
    }
}
