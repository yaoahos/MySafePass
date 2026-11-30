package com.yaoahos.mysafepass.android.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 调试版版本号形如 1.0.0-debug，不能因为后缀被当成比正式版更旧。 */
class GitHubUpdaterTest {

    @Test
    fun `debug 后缀不参与版本号比较`() {
        assertFalse(GitHubUpdater.isNewer("1.0.0", "1.0.0-debug"))
        assertFalse(GitHubUpdater.isNewer("0.9.9", "1.0.0-debug"))
        assertTrue(GitHubUpdater.isNewer("1.0.1", "1.0.0-debug"))
    }
}
