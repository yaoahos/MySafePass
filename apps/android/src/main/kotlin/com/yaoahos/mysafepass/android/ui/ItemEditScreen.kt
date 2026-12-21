package com.yaoahos.mysafepass.android.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yaoahos.mysafepass.android.security.ClipboardHelper
import com.yaoahos.mysafepass.core.model.Field
import com.yaoahos.mysafepass.core.model.FieldType
import com.yaoahos.mysafepass.core.model.MAX_FIELD_FILE_BYTES
import com.yaoahos.mysafepass.core.model.TemplateCatalog
import com.yaoahos.mysafepass.core.model.VaultItem
import com.yaoahos.mysafepass.core.model.newId
import com.yaoahos.mysafepass.core.security.GeneratorOptions
import com.yaoahos.mysafepass.core.security.PasswordGenerator
import com.yaoahos.mysafepass.core.security.PasswordStrength
import com.yaoahos.mysafepass.core.security.Totp
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ItemEditScreen(
    viewModel: AppViewModel,
    state: AppUiState,
    itemId: String?,
    returnToView: Boolean = false
) {
    val existing = remember(itemId) { itemId?.let { state.activeVault?.item(it) } }
    // 当前所在的标签分类（「全部」时为空）。新建条目、以及「保存并继续新建」
    // 都用它作为默认标签，免得每建一条都要重新点一次标签。
    val defaultLabelId = remember(state.filterLabelId, state.activeVault?.labels) {
        state.filterLabelId?.takeIf { id ->
            state.activeVault?.labels?.any { it.id == id } == true
        }
    }
    var item by remember(itemId) {
        val initial = existing?.deepCopy() ?: run {
            val created = TemplateCatalog.createItem(TemplateCatalog.LOGIN)
            if (defaultLabelId != null) {
                created.copy(labelIds = mutableListOf(defaultLabelId))
            } else {
                created
            }
        }
        mutableStateOf(initial.withUrlBeforeAccount())
    }
    // 进入页面时的快照：用于判断是否有未保存改动，避免误触返回静默丢数据。
    val originalItem = remember(itemId) { item }
    val dirty = item != originalItem
    var showDiscardConfirm by remember { mutableStateOf(false) }
    val requestClose = {
        if (dirty) showDiscardConfirm = true else viewModel.goBack()
    }
    // 系统返回键 / 手势返回也走同一条确认路径（AppRoot 的 BackHandler 会被这里覆盖）。
    BackHandler { requestClose() }

    var showAddField by remember { mutableStateOf(false) }
    var showGenerator by remember { mutableStateOf(false) }
    var generatorTarget by remember { mutableStateOf(-1) }
    var showDelete by remember { mutableStateOf(false) }
    // 删字段 / 删备注：保存后才落盘，但点下去内容就从表单里消失，仍先确认一次。
    var pendingRemoval by remember { mutableStateOf<PendingFieldRemoval?>(null) }
    var showLabel by remember { mutableStateOf(false) }
    var showNotesMeta by remember { mutableStateOf(false) }
    var titleError by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val validateItem: () -> String? = {
        if (item.title.isBlank()) {
            titleError = true
            "请填写标题后再进行操作"
        } else {
            null
        }
    }

    val saveAndClose = {
        val error = validateItem()
        if (error != null) {
            viewModel.showError(error)
        } else {
            viewModel.saveItem(
                item,
                returnScreen = if (returnToView) Screen.ViewItem(item.id) else null
            )
        }
    }

    val iconPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        ExternalUi.end()
        if (uri != null) {
            IconCodec.encodeIcon(context, uri)
                .onSuccess { encoded ->
                    item = item.copy(iconKey = "custom", iconData = encoded)
                }
                .onFailure { error ->
                    viewModel.showError(error.message ?: "无法读取图片")
                }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    RipplelessIconButton(onClick = requestClose) {
                        Icon(Icons.Outlined.Close, contentDescription = "关闭")
                    }
                },
                title = { Text("密码", fontWeight = FontWeight.Bold) },
                actions = {
                    // 顶栏保存按钮：对钩图标（参照 MyFileBox），不再用文字「保存」。
                    RipplelessIconButton(onClick = saveAndClose) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = "保存",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    // 更多菜单（只有「移入回收站」一项）直接换成删除按钮。
                    if (existing != null) {
                        RipplelessIconButton(onClick = { showDelete = true }) {
                            Icon(
                                Icons.Outlined.Delete,
                                contentDescription = "移入回收站",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        val fieldColors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            focusedContainerColor = MaterialTheme.colorScheme.background,
            unfocusedContainerColor = MaterialTheme.colorScheme.background,
            cursorColor = MaterialTheme.colorScheme.primary
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                                .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                OutlinedTextField(
                    value = item.title,
                    onValueChange = {
                        item = item.copy(title = it)
                        if (it.isNotBlank()) titleError = false
                    },
                    label = { Text("标题") },
                    placeholder = { Text("输入标题") },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    singleLine = true,
                    isError = titleError,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .weight(1f)
                        .height(64.dp)
                )
                Spacer(Modifier.width(14.dp))
                Box(modifier = Modifier.size(64.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { ExternalUi.begin(); iconPicker.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) {
                        ItemIcon(item = item, size = 56.dp, corner = 16.dp)
                    }
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .align(Alignment.BottomEnd)
                            .clip(CircleShape)
                            // 原先底色用 surfaceVariant + 白色图标，浅色主题下几乎看不见；
                            // 改成主题色实底 + onPrimary，任何配色下都清晰。
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable { ExternalUi.begin(); iconPicker.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.Edit,
                            contentDescription = "更换图标",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            val notesIndex = if (item.notesPosition < 0) {
                item.fields.size
            } else {
                item.notesPosition.coerceIn(0, item.fields.size)
            }
            var fieldIndex = 0
            repeat(item.fields.size + 1) { position ->
                if (position == notesIndex) {
                    if (item.notes.isNotBlank()) {
                        NotesEditorBox(
                            value = item.notes,
                            label = item.notesLabel,
                            type = item.notesType,
                            colors = fieldColors,
                            canMoveUp = notesIndex > 0,
                            canMoveDown = notesIndex < item.fields.size,
                            onValueChange = { item = item.copy(notes = it) },
                            onMoveUp = {
                                if (notesIndex > 0) item = item.copy(notesPosition = notesIndex - 1)
                            },
                            onMoveDown = {
                                if (notesIndex < item.fields.size) {
                                    item = item.copy(notesPosition = notesIndex + 1)
                                }
                            },
                            onEdit = { showNotesMeta = true },
                            onDelete = {
                                pendingRemoval = PendingFieldRemoval(
                                    title = "删除备注",
                                    text = "备注内容会被清空，保存后生效。"
                                ) {
                                    item = item.copy(
                                        notes = "",
                                        notesLabel = "备注",
                                        notesType = FieldType.MULTILINE,
                                        notesPosition = -1
                                    )
                                }
                            }
                        )
                    }
                } else {
                    val index = fieldIndex
                    val field = item.fields[index]
                    EditorFieldBox(
                        field = field,
                        colors = fieldColors,
                        canMoveUp = index > 0,
                        canMoveDown = index < item.fields.lastIndex,
                        onMoveUp = {
                            if (index > 0) {
                                item = item.copy(
                                    fields = item.fields.toMutableList().also {
                                        val previous = it[index - 1]
                                        it[index - 1] = it[index]
                                        it[index] = previous
                                    }
                                )
                            }
                        },
                        onMoveDown = {
                            if (index < item.fields.lastIndex) {
                                item = item.copy(
                                    fields = item.fields.toMutableList().also {
                                        val next = it[index + 1]
                                        it[index + 1] = it[index]
                                        it[index] = next
                                    }
                                )
                            }
                        },
                        onChange = { updated ->
                            item = item.copy(
                                fields = item.fields.toMutableList().also { it[index] = updated }
                            )
                        },
                        onDelete = {
                            val target = item.fields[index]
                            pendingRemoval = PendingFieldRemoval(
                                title = "删除字段",
                                text = "将移除字段「${target.label.ifBlank { "未命名" }}」，保存后生效。"
                            ) {
                                val at = item.fields.indexOfFirst { it.id == target.id }
                                if (at >= 0) {
                                    item = item.copy(
                                        fields = item.fields.toMutableList().also { it.removeAt(at) },
                                        notesPosition = if (item.notesPosition > at) {
                                            item.notesPosition - 1
                                        } else {
                                            item.notesPosition
                                        }
                                    )
                                }
                            }
                        },
                        onGenerate = {
                            generatorTarget = index
                            showGenerator = true
                        },
                        onNotice = { viewModel.showMessage(it) }
                    )
                    fieldIndex++
                }
                // 字段之间、字段与「添加字段」之间统一 10dp：以前这里 8dp，
                // 循环结束后又多叠了一个 8dp，导致按钮上方的行距是下方的两倍。
                Spacer(Modifier.height(10.dp))
            }

            CardAddAction(text = "添加字段") { showAddField = true }
            // 按钮上方与下方各留 10dp：按钮行高 44dp、文字居中，上下对称之后
            // 与上方输入框、下方白色卡片的间距在视觉上才一致（以前下方是 0）。
            Spacer(Modifier.height(10.dp))

            SectionCard(title = "标签") {
                if (state.activeVault?.labels.isNullOrEmpty()) {
                    Text("还没有标签", style = MaterialTheme.typography.bodySmall)
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        state.activeVault?.labels?.forEach { label ->
                            FilterChip(
                                selected = label.id in item.labelIds,
                                onClick = {
                                    item = item.copy(
                                        labelIds = if (label.id in item.labelIds) {
                                            item.labelIds.toMutableList().also { it.remove(label.id) }
                                        } else {
                                            item.labelIds.toMutableList().also { it.add(label.id) }
                                        }
                                    )
                                },
                                label = { Text(label.name) },
                                leadingIcon = { LabelGlyph(labelColor(label.color), 15.dp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }
                }
                // 与「添加字段」用同一个组件：图标左边缘与卡片内容左边缘对齐，
                // 不再为了迁就 chip 圆点而额外缩进 8dp。
                Spacer(Modifier.height(6.dp))
                            CardAddAction(text = "新建标签") { showLabel = true }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { item = item.copy(favorite = !item.favorite) }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (item.favorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                    contentDescription = null,
                    tint = if (item.favorite) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(8.dp))
                Text("收藏此条目")
                Spacer(Modifier.weight(1f))
                Switch(checked = item.favorite, onCheckedChange = { item = item.copy(favorite = it) })
            }

            if (existing == null) {
                OutlinedButton(
                    onClick = {
                        val error = validateItem()
                        if (error != null) {
                            viewModel.showError(error)
                        } else {
                            viewModel.saveItem(item, navigateBack = false)
                            val next = TemplateCatalog.createItem(TemplateCatalog.LOGIN).copy(id = newId())
                            item = if (defaultLabelId != null) {
                                next.copy(labelIds = mutableListOf(defaultLabelId))
                            } else {
                                next
                            }
                            titleError = false
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 34.dp, vertical = 8.dp)
                        .height(52.dp),
                    shape = RoundedCornerShape(50)
                ) {
                    Text("添加其它条目", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showAddField) {
        FieldDialog(
            initialLabel = "",
            initialType = FieldType.TEXT,
            title = "添加字段",
            confirmText = "添加",
            onDismiss = { showAddField = false },
            onConfirm = { label, type ->
                item = item.copy(
                    fields = (item.fields + Field(label = label, type = type, sensitive = type.masked)).toMutableList()
                )
                showAddField = false
            }
        )
    }

    var pendingGenerated by remember { mutableStateOf<String?>(null) }
    fun applyGenerated(password: String) {
        val index = generatorTarget
            .takeIf { it in item.fields.indices }
            ?: item.fields.indexOfFirst { it.type.obscured }
        item = if (index >= 0) {
            item.copy(
                fields = item.fields.toMutableList().also {
                    it[index] = it[index].copy(value = password)
                }
            )
        } else {
            item.copy(
                fields = (item.fields + Field(label = "密码", type = FieldType.PASSWORD, value = password, sensitive = true)).toMutableList()
            )
        }
        generatorTarget = -1
        showGenerator = false
    }

    if (showGenerator) {
        GeneratorDialog(
            onDismiss = { showGenerator = false },
            onUse = { password ->
                val index = generatorTarget
                    .takeIf { it in item.fields.indices }
                    ?: item.fields.indexOfFirst { it.type.obscured }
                val old = if (index >= 0) item.fields[index].value else ""
                if (old.isNotBlank() && old != password) {
                    // 目标字段已有值：先确认，避免「使用」一下静默覆盖原密码。
                    pendingGenerated = password
                } else {
                    applyGenerated(password)
                }
            }
        )
    }

    pendingGenerated?.let { generated ->
        AlertDialog(
            onDismissRequest = { pendingGenerated = null },
            title = { Text("替换已有密码？") },
            text = { Text("目标字段已有内容，生成的值会覆盖它。确定继续？") },
            confirmButton = {
                DialogTextButton(
                    text = "替换",
                    recommended = true,
                    onClick = {
                        pendingGenerated = null
                        applyGenerated(generated)
                    }
                )
            },
            dismissButton = {
                DialogTextButton(text = "取消", neutral = true, onClick = { pendingGenerated = null })
            }
        )
    }

    if (showLabel) {
        LabelEditDialog(
            initial = null,
            onDismiss = { showLabel = false },
            onConfirm = { name, color, sortOrder ->
                viewModel.addLabel(name, color, sortOrder)
                showLabel = false
            }
        )
    }

    if (showNotesMeta) {
        FieldDialog(
            initialLabel = item.notesLabel,
            initialType = item.notesType,
            title = "编辑字段",
            confirmText = "保存",
            onDismiss = { showNotesMeta = false },
            onConfirm = { label, type ->
                item = item.copy(notesLabel = label, notesType = type)
                showNotesMeta = false
            }
        )
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text("放弃未保存的修改？") },
            text = { Text("当前条目有改动尚未保存，离开后这些改动会丢失。") },
            confirmButton = {
                DialogTextButton(
                    text = "放弃改动",
                    destructive = true,
                    onClick = {
                        showDiscardConfirm = false
                        viewModel.goBack()
                    }
                )
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DialogTextButton(
                        text = "保存并离开",
                        recommended = true,
                        onClick = {
                            showDiscardConfirm = false
                            saveAndClose()
                        }
                    )
                    DialogTextButton(
                        text = "取消",
                        neutral = true,
                        onClick = { showDiscardConfirm = false }
                    )
                }
            }
        )
    }

    if (showDelete) {
        ConfirmDialog(
            title = "移入回收站",
            text = "条目会进入回收站，可稍后恢复。确定继续？",
            confirmText = "移入回收站",
            destructive = true,
            onDismiss = { showDelete = false },
            onConfirm = {
                showDelete = false
                viewModel.deleteItem(item.id)
                viewModel.navigate(Screen.Vault)
            }
        )
    }

    pendingRemoval?.let { pending ->
        ConfirmDialog(
            title = pending.title,
            text = pending.text,
            confirmText = "删除",
            destructive = true,
            onDismiss = { pendingRemoval = null },
            onConfirm = {
                pendingRemoval = null
                pending.action()
            }
        )
    }

}

/** 编辑页里等待确认的删除动作：标题、说明与真正执行的改动。 */
private class PendingFieldRemoval(
    val title: String,
    val text: String,
    val action: () -> Unit
)

@Composable
private fun NotesEditorBox(
    value: String,
    label: String,
    type: FieldType,
    colors: TextFieldColors,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onValueChange: (String) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = type != FieldType.MULTILINE,
            shape = RoundedCornerShape(12.dp),
            colors = colors,
            modifier = Modifier
                .weight(1f)
                .height(64.dp)
        )
        Column(
            // 与左侧输入框同高 64dp、图标与按钮整体居中：每行视觉高度一致，
            // 不会再出现字段行比标题行/备注行高出一截的参差。
            modifier = Modifier.width(40.dp).height(64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.AutoMirrored.Outlined.Notes,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Outlined.MoreVert,
                        contentDescription = "备注菜单",
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("上移") },
                        enabled = canMoveUp,
                        leadingIcon = { Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = null) },
                        onClick = {
                            menu = false
                            onMoveUp()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("下移") },
                        enabled = canMoveDown,
                        leadingIcon = { Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null) },
                        onClick = {
                            menu = false
                            onMoveDown()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("编辑") },
                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        onClick = {
                            menu = false
                            onEdit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("删除") },
                        leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                        onClick = {
                            menu = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorFieldBox(
    field: Field,
    colors: TextFieldColors,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onChange: (Field) -> Unit,
    onDelete: () -> Unit,
    onGenerate: () -> Unit,
    onNotice: (String) -> Unit
) {
    var menu by remember(field.id) { mutableStateOf(false) }
    var visible by remember(field.id) { mutableStateOf(false) }
    var edit by remember(field.id) { mutableStateOf(false) }
    var scan by remember(field.id) { mutableStateOf(false) }
    val context = LocalContext.current
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        ExternalUi.end()
        if (uri != null) {
            readSmallFile(context, uri)
                .onSuccess { (bytes, name, mime) ->
                    val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    // 重复选中同一个文件时不做替换：内容一致却改 updatedAt 会白白触发一次同步，
                    // 而且用户得不到任何反馈，会以为没点上。
                    if (encoded == field.value && name == field.fileName) {
                        onNotice("当前已是该文件，未做替换")
                        return@onSuccess
                    }
                    onChange(
                        field.copy(
                            value = encoded,
                            fileName = name,
                            fileMime = mime
                        )
                    )
                }
                .onFailure { error ->
                    onNotice(error.message ?: "无法读取文件")
                }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (field.type == FieldType.FILE) {
            // 字段名画在框线内（压在边框上），和其它类型的 OutlinedTextField 浮动标签一致。
            // 以前放在框外上方一行小字，比其它字段多出一行高度，看起来是另一种东西。
            FileFieldBox(
                label = field.label,
                field = field,
                onPick = { ExternalUi.begin(); filePicker.launch(arrayOf("*/*")) },
                onClear = { onChange(field.copy(value = "", fileName = "", fileMime = "")) },
                modifier = Modifier.weight(1f)
            )
        } else {
            // 动态验证码不是密码：框内不放任何按钮（不打点、不看、不扫），
            // 扫码入口在右侧 ⋮ 菜单里。
            val trailing: (@Composable () -> Unit)? = if (field.type.obscured) {
                {
                    IconButton(onClick = { visible = !visible }) {
                        Icon(
                            if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (visible) "隐藏密码" else "显示密码",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else {
                null
            }
            OutlinedTextField(
                value = field.value,
                onValueChange = { onChange(field.copy(value = it)) },
                label = { Text(if (field.label == "用户名") "账号" else field.label) },
                singleLine = field.type != FieldType.MULTILINE,
                minLines = 1,
                shape = RoundedCornerShape(12.dp),
                colors = colors,
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp),
                visualTransformation = if (field.type.obscured && !visible) {
                    PasswordVisualTransformation()
                } else {
                    VisualTransformation.None
                },
                keyboardOptions = when {
                    // 密码/秘密/动态验证码密钥不给输入法联想的机会，避免被记进用户词库。
                    field.type.masked -> KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        autoCorrectEnabled = false
                    )
                    field.type == FieldType.EMAIL -> KeyboardOptions(keyboardType = KeyboardType.Email)
                    field.type == FieldType.PHONE -> KeyboardOptions(keyboardType = KeyboardType.Phone)
                    field.type == FieldType.URL -> KeyboardOptions(keyboardType = KeyboardType.Uri)
                    else -> KeyboardOptions.Default
                },
                trailingIcon = trailing
            )
            if (scan) {
                QrScannerDialog(
                    onDismiss = { scan = false },
                    onDecoded = { text ->
                        scan = false
                        // 回填原文：otpauth:// 链接含 period/digits/algorithm 等参数，
                        // 只存 secret 会丢这些信息。
                        if (Totp.parse(text) != null) {
                            onChange(field.copy(value = text.trim()))
                            onNotice("已填入动态验证码密钥")
                        } else {
                            onNotice("这不是动态验证码密钥，换一个二维码试试")
                        }
                    }
                )
            }
        }
        Column(
            // 与左侧输入框同高 64dp、图标与按钮整体居中：每行视觉高度一致，
            // 不会再出现字段行比标题行/备注行高出一截的参差。
            modifier = Modifier.width(40.dp).height(64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                fieldTypeIcon(field.type),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Outlined.MoreVert,
                        contentDescription = "字段菜单",
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("上移") },
                        enabled = canMoveUp,
                        leadingIcon = { Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = null) },
                        onClick = {
                            menu = false
                            onMoveUp()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("下移") },
                        enabled = canMoveDown,
                        leadingIcon = { Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null) },
                        onClick = {
                            menu = false
                            onMoveDown()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("编辑") },
                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        onClick = {
                            menu = false
                            edit = true
                        }
                    )
                    HorizontalDivider()
                    // 动态验证码不给「复制」：复制密钥原文对生成动态码没有帮助，
                    // 真正要复制的是详情页里那 6 位码。
                    if (field.value.isNotBlank() &&
                        field.type != FieldType.FILE &&
                        field.type != FieldType.TOTP
                    ) {
                        DropdownMenuItem(
                            text = { Text("复制") },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                            onClick = {
                                menu = false
                                ClipboardHelper.copySensitive(context, field.value)
                            }
                        )
                    }
                    if (field.type == FieldType.TOTP) {
                        // 扫码入口：原来在输入框内，现在跟「生成密码」同一位置。
                        DropdownMenuItem(
                            text = { Text("扫码") },
                            leadingIcon = {
                                Icon(Icons.Outlined.QrCodeScanner, contentDescription = null)
                            },
                            onClick = {
                                menu = false
                                scan = true
                            }
                        )
                    } else if (field.type.masked) {
                        // 只有密码/秘密才有「生成密码」：动态验证码字段要的是密钥，塞随机密码没有意义。
                        DropdownMenuItem(
                            text = { Text("生成密码") },
                            leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                            onClick = {
                                menu = false
                                onGenerate()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("删除") },
                        leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                        onClick = {
                            menu = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }

    if (edit) {
        FieldDialog(
            initialLabel = field.label,
            initialType = field.type,
            title = "编辑字段",
            confirmText = "保存",
            onDismiss = { edit = false },
            onConfirm = { label, type ->
                onChange(
                    field.copy(
                        label = label,
                        type = type,
                        sensitive = type.masked,
                        // 从「文件」改成其它类型时丢掉文件内容与元数据，避免 base64 裸露成普通文本。
                        value = if (type == FieldType.FILE) field.value else if (field.type == FieldType.FILE) "" else field.value,
                        fileName = if (type == FieldType.FILE) field.fileName else "",
                        fileMime = if (type == FieldType.FILE) field.fileMime else ""
                    )
                )
                edit = false
            }
        )
    }
}

private fun fieldTypeIcon(type: FieldType): ImageVector = when (type) {
    FieldType.PASSWORD -> Icons.Outlined.VpnKey
    FieldType.SECRET -> Icons.Outlined.Lock
    FieldType.TOTP -> Icons.Outlined.Schedule
    FieldType.URL -> Icons.Outlined.Link
    FieldType.EMAIL -> Icons.Outlined.Email
    FieldType.PHONE -> Icons.Outlined.Phone
    FieldType.MULTILINE -> Icons.AutoMirrored.Outlined.Notes
    FieldType.FILE -> Icons.Outlined.AttachFile
    else -> Icons.Outlined.Person
}

/** 需要遮挡显示的字段类型：密码、秘密与 TOTP 密钥。 */
private val FieldType.masked: Boolean
    get() = this == FieldType.PASSWORD || this == FieldType.SECRET || this == FieldType.TOTP

/**
 * 输入框里要打点遮挡的类型：只有密码与秘密。
 *
 * 动态验证码（TOTP）虽然也是敏感值，但用户要看的是它生成的 6 位码，
 * 把密钥打成一排圆点既没意义、又跟「这不是密码」的定位冲突。
 */
private val FieldType.obscured: Boolean
    get() = this == FieldType.PASSWORD || this == FieldType.SECRET


/** 文件字段的选择框：未选时点按选文件，已选时显示文件名与大小。 */
@Composable
private fun FileFieldBox(
    label: String,
    field: Field,
    onPick: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bytes = remember(field.value) { field.fileBytes() }
    // 清除文件同样要先确认：附件内容一旦清掉，得重新选文件才能找回。
    var confirmClear by remember(field.id) { mutableStateOf(false) }
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                .clickable(onClick = onPick)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.AttachFile,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (bytes == null) "选择文件" else field.fileName.ifBlank { "文件" },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (bytes == null) "单个文件，不超过 50KB"
                    else "${formatFileSize(bytes.size)} · 点按更换",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (bytes != null) {
                IconButton(onClick = { confirmClear = true }) {
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = "清除文件",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
        if (confirmClear) {
            ConfirmDialog(
                title = "清除文件",
                text = "将移除此字段上的附件，保存后生效。",
                confirmText = "清除",
                destructive = true,
                onDismiss = { confirmClear = false },
                onConfirm = {
                    confirmClear = false
                    onClear()
                }
            )
        }
        if (label.isNotBlank()) {
            // 压在上边框上：偏移半个行高，背景用页面底色「咬」出缺口，
            // 视觉上与 Material3 的 OutlinedTextField 标签完全一致。
            Text(
                label,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = 16.dp, y = (-8).dp)
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 4.dp)
            )
        }
    }
}

private fun formatFileSize(size: Int): String = when {
    size < 1024 -> "$size B"
    size < 1024 * 1024 -> "%.1f KB".format(size / 1024.0)
    else -> "%.1f MB".format(size / (1024.0 * 1024.0))
}

/** 读取并限制 ≤50KB 的单个文件：返回 原始字节、显示名、MIME。 */
private fun readSmallFile(context: Context, uri: Uri): Result<Triple<ByteArray, String, String>> =
    runCatching {
        val resolver = context.contentResolver
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalArgumentException("无法读取文件")
        if (bytes.size > MAX_FIELD_FILE_BYTES) {
            throw IllegalArgumentException("文件 ${formatFileSize(bytes.size)} 超过 50KB，无法存入字段")
        }
        var name = "文件"
        resolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) {
                name = cursor.getString(index)?.ifBlank { name } ?: name
            }
        }
        val mime = resolver.getType(uri) ?: "application/octet-stream"
        Triple(bytes, name, mime)
    }

@Composable
private fun FieldDialog(
    initialLabel: String,
    initialType: FieldType,
    title: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: (String, FieldType) -> Unit
) {
    var label by remember { mutableStateOf(initialLabel) }
    var type by remember { mutableStateOf(initialType) }
    InputDialog(
        title = title,
        onDismiss = onDismiss,
        confirmText = confirmText,
        // 字段名留空时用类型名兜底：以前一律叫「自定义字段」，
        // 加两个空名字段后列表里全是同名项，看不出哪个是密码、哪个是网址。
        onConfirm = { onConfirm(label.trim().ifBlank { typeLabel(type) }, type) }
    ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("字段名") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = safeFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    "字段类型",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                // 「多行文本」不列为可选字段类型（备注已承担长文本场景，
                // 已有的 MULTILINE 字段仍按原样显示与编辑）；动态验证码排最后。
                listOf(
                    FieldType.TEXT, FieldType.PASSWORD,
                    FieldType.SECRET, FieldType.URL,
                    FieldType.EMAIL, FieldType.PHONE,
                    FieldType.FILE, FieldType.TOTP
                ).chunked(2).forEach { rowTypes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowTypes.forEach { option ->
                            TypeChoiceCard(
                                type = option,
                                selected = type == option,
                                onClick = { type = option },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowTypes.size == 1) Spacer(Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                }
                if (type == FieldType.FILE) {
                    Text(
                        "文件内容会加密存进密码库，单个文件不超过 50KB。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (type == FieldType.TOTP) {
                    Text(
                        "把网站给出的 otpauth:// 链接或 Base32 密钥字符串填进字段值，" +
                            "详情页会实时生成 6 位动态码，用于 GitHub 等双因素登录。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
    }
}

/** 类型选择卡片：图标 + 名称，选中时主色描边，与图标选择控件同一套视觉语言。 */
@Composable
private fun TypeChoiceCard(
    type: FieldType,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = RoundedCornerShape(13.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            fieldTypeIcon(type),
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            typeLabel(type),
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun typeLabel(type: FieldType): String = when (type) {
    FieldType.TEXT -> "文本"
    FieldType.PASSWORD -> "密码"
    FieldType.SECRET -> "秘密"
    FieldType.TOTP -> "动态验证码"
    FieldType.URL -> "网址"
    FieldType.EMAIL -> "邮箱"
    FieldType.PHONE -> "电话"
    FieldType.MULTILINE -> "多行文本"
    FieldType.FILE -> "文件"
}

@Composable
fun GeneratorDialog(onDismiss: () -> Unit, onUse: (String) -> Unit) {
    val context = LocalContext.current
    var passwordMode by remember { mutableStateOf(true) } // true=随机密码 false=口令短语
    var length by remember { mutableStateOf(20f) }
    var wordCount by remember { mutableStateOf(4f) }
    var lowercase by remember { mutableStateOf(true) }
    var uppercase by remember { mutableStateOf(true) }
    var digits by remember { mutableStateOf(true) }
    var symbols by remember { mutableStateOf(true) }
    var excludeAmbiguous by remember { mutableStateOf(true) }
    var capitalize by remember { mutableStateOf(true) }
    var includeNumber by remember { mutableStateOf(true) }
    var seed by remember { mutableStateOf(0) }
    val options = GeneratorOptions(
        length = length.toInt(),
        lowercase = lowercase,
        uppercase = uppercase,
        digits = digits,
        symbols = symbols,
        excludeAmbiguous = excludeAmbiguous
    )
    val preview = remember(options, seed, passwordMode, wordCount, capitalize, includeNumber) {
        if (passwordMode) PasswordGenerator.generate(options)
        else PasswordGenerator.passphrase(wordCount.toInt(), "-", capitalize, includeNumber)
    }
    val strength = remember(preview) { PasswordStrength.evaluate(preview) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("生成密码") },
        text = {
            Column {
                SegmentedOptionRow(
                    options = listOf(true to "随机密码", false to "口令短语"),
                    selected = passwordMode,
                    onSelect = { passwordMode = it },
                    modifier = Modifier.padding(horizontal = 0.dp)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    preview,
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
                        .padding(12.dp)
                )
                Spacer(Modifier.height(6.dp))
                Row {
                    TextButton(onClick = { seed++ }) { Text("重新生成") }
                    TextButton(onClick = {
                        ClipboardHelper.copySensitive(context, preview)
                        Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
                    }) { Text("复制") }
                }
                StrengthBar(strength)
                Spacer(Modifier.height(8.dp))
                if (passwordMode) {
                    Text("长度：${length.toInt()}")
                    Slider(value = length, onValueChange = { length = it }, valueRange = 8f..64f, steps = 55)
                    ToggleRow("小写字母", lowercase) { lowercase = it }
                    ToggleRow("大写字母", uppercase) { uppercase = it }
                    ToggleRow("数字", digits) { digits = it }
                    ToggleRow("特殊符号", symbols) { symbols = it }
                    ToggleRow("排除易混淆字符", excludeAmbiguous) { excludeAmbiguous = it }
                } else {
                    Text("单词数：${wordCount.toInt()}")
                    Slider(value = wordCount, onValueChange = { wordCount = it }, valueRange = 3f..8f, steps = 5)
                    ToggleRow("首字母大写", capitalize) { capitalize = it }
                    ToggleRow("附加数字", includeNumber) { includeNumber = it }
                }
            }
        },
        confirmButton = {
            DialogTextButton(text = "使用", recommended = true, onClick = { onUse(preview) })
        },
        dismissButton = { DialogTextButton(text = "取消", neutral = true, onClick = onDismiss) }
    )
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SelectionMark(selected = checked)
        Spacer(Modifier.width(10.dp))
        Text(label)
    }
}

private fun VaultItem.withUrlBeforeAccount(): VaultItem {
    val urlIndex = fields.indexOfFirst { it.type == FieldType.URL }
    if (urlIndex < 0) return this
    val accountIndex = fields.indexOfFirst { field ->
        field.type == FieldType.TEXT || field.type == FieldType.EMAIL ||
            field.label.contains("账号") || field.label.contains("用户名") ||
            field.label.contains("邮箱")
    }
    if (accountIndex < 0 || urlIndex < accountIndex) return this
    val urlField = fields.removeAt(urlIndex)
    fields.add(accountIndex, urlField)
    return this
}

private fun VaultItem.deepCopy(): VaultItem = copy(
    fields = fields.map { it.copy(history = it.history.toMutableList()) }.toMutableList(),
    labelIds = labelIds.toMutableList()
)

