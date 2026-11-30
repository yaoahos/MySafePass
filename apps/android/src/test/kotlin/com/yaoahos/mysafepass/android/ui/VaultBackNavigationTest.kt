package com.yaoahos.mysafepass.android.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** 密码库标签页的返回优先级：一次只退一层，且不能因为输入框失焦而漏掉搜索词。 */
class VaultBackNavigationTest {

    @Test
    fun `锁定后搜索词恢复但输入框失焦 返回先清空搜索`() {
        assertEquals(
            VaultBackStep.CLEAR_SEARCH,
            vaultBackStep(
                search = "邮箱",
                searchFocused = false,
                onlyFavorites = false,
                filterLabelId = null,
                selectionMode = false,
                drawerOpen = false
            )
        )
    }

    @Test
    fun `输入框聚焦但搜索词为空 返回先收起键盘`() {
        assertEquals(
            VaultBackStep.CLEAR_SEARCH,
            vaultBackStep(
                search = "",
                searchFocused = true,
                onlyFavorites = false,
                filterLabelId = null,
                selectionMode = false,
                drawerOpen = false
            )
        )
    }

    @Test
    fun `搜索优先于收藏和标签筛选`() {
        assertEquals(
            VaultBackStep.CLEAR_SEARCH,
            vaultBackStep(
                search = "银行",
                searchFocused = false,
                onlyFavorites = true,
                filterLabelId = "label-1",
                selectionMode = false,
                drawerOpen = false
            )
        )
    }

    @Test
    fun `收藏优先于标签筛选`() {
        assertEquals(
            VaultBackStep.CLEAR_FAVORITES,
            vaultBackStep(
                search = "",
                searchFocused = false,
                onlyFavorites = true,
                filterLabelId = "label-1",
                selectionMode = false,
                drawerOpen = false
            )
        )
    }

    @Test
    fun `仅标签筛选时返回退回全部`() {
        assertEquals(
            VaultBackStep.CLEAR_LABEL,
            vaultBackStep(
                search = "",
                searchFocused = false,
                onlyFavorites = false,
                filterLabelId = "label-1",
                selectionMode = false,
                drawerOpen = false
            )
        )
    }

    @Test
    fun `多选或抽屉打开时不抢返回`() {
        assertEquals(
            VaultBackStep.NONE,
            vaultBackStep(
                search = "邮箱",
                searchFocused = false,
                onlyFavorites = true,
                filterLabelId = "label-1",
                selectionMode = true,
                drawerOpen = false
            )
        )
        assertEquals(
            VaultBackStep.NONE,
            vaultBackStep(
                search = "邮箱",
                searchFocused = false,
                onlyFavorites = true,
                filterLabelId = "label-1",
                selectionMode = false,
                drawerOpen = true
            )
        )
    }

    @Test
    fun `没有临时视图时不拦截返回`() {
        assertEquals(
            VaultBackStep.NONE,
            vaultBackStep(
                search = "",
                searchFocused = false,
                onlyFavorites = false,
                filterLabelId = null,
                selectionMode = false,
                drawerOpen = false
            )
        )
    }
}
