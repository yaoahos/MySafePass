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

    /**
     * GitHub 会把 releases/download 的请求 302 到资产域名，
     * 每条重定向都要过白名单；这里钉住实际用到的两个域名，防止哪天换了域名又变成「地址无效」。
     */
    @Test
    fun `GitHub 资产域名在允许列表内`() {
        assertTrue(
            GitHubUpdater.isAllowedDownloadUrl(
                "https://github.com/yaoahos/MySafePass/releases/download/v1.0.1/MySafePass-1.0.1-release.apk"
            )
        )
        assertTrue(
            GitHubUpdater.isAllowedDownloadUrl(
                "https://release-assets.githubusercontent.com/github-production-release-asset/1/x?sp=r"
            )
        )
        assertTrue(
            GitHubUpdater.isAllowedDownloadUrl("https://objects.githubusercontent.com/x")
        )
    }

    @Test
    fun `非 GitHub 域名与明文地址被拒绝`() {
        assertFalse(GitHubUpdater.isAllowedDownloadUrl("https://evil.example.com/x.apk"))
        assertFalse(GitHubUpdater.isAllowedDownloadUrl("http://github.com/x.apk"))
        assertFalse(GitHubUpdater.isAllowedDownloadUrl(""))
        // 形似域名不能混过去
        assertFalse(GitHubUpdater.isAllowedDownloadUrl("https://github.com.evil.example/x.apk"))
    }
}
