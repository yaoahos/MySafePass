package com.yaoahos.mysafepass.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yaoahos.mysafepass.android.R
import kotlinx.coroutines.launch

/**
 * 抽屉手势让开的左边缘宽度（dp）：这一条留给系统「边缘返回」。
 *
 * 取 20dp 是有意的——系统手势导航的返回热区就是两侧约 20dp，
 * 让位带与之重合，平时用户在这一条里划本来就是返回，不会觉得白占。
 */
private val DrawerEdgeInset = 20.dp

/**
 * 底栏左右顺序：密码库在左、工具在右，用来决定切换时的滑动方向。
 * 只按固定顺序判定，不看访问历史，来回切不会出现方向反转。
 */
private fun tabIndex(screen: Screen): Int = if (screen == Screen.Tools) 1 else 0

/**
 * 主标签页壳层：顶栏（菜单 / 标题 / 锁定）与底栏固定在壳层里，
 * 切换「密码库 ⇄ 工具」时只有中间内容区做水平位移，
 * 顶栏与底栏本身不参与转场，不会被推着走。
 *
 * 多选模式下由壳层把顶栏/底栏整体替换成 SelectionTopBar / SelectionActionsBar，
 * 多选状态因此上提到壳层持有。
 */
@Composable
fun MainTabShell(
    viewModel: AppViewModel,
    state: AppUiState,
    screenStateHolder: SaveableStateHolder
) {
    // 被下层页面（设置、编辑等）盖住时壳层仍在合成，这里记住最后一个 tab，
    // 返回时内容区无缝回到原标签页。
    var lastTab by remember { mutableStateOf<Screen>(Screen.Vault) }
    val tab: Screen = when (state.screen) {
        Screen.Vault, Screen.Tools -> state.screen
        else -> lastTab
    }
    LaunchedEffect(state.screen) {
        if (state.screen == Screen.Vault || state.screen == Screen.Tools) {
            lastTab = state.screen
        }
    }

    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showBulkLabels by remember { mutableStateOf(false) }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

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
    val selectedItems = itemList.filter { it.id in selectedIds }
    val allSelected = itemList.isNotEmpty() && selectedIds.size == itemList.size
    val commonLabelIds = if (selectedItems.isEmpty()) {
        emptySet()
    } else {
        labels.filter { label -> selectedItems.all { label.id in it.labelIds } }
            .map { it.id }
            .toSet()
    }

    val clearSelection: () -> Unit = {
        selectionMode = false
        selectedIds = emptySet()
    }

    // 多选与抽屉打开时，系统返回只退掉这两者，不离开主页面。
    BackHandler(enabled = selectionMode) { clearSelection() }
    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }

    ModalNavigationDrawer(
        drawerState = drawerState,
        // 抽屉的横向拖动铺满整个内容区，会把左边缘的返回手势一起吃掉：
        // 详情页里从左边划，先被抽屉接走（拉出半截再回弹），第二次划到根节点才返回，
        // 表现就是「侧滑要划两次」。这里只在标签页启用抽屉手势，
        // 覆盖层页面（详情/编辑/设置…）把整块横向手势让给根节点的边缘返回——
        // 两种手势因此各自独占一段区域，不再重叠。
        gesturesEnabled = state.screen == Screen.Vault || state.screen == Screen.Tools,
        // 侧栏项点击一律 snapTo：抽屉瞬间合上，不播滑出动画。
        // 以前用 close()，它的收合动画和覆盖层页面的滑入并行——画面里先看到抽屉
        // 退回、露出首页，再由新页面压上来，两段位移叠在一起，观感像「先关侧栏再进页面」，
        // 又慢又乱。瞬间合上后只剩页面滑入一段动画。
        // 返回键与右上角关闭仍走 close()，那是用户主动收抽屉，需要动画。
        drawerContent = {
            SafeSidebar(
                vaultName = state.activeMeta?.name ?: "我的密码库",
                itemCount = state.activeVault?.activeItems()?.size ?: 0,
                screen = tab,
                favoritesOnly = state.onlyFavorites,
                trashSelected = false,
                onClose = { scope.launch { drawerState.close() } },
                onAllItems = {
                    scope.launch { drawerState.snapTo(DrawerValue.Closed) }
                    viewModel.setOnlyFavorites(false)
                    viewModel.setFilterLabel(null)
                    viewModel.navigate(Screen.Vault)
                },
                onFavorites = {
                    scope.launch { drawerState.snapTo(DrawerValue.Closed) }
                    viewModel.setOnlyFavorites(true)
                    viewModel.setFilterLabel(null)
                    viewModel.navigate(Screen.Vault)
                },
                onTrash = {
                    scope.launch { drawerState.snapTo(DrawerValue.Closed) }
                    viewModel.navigate(Screen.Trash)
                },
                onLabels = {
                    scope.launch { drawerState.snapTo(DrawerValue.Closed) }
                    viewModel.navigate(Screen.LabelManager)
                },
                onSettings = {
                    scope.launch { drawerState.snapTo(DrawerValue.Closed) }
                    viewModel.navigate(Screen.Settings)
                },
                onLock = {
                    scope.launch { drawerState.snapTo(DrawerValue.Closed) }
                    viewModel.lock()
                },
                onAppNameClick = {
                    scope.launch { drawerState.snapTo(DrawerValue.Closed) }
                    viewModel.checkForUpdates()
                }
            )
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // ---- 固定顶栏：切 tab 时只换标题文字，槽位不动 ----
                if (tab == Screen.Vault && selectionMode) {
                    SelectionTopBar(
                        count = selectedIds.size,
                        allSelected = allSelected,
                        onClose = clearSelection,
                        onSelectAll = {
                            selectedIds = if (allSelected) emptySet() else itemList.map { it.id }.toSet()
                        }
                    )
                } else {
                    SafeCompactTopBar(
                        title = if (tab == Screen.Tools) "工具" else stringResource(R.string.app_name),
                        onMenu = { scope.launch { drawerState.open() } },
                        onLock = viewModel::lock
                    )
                }

                // ---- 中间内容区：唯一随 tab 转场的区域 ----
                Box(modifier = Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = tab,
                        transitionSpec = {
                            // 底栏切换与页面转场用同一套水平位移，只是更短（180ms）：
                            // 以前这里是淡入 + 缩放，和进入详情页的横向推入是两种动作，
                            // 同一个应用里出现两套转场语言。
                            tabTransition(toRight = tabIndex(targetState) > tabIndex(initialState))
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            // 平移期间不能让页面画到顶栏 / 底栏外面去。
                            .clipToBounds(),
                        label = "tab-content"
                    ) { target ->
                        screenStateHolder.SaveableStateProvider(target.toString()) {
                            when (target) {
                                Screen.Tools -> ToolsContent(viewModel, state)
                                else -> AppPullToRefreshBox(
                                    isRefreshing = state.pullRefreshing,
                                    onRefresh = viewModel::syncNow
                                ) {
                                    VaultContent(
                                        viewModel = viewModel,
                                        state = state,
                                        selectionMode = selectionMode,
                                        selectedIds = selectedIds,
                                        drawerOpen = drawerState.isOpen,
                                        onToggleSelection = { id ->
                                            selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                                            if (selectedIds.isEmpty()) selectionMode = false
                                        },
                                        onEnterSelection = { id ->
                                            selectionMode = true
                                            selectedIds = setOf(id)
                                        },
                                        onClearSelection = clearSelection
                                    )
                                }
                            }
                        }
                    }
                    if (tab == Screen.Vault && !selectionMode) {
                        FloatingActionButton(
                            onClick = { viewModel.navigate(Screen.EditItem(null)) },
                            containerColor = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                            contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onPrimary,
                            shape = CircleShape,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(16.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Add,
                                contentDescription = "新建条目",
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }

                // ---- 固定底栏：多选时整体替换为批量操作条 ----
                if (tab == Screen.Vault && selectionMode) {
                    SelectionActionsBar(
                        selectedCount = selectedIds.size,
                        onDuplicate = {
                            selectedIds.firstOrNull()?.let(viewModel::duplicateItem)
                            clearSelection()
                        },
                        onLabels = {
                            if (labels.isEmpty()) {
                                viewModel.showMessage("还没有标签，请先在侧边栏的标签管理中新建")
                            } else {
                                showBulkLabels = true
                            }
                        },
                        onDelete = { showDeleteConfirm = true }
                    )
                } else {
                    SafeBottomBar(selected = tab, onNavigate = viewModel::navigate)
                }
            }

            // 左边缘让位带：系统「边缘返回」与抽屉手势都从这一条起手，会互相抢——
            // 想返回，抽屉先跟着拉动一截；想开抽屉，又常被判成返回。
            // 这里放一条透明带把横向拖动吃掉：抽屉只能从这一条之外开始拉，从边缘划就是返回。
            // 代价：这一条里的点击和纵向滚动也到不了下面的列表（Compose 同层兄弟不共享触摸），
            // 20dp 压在卡片左内边距上，正常点按不受影响。
            if (drawerState.isClosed) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight()
                        .width(DrawerEdgeInset)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                var claimed = false
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes
                                        .firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) break
                                    val dx = change.position.x - down.position.x
                                    val dy = change.position.y - down.position.y
                                    // 只认横向：纵向留给列表滚动，点击（没位移）不消费。
                                    if (!claimed && kotlin.math.abs(dx) > viewConfiguration.touchSlop &&
                                        kotlin.math.abs(dx) > kotlin.math.abs(dy)
                                    ) {
                                        claimed = true
                                    }
                                    if (claimed) change.consume()
                                }
                            }
                        }
                )
            }
        }
    }

    if (showDeleteConfirm) {
        ConfirmDialog(
            title = "移入回收站",
            text = "确定删除选中的 ${selectedIds.size} 个条目吗？可以在回收站中恢复。",
            confirmText = "删除",
            destructive = true,
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                showDeleteConfirm = false
                val ids = selectedIds
                clearSelection()
                viewModel.deleteItems(ids)
            }
        )
    }

    if (showBulkLabels) {
        BulkLabelDialog(
            labels = labels,
            selected = commonLabelIds,
            onDismiss = { showBulkLabels = false },
            onConfirm = { ids ->
                showBulkLabels = false
                val itemIds = selectedIds
                clearSelection()
                viewModel.setLabelsForItems(itemIds, ids)
            }
        )
    }
}
