package com.yaoahos.mysafepass.android.ui

import android.os.SystemClock

/**
 * 自己拉起的系统界面（选文件 / 选目录 / 导出 / 权限申请）的临时豁免。
 *
 * 这些界面会把本 Activity 压到后台并触发 `onStop`。如果照常判定"用户离开了"，
 * 设了「立即锁定」的用户一点"选择文件"就被锁；耗时上传也会在途中被打断。
 *
 * 调用方只需在 `launch()` 前 [begin]、回调开头 [end]。
 * 豁免有 5 分钟上限：即便某个回调没回来，也不会长期处于不锁定状态。
 */
object ExternalUi {
    private const val MAX_MS = 5 * 60_000L
    private var until: Long = 0

    fun begin() {
        until = SystemClock.elapsedRealtime() + MAX_MS
    }

    fun end() {
        until = 0
    }

    fun active(): Boolean = SystemClock.elapsedRealtime() < until
}
