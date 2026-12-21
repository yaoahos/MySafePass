package com.yaoahos.mysafepass.android.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.yaoahos.mysafepass.android.ui.pressIndication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val DefaultBrand = Color(0xFF1677FF)
private val LightBackground = Color(0xFFF4F4F6)
internal val DarkBackground = Color(0xFF0C0C0E)
private val DarkSurface = Color(0xFF18181B)

/**
 * 动态取色此刻的实际结果，供主题页决定「预置配色该不该显示为选中」。
 *
 * 关键是 [FALLBACK]：开关是打开的，但壁纸色取不到（ROM 只给黑色 / 动态壁纸没实现
 * 取色 / IPC 异常），界面实际用的是自选配色。这时如果预置色块全都不选中，用户会
 * 以为「配色丢了」——把正在生效的那一块标出来才对得上眼睛看到的东西。
 */
enum class DynamicAccentState {
    /** 首帧还没读完壁纸色，先不做任何标记，避免闪一下再跳。 */
    PENDING,

    /** 真的在跟随壁纸，预置色块全部不选中。 */
    FOLLOWING,

    /** 取不到壁纸色，已回落自选配色；预置色块按 accent 选中。 */
    FALLBACK
}

val LocalDynamicAccentState = staticCompositionLocalOf { DynamicAccentState.FALLBACK }

/** 未经过亮度/饱和度调节的原始主色，供主题页的调节预览块使用。 */
val LocalRawAccentColor = staticCompositionLocalOf<Color?> { null }

/** 滑块倍率范围：0.5x ~ 1.5x（对应主题页两个 Slider 的 valueRange）。 */
const val ACCENT_ADJUST_MIN = 0.5f
const val ACCENT_ADJUST_MAX = 1.5f

/**
 * 按主题页滑块调节主题色：在 HSV 空间把饱和度、明度按倍率缩放，色相不动。
 * 1f = 原样返回。只作用于主色派生出的 primary / primaryContainer 等，
 * 页面背景色仍由未调节的原色派生。
 */
fun adjustAccentColor(color: Color, saturation: Float, brightness: Float): Color {
    if (saturation == 1f && brightness == 1f) return color.copy(alpha = 1f)
    val hsv = color.toHsv()
    val s = (hsv.saturation * saturation).coerceIn(0f, 1f)
    val v = (hsv.value * brightness).coerceIn(0f, 1f)
    return hsvToColor(hsv.hue, s, v)
}

private data class Hsv(val hue: Float, val saturation: Float, val value: Float)

private fun Color.toHsv(): Hsv {
    val r = red
    val g = green
    val b = blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    if (delta <= 0f) return Hsv(0f, 0f, max)
    val hue = when (max) {
        r -> ((g - b) / delta) % 6f
        g -> (b - r) / delta + 2f
        else -> (r - g) / delta + 4f
    }.let { if (it < 0f) it + 6f else it } * 60f
    return Hsv(hue, delta / max, max)
}

private fun hsvToColor(hue: Float, saturation: Float, value: Float): Color {
    val c = value * saturation
    val x = c * (1f - kotlin.math.abs((hue / 60f) % 2f - 1f))
    val m = value - c
    val sector = ((hue % 360f) + 360f) % 360f / 60f
    val (r, g, b) = when {
        sector < 1f -> Triple(c, x, 0f)
        sector < 2f -> Triple(x, c, 0f)
        sector < 3f -> Triple(0f, c, x)
        sector < 4f -> Triple(0f, x, c)
        sector < 5f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(r + m, g + m, b + m, alpha = 1f)
}

/** 壁纸色的三种状态：读到了 / 读不到 / 还没读完。 */
private sealed interface SeedState {
    data object Pending : SeedState
    data object Unusable : SeedState
    data class Ready(val color: Color) : SeedState
}

private fun seedStateOf(seed: Color?): SeedState =
    if (seed == null) SeedState.Unusable else SeedState.Ready(seed)

@Composable
fun MySafePassTheme(
    themeColor: Color = DefaultBrand,
    /** 跟随桌面壁纸：主色取系统从壁纸提取的结果；取不到时回落到 [themeColor]。 */
    dynamic: Boolean = false,
    darkTheme: Boolean = isSystemInDarkTheme(),
    /** 主题色亮度 / 饱和度微调开关；关闭时倍率不生效。 */
    accentAdjustEnabled: Boolean = false,
    accentSaturation: Float = 1f,
    accentBrightness: Float = 1f,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    // 门槛与壁纸监听共用 WallpaperSeed.kt 的 MIN_WALLPAPER_SDK，别再各写一份。
    // 低版本自动落回自选色，不报错也不把界面画成灰。
    val dynamicSupported = dynamic && wallpaperColorSupported()
    val refreshScope = rememberCoroutineScope()
    // 订阅壁纸色变化：前台换壁纸（分屏 / 悬浮窗）也能立刻更新，不用等 Activity resume。
    // key 里带 dynamicSupported，拨开关那一帧就重新取初值，不会拿着关闭时的 null。
    // 三态而非单纯 Color?：要区分「还没读完」和「确实读不到」，主题页才能给出正确提示。
    @Suppress("ProduceStateDoesNotAssignValue")
    val seedState by produceState<SeedState>(SeedState.Pending, context, dynamicSupported) {
        if (!dynamicSupported) {
            value = SeedState.Unusable
            return@produceState
        }
        // getWallpaperColors 走 IPC，AOSP 不建议在 UI 线程调用，首帧读取放 IO。
        value = seedStateOf(withContext(Dispatchers.IO) { wallpaperSeedColor(context) })
        withContext(Dispatchers.IO) { WallpaperColorBus.refresh(context) }
        WallpaperColorBus.seed.collect { latest ->
            // 回调带来的颜色不可用时再直读一次：部分 ROM 的 OnColorsChangedListener
            // 触发瞬间 getWallpaperColors 缓存还没刷新，直接判 Unusable 会误回落。
            // 直读也拿不到才算真的取不到色。
            value = seedStateOf(
                latest ?: withContext(Dispatchers.IO) { wallpaperSeedColor(context) }
            )
        }
    }
    // 部分 ROM 不发 OnColorsChanged 回调，回前台再兜底重读一次。
    if (dynamicSupported) {
        LifecycleResumeEffect(Unit) {
            refreshScope.launch(Dispatchers.IO) { WallpaperColorBus.refresh(context) }
            onPauseOrDispose { }
        }
    }
    // 只拿到可用的壁纸色才跟随壁纸；读不到时（部分 ROM 的 WallpaperColors 只给黑色，
    // 系统 overlay 也跟着派生出一片灰蓝）老老实实用自选配色。
    // 之前这里回落到 dynamicLight/DarkColorScheme，结果整屏是「来路不明的灰」——
    // 深蓝壁纸配灰界面，比不跟随更糟，已移除这条退路。
    val effectiveSeed = (seedState as? SeedState.Ready)?.color
    // 未调节的原主色：动态取色生效时为壁纸派生色，否则为自选色。
    val rawPrimary = effectiveSeed?.let { seedToPrimary(it, darkTheme) } ?: themeColor
    // 滑块只调节主题色影响范围（primary 及其派生），不改变页面底色。
    val primary = if (accentAdjustEnabled) {
        adjustAccentColor(rawPrimary, accentSaturation, accentBrightness)
    } else {
        rawPrimary
    }
    val scheme = if (darkTheme) darkScheme(primary) else lightScheme(primary)
    // 主题页据此标记预置配色：跟随壁纸时不选，回落自选色时选中正在用的那一块。
    val dynamicAccentState = when {
        seedState is SeedState.Ready -> DynamicAccentState.FOLLOWING
        seedState is SeedState.Pending -> DynamicAccentState.PENDING
        else -> DynamicAccentState.FALLBACK
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = Typography()
    ) {
        // 全局按压指示器：14dp 圆角淡片（亮色主题色 20% / 深色白色 12%），
        // 替代 Material 默认的矩形 ripple。放在 MaterialTheme 内层才能读到
        // 当前配色（亮/暗决定淡片颜色）。
        val indication = pressIndication()
        CompositionLocalProvider(
            LocalDynamicAccentState provides dynamicAccentState,
            LocalRawAccentColor provides rawPrimary,
            LocalIndication provides indication,
            content = content
        )
    }
}

private fun lightScheme(primary: Color): ColorScheme {
    val onPrimary = readableOn(primary)
    return lightColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primary.copy(alpha = 0.14f).compositeOver(Color.White),
        onPrimaryContainer = primary.darken(0.35f),
        secondary = Color(0xFF6B6B70),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFF0F0F3),
        onSecondaryContainer = Color(0xFF111113),
        tertiary = primary,
        onTertiary = onPrimary,
        background = LightBackground,
        onBackground = Color(0xFF0A0A0B),
        surface = Color.White,
        onSurface = Color(0xFF0A0A0B),
        surfaceVariant = Color(0xFFF0F0F3),
        onSurfaceVariant = Color(0xFF8A8A8E),
        error = Color(0xFFFF3B30),
        // 未选中的输入框边框取这一色。原来是 #ECECEF，和白色 surface / #F4F4F6 背景
        // 只差几个色阶，1dp 边框在手机屏上等于看不见——这里调到肉眼可辨的浅灰。
        outline = Color(0xFFB8B8C0)
    )
}

private fun darkScheme(primary: Color): ColorScheme {
    val onPrimary = readableOn(primary)
    return darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primary.copy(alpha = 0.24f).compositeOver(DarkSurface),
        // 原来写死橙 #FFD8A8。浅色模式这一层跟随 primary 压暗，深色却固定橙色，
        // 换到冷色主题（尤其壁纸取色拿到蓝/绿）就成了「蓝底橙字」。改成中性近白：
        // 任意 primary 叠出来的容器层都够对比，也不再跟主题色抢眼。
        onPrimaryContainer = Color(0xFFF2F2F5),
        secondary = Color(0xFFB8B8BE),
        onSecondary = Color(0xFF17171A),
        secondaryContainer = Color(0xFF242428),
        onSecondaryContainer = Color(0xFFE7E7EA),
        tertiary = primary,
        onTertiary = onPrimary,
        background = DarkBackground,
        onBackground = Color(0xFFF5F5F7),
        surface = DarkSurface,
        onSurface = Color(0xFFF5F5F7),
        surfaceVariant = Color(0xFF242428),
        onSurfaceVariant = Color(0xFF8E8E93),
        error = Color(0xFFFF6B63),
        // 同浅色主题：#2A2A2E 贴在 #18181B 上看不出边界，提到可辨的深灰。
        outline = Color(0xFF4A4A52)
    )
}

private fun readableOn(color: Color): Color =
    if (color.luminance() > 0.55f) Color(0xFF111113) else Color.White

private fun Color.darken(amount: Float): Color = Color(
    red = (red * (1f - amount)).coerceIn(0f, 1f),
    green = (green * (1f - amount)).coerceIn(0f, 1f),
    blue = (blue * (1f - amount)).coerceIn(0f, 1f),
    alpha = alpha
)
