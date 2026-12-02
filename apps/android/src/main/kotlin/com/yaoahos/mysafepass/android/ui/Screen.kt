package com.yaoahos.mysafepass.android.ui

sealed interface Screen {
    data object Unlock : Screen
    data object Vault : Screen
    data object Tools : Screen
    data object Security : Screen
    data object Settings : Screen
    data class ViewItem(val itemId: String) : Screen
    data class EditItem(val itemId: String?, val fromView: Boolean = false) : Screen
    data class WebDav(val restore: Boolean = false) : Screen
    data object Backups : Screen
    data object VaultManager : Screen
    data object LabelManager : Screen
    /** 标签编辑：labelId 为 null 表示新建。 */
    data class LabelEdit(val labelId: String? = null) : Screen
    data object Trash : Screen
    data object Theme : Screen
    data object About : Screen
}

enum class SortMode {
    TITLE,
    UPDATED,
    CREATED
}
