package com.yaoahos.mysafepass.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yaoahos.mysafepass.core.model.Label
import com.yaoahos.mysafepass.core.model.VaultItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 密码库标签页的内容区。顶栏/底栏/侧边栏由 [MainTabShell] 持有，这里只管列表本身。 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun VaultContent(
    viewModel: AppViewModel,
    state: AppUiState,
    selectionMode: Boolean,
    selectedIds: Set<String>,
    drawerOpen: Boolean,
    onToggleSelection: (String) -> Unit,
    onEnterSelection: (String) -> Unit,
    onClearSelection: () -> Unit
) {
    var sortMenu by remember { mutableStateOf(false) }
    var visibleSyncStatus by remember { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(state.syncStatus, state.syncStatusAt, state.syncStatusInWebDav) {
        val elapsed = System.currentTimeMillis() - state.syncStatusAt
        // 只显示「首页发起」的同步状态；WebDAV 页发起的那条留在那一页。
        if (state.syncStatusInWebDav || state.syncStatus.isBlank() || elapsed >= 3000L) {
            visibleSyncStatus = ""
        } else {
            visibleSyncStatus = state.syncStatus
            delay(3000L - elapsed)
            visibleSyncStatus = ""
        }
    }
    val itemList = remember(
        state.activeVault,
        state.search,
        state.sortMode,
        state.sortAscending,
        state.filterLabelId,
        state.onlyFavorites,
        state.settings.searchPasswords,
        state.dataVersion
    ) { visibleItems(state) }
    val labels = state.activeVault?.labels.orEmpty()
        .sortedWith(TitleOrder.labelComparator())
    val listState = rememberLazyListState()
    val loadIcons = true
    val activeLabelName = labels.firstOrNull { it.id == state.filterLabelId }?.name
    val collectionTitle = when {
        state.onlyFavorites -> "收藏"
        // 只有「当前库里真的存在这个标签」才把标题换成标签名；拿到脏 id
        // （换库残留、标签被删）时退回「全部」，不再显示硬编码的「标签」。
        activeLabelName != null -> activeLabelName
        else -> "全部"
    }
    val vaultName = state.activeMeta?.name ?: "我的密码库"
    // 标题保持分类名不变，条目数与排序方式统一放在副标题里。
    val collectionSubtitle = "$vaultName · ${itemList.size} 个条目"
    // 一次返回只退一层：搜索词 → 收藏 → 标签筛选，之后才交给外层（多选/抽屉）或退出应用。
    // 搜索以 state.search 为准，不能只看 searchFocused：锁定解锁、键盘「搜索」提交
    // 都会让输入框失焦，但搜索词还在，此时返回必须先清空搜索而不是退到桌面。
    // 多选和抽屉由 MainTabShell 的 handler 处理，这里必须让开，避免一次返回误退两件事。
    val backStep = vaultBackStep(
        search = state.search,
        searchFocused = searchFocused,
        onlyFavorites = state.onlyFavorites,
        filterLabelId = state.filterLabelId,
        selectionMode = selectionMode,
        drawerOpen = drawerOpen
    )
    BackHandler(enabled = backStep != VaultBackStep.NONE) {
        when (backStep) {
            VaultBackStep.CLEAR_SEARCH -> {
                viewModel.setSearch("")
                searchFocused = false
                focusManager.clearFocus()
                keyboard?.hide()
            }
            VaultBackStep.CLEAR_FAVORITES -> {
                viewModel.setOnlyFavorites(false)
                viewModel.setFilterLabel(null)
            }
            VaultBackStep.CLEAR_LABEL -> viewModel.setFilterLabel(null)
            VaultBackStep.NONE -> Unit
        }
    }

    LaunchedEffect(state.search, state.filterLabelId, state.onlyFavorites, state.sortMode, state.sortAscending) {
        onClearSelection()
        // 换了筛选条件就是另一批条目了，列表要回到顶部，
        // 否则会停在上一次滚动的位置，看起来像「顶部条目不见了」。
        listState.scrollToItem(0)
    }

    // 收藏、移入回收站、恢复、彻底删除、改名等操作同样会改变条目顺序：
    // 收藏的条目会因为「收藏置顶」跳到第一条，若还停在原来的滚动位置，
    // 就会看到一条刚被收藏的条目凭空消失。凡是密码库内容变了就回到顶部。
    LaunchedEffect(state.dataVersion) {
        if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
            listState.scrollToItem(0)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            // 整块区域都能下拉刷新：收藏页条目少/为空时下半屏不再是无反应的死区。
            .pullRefreshArea()
    ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Spacer(Modifier.height(4.dp))
                    VaultSearchField(
                        value = state.search,
                        onValueChange = viewModel::setSearch,
                        searchPasswords = state.settings.searchPasswords,
                        onSearch = { },
                        onFocusChanged = { searchFocused = it }
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                collectionTitle,
                                fontSize = 23.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.6).sp
                            )
                            Text(
                                collectionSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box {
                            RipplelessIconButton(
                                onClick = { sortMenu = true },
                                modifier = Modifier.size(32.dp),
                                radius = 16.dp
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.Sort,
                                    contentDescription = "排序",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                                SortMode.entries.forEach { mode ->
                                    val active = mode == state.sortMode
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                buildString {
                                                    append(
                                                        when (mode) {
                                                            SortMode.TITLE -> "按标题"
                                                            SortMode.UPDATED -> "按最近更新"
                                                            SortMode.CREATED -> "按最近创建"
                                                        }
                                                    )
                                                    if (active) {
                                                        append(if (state.sortAscending) "  ↑" else "  ↓")
                                                    }
                                                },
                                                color = if (active) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            viewModel.setSortMode(mode)
                                            sortMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                if (labels.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        item {
                            SafeChip(
                                text = "全部",
                                selected = state.filterLabelId == null,
                                onClick = { viewModel.setFilterLabel(null) }
                            )
                        }
                        items(labels, key = { it.id }) { label ->
                            SafeChip(
                                text = label.name,
                                selected = state.filterLabelId == label.id,
                                onClick = {
                                    viewModel.setFilterLabel(
                                        if (state.filterLabelId == label.id) null else label.id
                                    )
                                }
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.height(4.dp))
                }

                if (visibleSyncStatus.isNotBlank()) {
                    Text(
                        visibleSyncStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                    )
                }

                val wide = LocalWideLayout.current
                if (itemList.isEmpty()) {
                    val hasFilter = state.search.isNotBlank() ||
                        state.filterLabelId != null || state.onlyFavorites
                    EmptyState(
                        icon = if (state.onlyFavorites) Icons.Outlined.Star else Icons.Outlined.Lock,
                        title = when {
                            state.onlyFavorites -> "没有收藏条目"
                            hasFilter -> "没有匹配的条目"
                            else -> "还没有条目"
                        },
                        subtitle = when {
                            hasFilter -> "换个关键词，或清除筛选后再试试"
                            else -> "点击右下角 + 添加第一个账号"
                        },
                        actionText = if (hasFilter) "清除筛选" else null,
                        onAction = if (hasFilter) {
                            {
                                viewModel.setSearch("")
                                viewModel.setFilterLabel(null)
                                viewModel.setOnlyFavorites(false)
                            }
                        } else null
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 2.dp,
                            bottom = 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (wide) {
                            items(
                                itemList.chunked(2),
                                key = { chunk -> chunk.first().id },
                                contentType = { "vault-row-2" }
                            ) { chunk ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    chunk.forEach { item ->
                                        ItemCard(
                                            modifier = Modifier.weight(1f),
                                            item = item,
                                            vault = state.activeVault,
                                            selected = item.id in selectedIds,
                                            selectionMode = selectionMode,
                                            loadIcon = loadIcons,
                                            onClick = {
                                                if (selectionMode) {
                                                    onToggleSelection(item.id)
                                                } else {
                                                    viewModel.navigate(Screen.ViewItem(item.id))
                                                }
                                            },
                                            onLongClick = { onEnterSelection(item.id) },
                                            onToggleSelection = { onToggleSelection(item.id) },
                                            onFavorite = { viewModel.toggleFavorite(item.id) }
                                        )
                                    }
                                    repeat(2 - chunk.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        } else {
                            items(
                                itemList,
                                key = { it.id },
                                contentType = { "vault-item" }
                            ) { item ->
                                ItemCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    item = item,
                                    vault = state.activeVault,
                                    selected = item.id in selectedIds,
                                    selectionMode = selectionMode,
                                    loadIcon = loadIcons,
                                    onClick = {
                                        if (selectionMode) {
                                            onToggleSelection(item.id)
                                        } else {
                                            viewModel.navigate(Screen.ViewItem(item.id))
                                        }
                                    },
                                    onLongClick = { onEnterSelection(item.id) },
                                    onToggleSelection = { onToggleSelection(item.id) },
                                    onFavorite = { viewModel.toggleFavorite(item.id) }
                                )
                            }
                        }
                    }
                }
            }
        }

@Composable
internal fun SelectionTopBar(
    count: Int,
    allSelected: Boolean,
    onClose: () -> Unit,
    onSelectAll: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RipplelessIconButton(onClick = onClose, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = "退出选择")
            }
            Text(
                "$count 已选择",
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 4.dp)
            )
            Spacer(Modifier.weight(1f))
            // 全应用统一的一层圆角淡片反馈，不再画系统矩形波纹。
            RipplelessIconButton(onClick = onSelectAll, modifier = Modifier.size(40.dp)) {
                Icon(
                    if (allSelected) Icons.Filled.CheckBox else Icons.Outlined.SelectAll,
                    contentDescription = if (allSelected) "取消全选" else "全选",
                    tint = if (allSelected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
internal fun SelectionActionsBar(
    selectedCount: Int,
    onDuplicate: () -> Unit,
    onLabels: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 10.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(52.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            SelectionAction(
                icon = Icons.Outlined.ContentCopy,
                label = "制作副本",
                enabled = selectedCount == 1,
                onClick = onDuplicate
            )
            SelectionAction(
                icon = Icons.AutoMirrored.Outlined.Label,
                label = "设置标签",
                enabled = selectedCount > 0,
                onClick = onLabels
            )
            SelectionAction(
                icon = Icons.Outlined.DeleteOutline,
                label = "删除",
                enabled = selectedCount > 0,
                color = MaterialTheme.colorScheme.error,
                onClick = onDelete
            )
        }
    }
}

@Composable
private fun SelectionAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    color: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    // 不可用的动作（例如多选时的「制作副本」）整块置灰：图标与文字都按
    // disabled alpha 统一，不能再只靠 TextButton 的默认状态而让 tint 保持原色。
    val shown = if (enabled) color else color.copy(alpha = 0.38f)
    TextButton(onClick = onClick, enabled = enabled) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp), tint = shown)
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 12.sp, color = shown)
    }
}

@Composable
private fun SafeChip(text: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
        shape = RoundedCornerShape(50),
        modifier = Modifier.height(30.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
        ),
        border = null
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ItemCard(
    modifier: Modifier = Modifier,
    item: VaultItem,
    vault: com.yaoahos.mysafepass.core.model.Vault?,
    selected: Boolean,
    selectionMode: Boolean,
    loadIcon: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleSelection: () -> Unit,
    onFavorite: () -> Unit
) {
    // 用主题替换后的 LocalIndication 画圆角按压淡片；卡片自身有底色，
    // 不能把淡片放在 onDrawBehind（会被 Card 底色盖住）。
    Card(
        modifier = modifier
            .fillMaxWidth()
            .height(72.dp)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(15.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                selectedRowBackground()
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectionMode) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clickable(onClick = onToggleSelection),
                    contentAlignment = Alignment.Center
                ) {
                    SelectionMark(selected = selected, size = 20.dp)
                }
            }
            ItemIcon(item = item, size = 36.dp, corner = 10.dp, load = loadIcon)
            Spacer(Modifier.width(10.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(58.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        item.title.ifBlank { "未命名" },
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (item.favorite) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Outlined.Star,
                            contentDescription = if (item.favorite) "取消收藏" else "收藏",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
                val subtitle = item.subtitle
                Text(
                    subtitle.ifBlank { " " },
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.labelIds.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.height(13.dp)
                    ) {
                        item.labelIds.take(2).forEach { id ->
                            val label = vault?.label(id) ?: return@forEach
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ColorDot(labelColor(label.color), 5)
                                Spacer(Modifier.width(2.dp))
                                Text(
                                    label.name,
                                    fontSize = 10.sp,
                                    lineHeight = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                } else {
                    Spacer(Modifier.height(13.dp))
                }
            }
            if (!selectionMode) {
                RipplelessIconButton(
                    onClick = onFavorite,
                    modifier = Modifier.size(32.dp),
                    radius = 16.dp
                ) {
                    Icon(
                        if (item.favorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                        contentDescription = if (item.favorite) "取消收藏" else "收藏",
                        tint = if (item.favorite) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun BulkLabelDialog(
    labels: List<Label>,
    selected: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit
) {
    var checked by remember(selected) { mutableStateOf(selected) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("设置标签") },
        text = {
            if (labels.isEmpty()) {
                Text("还没有标签，请先在标签管理中新建。")
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(labels, key = { it.id }) { label ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    checked = if (label.id in checked) {
                                        checked - label.id
                                    } else {
                                        checked + label.id
                                    }
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SelectionMark(selected = label.id in checked)
                            Spacer(Modifier.width(8.dp))
                            ColorDot(labelColor(label.color), 9)
                            Spacer(Modifier.width(8.dp))
                            Text(label.name)
                        }
                    }
                }
            }
        },
        confirmButton = {
            DialogTextButton(text = "应用", onClick = { onConfirm(checked) }, recommended = true)
        },
        dismissButton = {
            DialogTextButton(text = "取消", onClick = onDismiss, neutral = true)
        }
    )
}
