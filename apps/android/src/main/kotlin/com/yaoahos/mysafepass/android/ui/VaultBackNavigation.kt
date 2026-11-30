package com.yaoahos.mysafepass.android.ui

/**
 * 密码库标签页上，系统返回键要先退掉的临时视图，按从内到外的顺序排列。
 *
 * 搜索词和筛选状态保存在 ViewModel 中，锁定再解锁会原样恢复；而输入框焦点只是
 * 界面局部状态，锁定切换或点键盘「搜索」都会让它丢失。因此「有没有搜索词」
 * 必须以状态为准，不能只看输入框是否聚焦，否则返回会直接落到底层 Activity
 * 的默认行为，把应用退到桌面。
 */
internal enum class VaultBackStep {
    NONE,
    CLEAR_SEARCH,
    CLEAR_FAVORITES,
    CLEAR_LABEL
}

/**
 * 算出一次返回该退掉哪一层。多选和侧边抽屉由外层处理器负责，这里必须让开；
 * 同一时间只返回一个动作，避免一次返回同时清掉多层状态。
 */
internal fun vaultBackStep(
    search: String,
    searchFocused: Boolean,
    onlyFavorites: Boolean,
    filterLabelId: String?,
    selectionMode: Boolean,
    drawerOpen: Boolean
): VaultBackStep {
    if (selectionMode || drawerOpen) return VaultBackStep.NONE
    return when {
        searchFocused || search.isNotEmpty() -> VaultBackStep.CLEAR_SEARCH
        onlyFavorites -> VaultBackStep.CLEAR_FAVORITES
        filterLabelId != null -> VaultBackStep.CLEAR_LABEL
        else -> VaultBackStep.NONE
    }
}
