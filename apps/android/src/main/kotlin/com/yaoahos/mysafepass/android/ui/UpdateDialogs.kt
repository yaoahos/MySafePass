package com.yaoahos.mysafepass.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yaoahos.mysafepass.android.update.ReleaseNote
import com.yaoahos.mysafepass.android.update.UpdateInfo

/** 发现新版本时的提示对话框。 */
@Composable
fun UpdateAvailableDialog(
    info: UpdateInfo,
    onDismiss: () -> Unit,
    onUpdate: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("发现新版本 v${info.version}") },
        text = {
            FadedScrollColumn(maxHeight = 380.dp) {
                val bullets = conciseNotes(info.notes)
                if (bullets.isEmpty()) {
                    Text("本次更新主要是问题修复与稳定性优化。", style = MaterialTheme.typography.bodySmall)
                } else {
                    bullets.forEach { line ->
                        Text("· $line", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(4.dp))
                    }
                }
                if (info.size > 0) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "安装包大小：${formatBytes(info.size)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            DialogTextButton(text = "立即更新", onClick = onUpdate, recommended = true)
        },
        dismissButton = {
            DialogTextButton(text = "稍后", onClick = onDismiss, neutral = true)
        }
    )
}

/** 更新包下载完成后提示安装。 */
@Composable
fun UpdateReadyDialog(
    version: String,
    onInstall: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (version.isBlank()) "更新已下载" else "v$version 已下载完成") },
        text = { Text("是否立即安装新版本？安装前请允许本应用安装未知来源应用。") },
        confirmButton = {
            DialogTextButton(text = "安装", onClick = onInstall, recommended = true)
        },
        dismissButton = {
            DialogTextButton(text = "稍后", onClick = onDismiss, neutral = true)
        }
    )
}

/** 更新日志对话框，列出最近若干个正式版本；每版内容完整显示。 */
@Composable
fun ChangelogDialog(
    notes: List<ReleaseNote>,
    checking: Boolean,
    onDismiss: () -> Unit,
    onOpenReleases: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("更新日志") },
        text = {
            FadedScrollColumn(maxHeight = 420.dp) {
                if (notes.isEmpty()) {
                    Text(
                        if (checking) "正在获取更新日志…" else "暂无更新日志。",
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    notes.forEachIndexed { index, note ->
                        if (index > 0) {
                            Spacer(Modifier.height(12.dp))
                            HorizontalDivider(Modifier.height(1.dp))
                            Spacer(Modifier.height(12.dp))
                        }
                        // 与 GitHub 发布说明/README 一致的「日期 + 版本号」格式。
                        val heading = listOfNotNull(
                            note.date.takeIf { it.isNotBlank() },
                            note.version.takeIf { it.isNotBlank() }?.let { "v$it" }
                        ).joinToString("    ").ifBlank { "更新" }
                        // 标题加粗、14sp，与 MyFileBox 的更新日志对话框保持一致。
                        Text(
                            heading,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        // 完整显示，不再只截前几条。
                        val bullets = conciseNotes(note.notes, limit = Int.MAX_VALUE)
                        if (bullets.isEmpty()) {
                            Text(
                                "问题修复与稳定性优化。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            bullets.forEach { line ->
                                Text("· $line", style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(3.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    TextButton(onClick = onOpenReleases) { Text("查看更早的版本") }
                }
            }
        },
        confirmButton = {
            DialogTextButton(text = "关闭", onClick = onDismiss, neutral = true)
        }
    )
}

/**
 * 更新弹窗里的长内容滚动区：不显示滚动条，仅在内容超出且尚未滚到底时
 * 于底部叠一层渐隐，提示下方还有内容；滚到底后渐隐自动消失。
 */
@Composable
private fun FadedScrollColumn(
    maxHeight: Dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val scrollState = rememberScrollState()
    Box {
        Column(
            modifier = Modifier
                .heightIn(max = maxHeight)
                .verticalScroll(scrollState),
            content = content
        )
        if (scrollState.maxValue > 0 && scrollState.value < scrollState.maxValue) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(28.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, MaterialTheme.colorScheme.surfaceContainerHigh)
                        )
                    )
            )
        }
    }
}

/**
 * 把 GitHub 发布说明压缩成「功能介绍 + 问题修复」条目：
 * 丢掉标题、日期、图片、表格，以及安装说明、系统要求、校验值等发布信息。
 * 条数和单行长度都不再限制，内容超出时由弹窗的滚动区承载。
 */
internal fun conciseNotes(raw: String, limit: Int = Int.MAX_VALUE): List<String> =
    raw.lineSequence()
        .map { it.trim() }
        .map { line ->
            line.removePrefix("- ")
                .removePrefix("* ")
                .removePrefix("+ ")
                .removePrefix("• ")
                .replace("**", "")
                .replace("`", "")
                .trim()
        }
        .filter { it.isNotEmpty() }
        .filterNot { line -> !isChangeLine(line) && NOISE_PATTERNS.any { pattern -> line.contains(pattern) } }
        .filterNot { line ->
            line.startsWith("#") ||
                line.startsWith(">") ||
                line.startsWith("|") ||
                line.startsWith("![") ||
                line.startsWith("---") ||
                line.startsWith("大小：") ||
                line.startsWith("大小:") ||
                line.startsWith("支持系统") ||
                line.startsWith("certutil")
        }
        // 发布说明body的第一行通常是「日期 · 版本号」标题，和对话框自己的标题重复，直接丢掉。
        .filterNot { DATE_ONLY.matches(it) || HEADING_LINE.matches(it) }
        .take(limit)
        .toList()

/** 发布信息类关键词：这些内容不属于功能介绍或问题修复。 */
private val NOISE_PATTERNS = listOf(
    "versionCode", "versionName", "版本号", "系统要求", "适用系统", "适用版本",
    "安装说明", "安装包", "下载地址", "文件大小", "SHA", "MD5", "签名", "校验值", "更新于"
)

/**
 * 变更条目的行首动词（更新日志约定）。这类行一律保留：
 * 否则「修复：…安装包下载地址无效…」会因为含有「安装包」被当成发布信息丢掉，
 * 应用内的更新日志看起来就像没更新。
 */
private val CHANGE_VERBS = listOf("新增", "优化", "变更", "修复", "改进", "调整")

private fun isChangeLine(line: String): Boolean = CHANGE_VERBS.any { line.startsWith(it) }

private val DATE_ONLY = Regex("""\d{4}[/-]\d{1,2}[/-]\d{1,2}""")
private val HEADING_LINE = Regex("""^\d{4}[/-]\d{1,2}[/-]\d{1,2}\s*[·\-—]?\s*v?\d+(?:\.\d+)*$""")

internal fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "未知"
    val mb = bytes / 1024.0 / 1024.0
    return if (mb >= 1) String.format(java.util.Locale.CHINA, "%.1f MB", mb)
    else String.format(java.util.Locale.CHINA, "%.0f KB", bytes / 1024.0)
}
