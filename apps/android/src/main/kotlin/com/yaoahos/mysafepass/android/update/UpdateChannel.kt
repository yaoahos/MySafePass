package com.yaoahos.mysafepass.android.update

private const val REPO = "yaoahos/MySafePass"

/**
 * 更新渠道；Gitee 为国内默认，GitHub 作为备用与自动回退。
 * 镜像仓库尚未建立 Release 时仍能落到 GitHub。
 */
enum class UpdateChannel(
    val key: String,
    val label: String,
    val api: String,
    val releasesApi: String,
    val pageBase: String,
) {
    GITEE(
        "gitee",
        "Gitee",
        "https://gitee.com/api/v5/repos/$REPO/releases/latest",
        "https://gitee.com/api/v5/repos/$REPO/releases?per_page=50",
        "https://gitee.com/$REPO",
    ),
    GITHUB(
        "github",
        "GitHub",
        "https://api.github.com/repos/$REPO/releases/latest",
        "https://api.github.com/repos/$REPO/releases?per_page=50",
        "https://github.com/$REPO",
    );

    companion object {
        fun fromKey(key: String?): UpdateChannel =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: GITEE

        /** 首选渠道排最前，其余按国内优先顺序兜底。 */
        fun orderedFrom(channel: UpdateChannel): List<UpdateChannel> =
            listOf(channel) + entries.filterNot { it == channel }
    }
}
