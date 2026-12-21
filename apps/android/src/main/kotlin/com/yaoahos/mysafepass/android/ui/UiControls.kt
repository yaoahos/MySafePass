package com.yaoahos.mysafepass.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 多选勾标记：主题色实心圆 + 实心勾（参照 MyFileBox）。
 *
 * 不用 `Icons.Filled.CheckCircle` 直接 tint：那个图标的勾是镂空的，底下的
 * 图标/颜色会透出来，看起来像被遮掉一块。
 */
@Composable
fun SelectedCheck(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp
) {
    val primary = MaterialTheme.colorScheme.primary
    val surface = MaterialTheme.colorScheme.surface
    val checkColor = if (primary.luminance() > 0.55f) Color(0xFF101828) else Color.White
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(primary)
            .border(1.5.dp, surface, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Filled.Check,
            contentDescription = "已选择",
            tint = checkColor,
            modifier = Modifier.size(size * 0.66f)
        )
    }
}

/** 未选中时的空心位置占位：与 [SelectedCheck] 同尺寸，切换时行不抖动。 */
@Composable
fun UnselectedCheck(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .border(1.5.dp, softControlOutlineColor(), CircleShape)
    )
}

/** 多选标记：选中画实心勾，未选中画同尺寸空心圈。 */
@Composable
fun SelectionMark(
    selected: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp
) {
    if (selected) SelectedCheck(modifier, size) else UnselectedCheck(modifier, size)
}

/**
 * 分段选项（参照 MyFileBox 的 SettingsSegmentedRow）：
 * 每片独立圆角、彼此留 8dp、各带柔和描边；选中态用 primaryContainer + 主题色描边。
 */
@Composable
fun <T> SegmentedOptionRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable (T, String) -> Unit = { value, text ->
        Text(
            text,
            fontSize = 13.5.sp,
            fontWeight = if (value == selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (value == selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
) {
    if (options.isEmpty()) return
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (value, text) ->
            val active = value == selected
            val interaction = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .weight(1f)
                    .background(
                        if (active) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape
                    )
                    .border(
                        1.dp,
                        if (active) selectedControlOutlineColor() else softControlOutlineColor(),
                        shape
                    )
                    .pressFeedback(interaction, radius = 14.dp)
                    .clickable(interactionSource = interaction, indication = null, onClick = { onSelect(value) })
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                label(value, text)
            }
        }
    }
}

/**
 * 弹窗文字按钮（参照 MyFileBox 的 DialogTextButton）：
 * 推荐动作填充主色、危险动作错误色、次要动作淡主题底、禁用态淡灰；
 * 40dp 高、12dp 圆角，关闭 M3 的 48dp 最小触控尺寸，避免底色/描边/亮片不同形。
 */
@Composable
fun DialogTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    destructive: Boolean = false,
    neutral: Boolean = false,
    recommended: Boolean = false
) {
    val interaction = remember { MutableInteractionSource() }
    val scheme = MaterialTheme.colorScheme
    val container: Color
    val content: Color
    val outlineSemantic: Color?
    when {
        !enabled -> {
            container = dialogButtonContainer().copy(alpha = 0.50f)
            content = scheme.onSurface.copy(alpha = 0.38f)
            outlineSemantic = null
        }
        destructive -> {
            container = scheme.error.copy(alpha = 0.13f)
            content = scheme.error
            outlineSemantic = scheme.error
        }
        recommended -> {
            container = scheme.primary
            content = scheme.onPrimary
            outlineSemantic = null
        }
        neutral -> {
            container = dialogButtonContainer().copy(alpha = 0.62f)
            content = scheme.onSurfaceVariant
            outlineSemantic = scheme.primary
        }
        else -> {
            container = dialogButtonContainer()
            content = scheme.onSurface
            outlineSemantic = scheme.primary
        }
    }
    val finalContent = if (recommended && enabled) scheme.onPrimary else content
    val disabledContainer = dialogButtonContainer().copy(alpha = 0.45f)
    val outlineModifier = if (enabled && recommended) Modifier
    else Modifier.border(1.dp, softControlOutlineColor(outlineSemantic), RoundedCornerShape(12.dp))
    // 只让 M3 自带 ripple 决定按压色（与全局淡片同强度）：文字仍用 finalContent 单独着色。
    // 以前在 TextButton 上再叠一层 pressOverlay，会同时出现波纹和亮片两层反馈。
    val rippleTint = when {
        recommended -> scheme.onPrimary
        destructive -> scheme.error
        else -> scheme.primary
    }

    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
        TextButton(
            onClick = onClick,
            enabled = enabled,
            interactionSource = interaction,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.textButtonColors(
                containerColor = container,
                contentColor = rippleTint,
                disabledContainerColor = disabledContainer,
                disabledContentColor = scheme.onSurface.copy(alpha = 0.38f)
            ),
            modifier = modifier
                .height(40.dp)
                .then(outlineModifier)
        ) {
            Text(text, fontSize = 14.sp, maxLines = 1, color = finalContent)
        }
    }
}
