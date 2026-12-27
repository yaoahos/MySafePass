package com.yaoahos.mysafepass.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog as M3AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

/** 全应用弹窗统一圆角，与 [InputDialog] 等自绘对话框保持一致。 */
val AppDialogShape: Shape = RoundedCornerShape(22.dp)

/**
 * 全应用统一的弹窗外壳：转发给 M3 AlertDialog，只替换容器底、描边与圆角。
 *
 * M3 默认用 `surfaceContainerHigh`（浅色偏灰紫）并叠加 6dp tonalElevation，
 * 与页面卡片、输入类弹窗的纯 `surface` 不一致，看起来突兀且发灰。
 * 这里统一取 `surface` + `tonalElevation = 0.dp`，边界交给柔和描边表达。
 */
@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    shape: Shape = AppDialogShape,
    containerColor: Color = dialogContainerColor(),
    iconContentColor: Color = AlertDialogDefaults.iconContentColor,
    titleContentColor: Color = AlertDialogDefaults.titleContentColor,
    textContentColor: Color = AlertDialogDefaults.textContentColor,
    tonalElevation: Dp = 0.dp,
    properties: DialogProperties = DialogProperties()
) {
    M3AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier.border(1.dp, dialogOutlineColor(), shape),
        dismissButton = dismissButton,
        icon = icon,
        title = title,
        text = text,
        shape = shape,
        containerColor = containerColor,
        iconContentColor = iconContentColor,
        titleContentColor = titleContentColor,
        textContentColor = textContentColor,
        tonalElevation = tonalElevation,
        properties = properties
    )
}

/** 弹窗容器色：与卡片、输入类弹窗同用主题 surface，不再发灰。 */
@Composable
fun dialogContainerColor(): Color = MaterialTheme.colorScheme.surface

/** 弹窗描边：浅色取可辨的浅灰，深色取低透明白，保证与遮罩、页面边界清晰。 */
@Composable
fun dialogOutlineColor(): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (dark) Color.White.copy(alpha = 0.14f)
    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
}

/**
 * 选择型弹窗的统一选项行：
 * - 1dp 柔和描边，选中时用主题色描边与底色区分；
 * - 与全局一致的按压淡片（radius 12dp，仅一层，不叠系统波纹）；
 * - 用 `combinedClickable(onLongPress = {})` 拦截长按，长按取消时不会触发选中。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SelectionDialogRow(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(if (selected) selectedRowBackground() else Color.Transparent, shape)
            .border(
                1.dp,
                if (selected) selectedControlOutlineColor() else softControlOutlineColor(),
                shape
            )
            .pressFeedback(interaction, radius = 12.dp)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onLongClick = {},
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}
