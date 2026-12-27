package com.yaoahos.mysafepass.android.update

/** 一个可用的新版本。 */
data class UpdateInfo(
    val version: String,
    val tag: String,
    val name: String,
    val notes: String,
    val apkUrl: String,
    /** GitHub Release 资产提供的 SHA-256（`sha256:<hex>`），Gitee 接口不提供，下载时按渠道校验。 */
    val apkDigest: String = "",
    val pageUrl: String,
    val size: Long,
    /** 命中的更新渠道。 */
    val channel: UpdateChannel = UpdateChannel.GITHUB
)

/** 一次检查更新的结果与命中渠道。 */
data class CheckedRelease(
    val release: GitHubRelease,
    val channel: UpdateChannel
)

/** 更新日志中的一条发布记录。 */
data class ReleaseNote(
    val version: String,
    val name: String,
    val notes: String,
    val date: String
)
