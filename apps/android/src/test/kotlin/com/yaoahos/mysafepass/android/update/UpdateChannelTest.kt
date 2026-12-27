package com.yaoahos.mysafepass.android.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateChannelTest {

    @Test
    fun defaultChannelIsGitee() {
        assertEquals(UpdateChannel.GITEE, UpdateChannel.fromKey(null))
        assertEquals(UpdateChannel.GITEE, UpdateChannel.fromKey(""))
        assertEquals(UpdateChannel.GITEE, UpdateChannel.fromKey("unknown"))
        assertEquals(UpdateChannel.GITEE, UpdateChannel.fromKey("GITEE"))
    }

    @Test
    fun fromKeyMatchesCaseInsensitively() {
        assertEquals(UpdateChannel.GITHUB, UpdateChannel.fromKey("GitHub"))
    }

    @Test
    fun orderedFromPutsSelectedFirstAndKeepsAllChannels() {
        for (channel in UpdateChannel.entries) {
            val order = UpdateChannel.orderedFrom(channel)
            assertEquals(2, order.size)
            assertEquals(channel, order.first())
            assertEquals(UpdateChannel.entries.toSet(), order.toSet())
        }
    }

    @Test
    fun allowedUrlsCoverBothChannelsAndRejectSpoofing() {
        assertTrue(GitHubUpdater.isAllowedDownloadUrl("https://api.gitee.com/repos/yaoahos/MySafePass/releases/latest"))
        assertTrue(GitHubUpdater.isAllowedDownloadUrl("https://gitee.com/yaoahos/MySafePass/releases/download/v1.0.3/MySafePass-1.0.3-release.apk"))
        assertTrue(GitHubUpdater.isAllowedDownloadUrl("https://foruda.gitee.com/attach_file/123/mysafepass-1.0.3-release.apk?token=abc"))
        assertTrue(GitHubUpdater.isAllowedDownloadUrl("https://api.github.com/repos/yaoahos/MySafePass/releases/latest"))
        assertTrue(GitHubUpdater.isAllowedDownloadUrl("https://release-assets.githubusercontent.com/foo/x.apk"))

        assertFalse(GitHubUpdater.isAllowedDownloadUrl("http://gitee.com/yaoahos/MySafePass"))
        assertFalse(GitHubUpdater.isAllowedDownloadUrl("https://evil.com/?gitee.com"))
        assertFalse(GitHubUpdater.isAllowedDownloadUrl("https://evilgitee.com/MySafePass-1.0.3-release.apk"))
        assertFalse(GitHubUpdater.isAllowedDownloadUrl("https://gitee.com@evil.com/x.apk"))
        assertFalse(GitHubUpdater.isAllowedDownloadUrl("https://github.com.evil.example/x.apk"))
    }

    @Test
    fun giteeReleaseWithoutHtmlUrlOrDigestIsParsed() {
        val release = GitHubRelease(
            tagName = "v1.0.3",
            name = "1.0.3",
            body = "**2026/12/24 · 1.0.3**\n- 修复：间距问题",
            createdAt = "2026-12-24T20:30:00+08:00",
            assets = listOf(
                GitHubAsset(
                    name = "MySafePass-1.0.3-release.apk",
                    downloadUrl = "https://gitee.com/yaoahos/MySafePass/releases/download/v1.0.3/MySafePass-1.0.3-release.apk"
                )
            )
        )
        val info = GitHubUpdater.toUpdateInfo(release, UpdateChannel.GITEE)
        assertEquals("1.0.3", info.version)
        assertEquals(UpdateChannel.GITEE, info.channel)
        assertEquals(0L, info.size)
        assertEquals("", info.apkDigest)
        assertEquals(
            "https://gitee.com/yaoahos/MySafePass/releases/tag/v1.0.3",
            info.pageUrl
        )
        val notes = GitHubUpdater.releaseNotes(listOf(release))
        assertEquals(1, notes.size)
        assertEquals("2026/12/24", notes.first().date)
    }

    @Test
    fun githubReleaseKeepsDigestAndPageUrl() {
        val release = GitHubRelease(
            tagName = "v1.0.3",
            name = "1.0.3",
            publishedAt = "2026-12-24T12:30:00Z",
            htmlUrl = "https://github.com/yaoahos/MySafePass/releases/tag/v1.0.3",
            assets = listOf(
                GitHubAsset(
                    name = "MySafePass-1.0.3-release.apk",
                    downloadUrl = "https://github.com/yaoahos/MySafePass/releases/download/v1.0.3/MySafePass-1.0.3-release.apk",
                    size = 3880342L,
                    digest = "sha256:9b1385de5c8c8692756923d67ba06eaac8b3183b90f9d88cfbcd3bdaef210b86"
                )
            )
        )
        val info = GitHubUpdater.toUpdateInfo(release, UpdateChannel.GITHUB)
        assertEquals(UpdateChannel.GITHUB, info.channel)
        assertEquals(3880342L, info.size)
        assertEquals(release.digestValue(), info.apkDigest)
        assertEquals("https://github.com/yaoahos/MySafePass/releases/tag/v1.0.3", info.pageUrl)
    }

    private fun GitHubRelease.digestValue(): String = assets.first().digest
}
