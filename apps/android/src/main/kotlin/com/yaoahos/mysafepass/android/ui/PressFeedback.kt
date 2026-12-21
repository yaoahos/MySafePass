package com.yaoahos.mysafepass.android.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Indication
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 全应用统一的按压反馈（口径参照 MyFileBox 的 PressFeedback）：
 * **只做视觉，不做任何震动**。亮片用主题色 10%（深色下白色 8%），圆角 14dp。
 *
 * 1. 按下 60ms 亮起、松开 200ms 淡出；
 * 2. 轻点时按下/抬起可能落在同一帧，额外挂一路「收到 Release 就亮 180ms」兜底；
 * 3. 长按结束不补兜底光，抬手即淡出。
 */
object PressFeedback {
    const val RISE_MS = 60
    const val FALL_MS = 200
    const val TAP_MS = 180L
    const val LONG_PRESS_THRESHOLD_MS = 400L
    const val PRESSED_SCALE = 1f
}

/** 按压淡片的圆角，与 MyFileBox 一致。 */
private val DEFAULT_PRESS_RADIUS = 14.dp

@Composable
fun MutableInteractionSource.collectPressedWithTap(): State<Boolean> {
    val pressed by collectIsPressedAsState()
    var tapped by remember { mutableStateOf(false) }
    LaunchedEffect(this) {
        var startedAt = 0L
        interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> startedAt = System.currentTimeMillis()
                is PressInteraction.Release -> {
                    val held = if (startedAt > 0L) System.currentTimeMillis() - startedAt else 0L
                    if (held < PressFeedback.LONG_PRESS_THRESHOLD_MS) {
                        tapped = true
                        delay(PressFeedback.TAP_MS)
                        tapped = false
                    }
                }
                else -> Unit
            }
        }
    }
    val pressedState = rememberUpdatedState(pressed)
    val tappedState = rememberUpdatedState(tapped)
    return remember { derivedStateOf { pressedState.value || tappedState.value } }
}

@Composable
fun pressLevel(pressed: Boolean, enabled: Boolean = true): Float {
    val active = enabled && pressed
    val level by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (active) PressFeedback.RISE_MS else PressFeedback.FALL_MS,
            easing = PageMotion.Easing
        ),
        label = "press-level"
    )
    return level
}

/**
 * 按压淡片颜色：亮色主题用主题色的 10%，深色主题用白色 8%。
 * 与 Material 3 自带 ripple 的按压强度（约 10%）对齐，深色下主色压不出变化，换白。
 */
@Composable
fun pressFill(): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (dark) Color.White.copy(alpha = 0.08f)
    else MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
}

/**
 * 全局按压指示器：替代 Material 默认的矩形 ripple，按 14dp 圆角铺一块主题色淡片。
 *
 * 之所以做成全局 Indication 而不是逐个控件改：`clickable` / `combinedClickable`
 * 默认都读取 `LocalIndication`，替换一次就能覆盖列表行、设置项、卡片、菜单项。
 * 需要特殊圆角（分段选项、圆形按钮）的位置再显式叠 [pressFeedback]。
 */
@Composable
fun pressIndication(radius: Dp = DEFAULT_PRESS_RADIUS): Indication {
    val fill = pressFill()
    return remember(fill, radius) { PressIndication(fill, radius) }
}

private class PressIndication(
    private val color: Color,
    private val radius: Dp
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        PressIndicationNode(color, radius, interactionSource)

    override fun equals(other: Any?): Boolean =
        other is PressIndication && other.color == color && other.radius == radius

    override fun hashCode(): Int = 31 * color.hashCode() + radius.hashCode()
}

private class PressIndicationNode(
    private val color: Color,
    private val radius: Dp,
    private val interactionSource: InteractionSource
) : Modifier.Node(), DrawModifierNode {
    private val level = Animatable(0f)
    private var collectJob: Job? = null

    override fun onAttach() {
        collectJob = coroutineScope.launch {
            var startedAt = 0L
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> {
                        startedAt = System.currentTimeMillis()
                        launch {
                            level.animateTo(
                                1f,
                                tween(PressFeedback.RISE_MS, easing = PageMotion.Easing)
                            )
                        }
                    }
                    is PressInteraction.Release -> {
                        val held = if (startedAt > 0L) {
                            System.currentTimeMillis() - startedAt
                        } else {
                            0L
                        }
                        launch {
                            if (held < PressFeedback.LONG_PRESS_THRESHOLD_MS) {
                                // 轻点兜底：先亮住 180ms 再淡出，保证「点了有反应」。
                                level.animateTo(1f, tween(1))
                                delay(PressFeedback.TAP_MS)
                            }
                            level.animateTo(
                                0f,
                                tween(PressFeedback.FALL_MS, easing = PageMotion.Easing)
                            )
                        }
                    }
                    is PressInteraction.Cancel -> {
                        launch {
                            level.animateTo(
                                0f,
                                tween(PressFeedback.FALL_MS, easing = PageMotion.Easing)
                            )
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    override fun onDetach() {
        collectJob?.cancel()
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val lv = level.value
        if (lv <= 0.001f) return
        val r = radius.toPx().coerceAtMost(size.minDimension / 2f)
        drawRoundRect(
            color = color.copy(alpha = color.alpha * lv),
            cornerRadius = CornerRadius(r, r)
        )
    }
}

/**
 * 按圆角路径自绘的按压淡片（不建离屏图层、不 clip）。
 *
 * 配合 `clickable(indication = null)` 使用；[radius] 跟着宿主形状走。
 */
@Composable
fun Modifier.pressFeedback(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    overrideColor: Color? = null,
    radius: Dp = DEFAULT_PRESS_RADIUS,
    forceLit: Boolean = false
): Modifier = composed {
    val pressedNow by interactionSource.collectPressedWithTap()
    val level = pressLevel(forceLit || pressedNow, enabled)
    val fill = overrideColor ?: pressFill()
    val levelState = rememberUpdatedState(level)
    val fillState = rememberUpdatedState(fill)
    drawWithCache {
        val outline = RoundedCornerShape(radius).createOutline(Size(size.width, size.height), layoutDirection, this)
        val path = Path().apply { addOutline(outline) }
        onDrawBehind {
            if (!enabled) return@onDrawBehind
            val lv = levelState.value
            if (lv <= 0.001f) return@onDrawBehind
            val c = fillState.value
            drawPath(path, c.copy(alpha = c.alpha * lv))
        }
    }
}

// ------------------------------------------------------------------ 配色辅助

/** 按钮 / 选项片的柔和描边（与 MyFileBox 同口径）。 */
@Composable
internal fun softControlOutlineColor(semantic: Color? = null): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    if (semantic != null) return semantic.copy(alpha = if (dark) 0.34f else 0.24f)
    return if (dark) Color.White.copy(alpha = 0.09f)
    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.36f)
}

/** 选中态选项片的描边：保留主题色辨识度，但比实心 primary 柔一档。 */
@Composable
internal fun selectedControlOutlineColor(): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.48f else 0.36f)
}

/** 弹窗次级按钮底色：淡主题底（深色下白色 14%）。 */
@Composable
internal fun dialogButtonContainer(): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (dark) Color.White.copy(alpha = 0.14f)
    else MaterialTheme.colorScheme.primary.copy(alpha = 0.18f).compositeOver(Color.White)
}

/**
 * 多选选中行的底色：直接用主题色的实心叠加（亮色 24% / 深色 30%）。
 *
 * 不用 `primaryContainer`：它在亮色主题下是 14% 主色混白，太淡（用户反馈
 * 「选中色还是淡了一些」）。这里加深到 24%，视觉权重稳定压过瞬时按压淡片
 * （亮色 10% / 深色 8%），「选中深、反馈淡」的层次才读得出来。
 * 与 MyFileBox 的 `selectedRowBackground()` 同口径。
 */
@Composable
fun selectedRowBackground(): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.30f else 0.24f)
}

// ------------------------------------------------------------------ 顶栏图标按钮

/**
 * 只点击、不画系统波纹的 clickable。
 *
 * M3 的 `IconButton` 内部自带 ripple（读 `LocalIndication`），调用方若再叠
 * [pressFeedback]，一次点击会同时亮起「系统波纹 + 自绘淡片」两层——同一个按钮
 * 出现两个触感反馈。用本函数（`indication = null`）从根上不画波纹，反馈只交给
 * [pressFeedback] 一层，与全应用口径一致。
 */
@Composable
fun Modifier.hapticClickable(
    interactionSource: MutableInteractionSource? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val currentClick = rememberUpdatedState(onClick)
    clickable(
        interactionSource = source,
        indication = null,
        enabled = enabled,
        onClick = { currentClick.value.invoke() }
    )
}

/**
 * 顶栏 / 工具条图标按钮的统一入口：**只有一层按压反馈**。
 *
 * 取代各处裸用的 M3 `IconButton`（自带系统波纹，与全局圆角淡片口径不一致，
 * 再叠自绘淡片就成了两层）。这里用 [Box] + [hapticClickable] + [pressFeedback]，
 * 圆形淡片铺满按钮，只保留全应用统一的一层反馈。
 *
 * 默认 40dp：与现有顶栏口径一致（M3 IconButton 的 48dp 最小触控区会把标题栏
 * 撑高，进入选择态时整页跳动）。半径 20dp 让淡片在 40dp 方形上呈圆形。
 */
@Composable
fun RipplelessIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier.size(40.dp),
    enabled: Boolean = true,
    radius: Dp = 20.dp,
    content: @Composable () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .hapticClickable(interactionSource = interaction, enabled = enabled, onClick = onClick)
            .pressFeedback(interaction, radius = radius, enabled = enabled),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
