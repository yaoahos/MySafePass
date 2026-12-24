package com.yaoahos.mysafepass.android.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.unit.IntOffset

/**
 * 全应用统一的页面转场参数，与 MyFileBox 的 PageMotion 保持一致：
 * 前进时新页整屏从右侧推入、旧页只让出三分之一；返回时严格反过来。
 * 只有水平位移，不做缩放、不做淡入淡出，避免文字在动画里发虚。
 *
 * 底栏切换也是一次页面转场，只是方向按底栏左右顺序、时长更短——见 [tabTransition]。
 */
object PageMotion {
    /** 前进与返回都是 300ms。 */
    const val DURATION_MS = 300

    /**
     * 底栏切换单独用更短的时长。底栏是平级入口，用户常连续快速点击，
     * 300ms 期间状态已切到目标栏、画面还在滑动，重复点击会被「已是当前栏」挡掉，
     * 主观上就像「卡在上一栏 / 切不过去」。
     *
     * 参考 MyFileBox 的实测结论：180ms 虽然追得上状态，但体感偏「傻快」；
     * 240ms 比页面转场 300ms 轻快，又保留了平级切换的从容，
     * 同时仍把状态与画面的不同步窗口压在可控范围。
     */
    const val TAB_DURATION_MS = 240

    val Easing = FastOutSlowInEasing

    /**
     * 左边缘滑动返回的可起手宽度（dp）。
     *
     * 20dp 是系统手势区的一半左右，手指稍微往里放一点就落到区外，
     * 用户得重新贴边再划一次——这是「侧滑要划两次」的另一个来源，所以放宽到 28dp。
     */
    const val EDGE_DP = 28

    /** 松手提交阈值：位移超过 30% 页宽才真正返回。 */
    const val COMMIT_RATIO = 0.30f

    /**
     * 快划判定：短距离但速度够快（dp/秒）也算返回。
     *
     * 只看位移会让「快速一甩」失效——甩出去往往不到 30% 页宽，用户得再划一次。
     * 400dp/s 与系统手势的量级相当，慢拖不会误触发。
     */
    const val FLING_DP_PER_SECOND = 400f
}

/**
 * 页面转场规格。
 *
 * | 方向 | 进入 | 退出 |
 * |------|------|------|
 * | 前进 | slideInHorizontally { it }      | slideOutHorizontally { -it / 3 } |
 * | 返回 | slideInHorizontally { -it / 3 } | slideOutHorizontally { it }      |
 *
 * zIndex：前进时新页盖住旧页；返回时当前页盖住即将回来的上一页，
 * 否则返回动画里「目标页」会压在正在退出的当前页上面，看起来是倒放的。
 */
fun pageTransition(forward: Boolean): ContentTransform {
    val spec = tween<IntOffset>(PageMotion.DURATION_MS, easing = PageMotion.Easing)
    val enter = if (forward) {
        slideInHorizontally(animationSpec = spec) { it }
    } else {
        slideInHorizontally(animationSpec = spec) { -it / 3 }
    }
    val exit = if (forward) {
        slideOutHorizontally(animationSpec = spec) { -it / 3 }
    } else {
        slideOutHorizontally(animationSpec = spec) { it }
    }
    return ContentTransform(
        targetContentEnter = enter,
        initialContentExit = exit,
        targetContentZIndex = if (forward) 1f else -1f,
        // 关掉 AnimatedContent 默认的尺寸动画。两页都是整屏，尺寸本该恒定；
        // 但只要目标分支内容高度变化（列表从空到有、键盘收起），默认 SizeTransform
        // 会用 spring 把整块内容伸缩一下，看起来就是「返回时页面朝中间缩一下 / 方向不对」。
        // 与 MyFileBox 同口径：snap 让尺寸瞬时到位，转场只剩纯水平位移。
        sizeTransform = SizeTransform(clip = true) { _, _ -> snap() }
    )
}

/**
 * 底栏之间的转场：整屏左右平移，像翻相邻的两页。
 *
 * 方向由底栏在底栏条里的左右顺序决定（往右切 = 新页从右边进来、旧页往左走出），
 * 与「这是第几次切换、以前去过哪一栏」无关，来回切不会出现一会左一会右。
 * 与 MyFileBox 的 tabTransition 同参数、同语义；也复用页面的水平位移，不做缩放淡入。
 */
fun tabTransition(toRight: Boolean): ContentTransform {
    val spec = tween<IntOffset>(PageMotion.TAB_DURATION_MS, easing = PageMotion.Easing)
    val enter = slideInHorizontally(animationSpec = spec) { if (toRight) it else -it }
    val exit = slideOutHorizontally(animationSpec = spec) { if (toRight) -it else it }
    return ContentTransform(
        targetContentEnter = enter,
        initialContentExit = exit,
        targetContentZIndex = 1f,
        sizeTransform = SizeTransform(clip = true) { _, _ -> snap() }
    )
}
