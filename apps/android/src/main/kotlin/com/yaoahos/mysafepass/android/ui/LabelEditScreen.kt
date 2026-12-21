package com.yaoahos.mysafepass.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 标签编辑页（新建 / 修改同一页）。
 *
 * 以前这里是 Dialog + 全屏 Surface：窗口不带系统栏 inset，标题栏被状态栏压住，
 * 看起来「顶部少了一块」；删除又是在关掉编辑弹窗之后才弹确认，
 * 于是确认框出现在列表页上方，观感就是「一删就退回了标签管理」。
 * 改成真正的页面后，顶栏、返回、转场都和其它页面一致，删除确认叠在本页之上，
 * 取消即回到编辑态，不再丢失正在输入的内容。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LabelEditScreen(
    viewModel: AppViewModel,
    state: AppUiState,
    labelId: String?
) {
    val label = labelId?.let { id ->
        state.activeVault?.labels?.firstOrNull { it.id == id }
    }
    // 库被切换、或这条标签在别处被删掉时，不把用户留在指向空对象的页面上。
    // 只在「当前仍是本页」时回退：本页自己删除了标签会先手动 goBack，
    // 若这里不加判断，删除协程跑得快时会再退一层，直接退回首页。
    LaunchedEffect(labelId, label) {
        if (labelId != null && label == null && state.screen is Screen.LabelEdit) {
            viewModel.goBack()
        }
    }

    var name by rememberSaveable(labelId) { mutableStateOf(label?.name.orEmpty()) }
    var color by rememberSaveable(labelId) {
        mutableIntStateOf(label?.color ?: labelPalette.first())
    }
    var sortOrder by rememberSaveable(labelId) {
        mutableStateOf((label?.sortOrder ?: 0).toString())
    }
    var showColorPicker by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current

    // 有改动才拦返回：新建页刚打开就退出不该弹确认。
    val dirty = name != label?.name.orEmpty() ||
        color != (label?.color ?: labelPalette.first()) ||
        sortOrder != (label?.sortOrder ?: 0).toString()
    // 顶栏返回与系统返回走同一条路径，避免只拦住了其中一边。
    val requestBack: () -> Unit = {
        if (dirty) {
            confirmDiscard = true
        } else {
            keyboard?.hide()
            viewModel.goBack()
        }
    }
    BackHandler { requestBack() }

    val canSave = name.isNotBlank()
    val save: () -> Unit = {
        val trimmed = name.trim()
        if (trimmed.isNotEmpty()) {
            val order = sortOrder.toIntOrNull() ?: 0
            if (label == null) {
                viewModel.addLabel(trimmed, color, order)
            } else {
                viewModel.updateLabel(
                    label.copy(name = trimmed, color = color, sortOrder = order)
                )
            }
            keyboard?.hide()
            viewModel.goBack()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    RipplelessIconButton(onClick = requestBack) {
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "返回"
                        )
                    }
                },
                title = {
                    Text(
                        if (label == null) "新建标签" else "编辑标签",
                        fontWeight = FontWeight.Bold,
                        fontSize = 21.sp
                    )
                },
                actions = {
                    // 顶栏保存按钮：对钩图标，未满足保存条件时整体置灰。
                    RipplelessIconButton(onClick = save, enabled = canSave) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = "保存",
                            tint = if (canSave) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("标签名称") },
                singleLine = true,
                colors = safeFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LabelGlyph(color = Color(color), size = 28.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("标签颜色", fontSize = 15.sp)
                    Text(
                        String.format(java.util.Locale.US, "#%06X", color and 0xFFFFFF),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { showColorPicker = true }) {
                    Text("选择颜色")
                }
            }

            Spacer(Modifier.height(18.dp))
            OutlinedTextField(
                value = sortOrder,
                onValueChange = { value ->
                    if (value.isEmpty() || value.toIntOrNull() != null) sortOrder = value
                },
                label = { Text("排序") },
                placeholder = { Text("0") },
                singleLine = true,
                colors = safeFieldColors(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done
                ),
                supportingText = {
                    Text("填入数字，数字越小越靠前；会同步影响密码库顶部的标签顺序")
                },
                modifier = Modifier.fillMaxWidth()
            )

            if (label != null) {
                Spacer(Modifier.height(28.dp))
                TextButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("删除标签", color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showColorPicker) {
        LabelColorPickerDialog(
            selected = color,
            onSelect = {
                color = it
                showColorPicker = false
            },
            onDismiss = { showColorPicker = false }
        )
    }

    // 确认框叠在本页之上：取消只关掉这一层，编辑内容原样保留。
    if (confirmDelete && label != null) {
        ConfirmDialog(
            title = "删除标签",
            text = "删除“${label.name}”后，条目上的这个标签也会被移除。",
            confirmText = "删除",
            destructive = true,
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                viewModel.deleteLabel(label.id)
                viewModel.goBack()
            }
        )
    }

    if (confirmDiscard) {
        ConfirmDialog(
            title = "放弃修改",
            text = "标签还没有保存，返回后本次修改会丢失。",
            confirmText = "放弃",
            destructive = true,
            onDismiss = { confirmDiscard = false },
            onConfirm = {
                confirmDiscard = false
                keyboard?.hide()
                viewModel.goBack()
            }
        )
    }
}
