package com.yaoahos.mysafepass.android.security

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle

/**
 * 复制敏感内容到系统剪贴板。
 *
 * 不做定时清理：Android 10 起后台读取剪贴板会被系统拦截，不同 ROM 的后台限制也不一致，
 * 自动清空无法可靠生效，因此只负责复制，清空交给用户在输入法/系统剪贴板面板里手动处理。
 */
object ClipboardHelper {
    fun copySensitive(context: Context, text: String) {
        if (text.isBlank()) return
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        manager.setPrimaryClip(ClipData.newPlainText("密码", text).markSensitive())
    }

    /**
     * Android 13 起剪贴板会弹出预览、并可能进入剪贴板历史；
     * 打上 EXTRA_IS_SENSITIVE 后系统不再显示内容预览，也不会写入历史。
     */
    private fun ClipData.markSensitive(): ClipData {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        return this
    }
}
