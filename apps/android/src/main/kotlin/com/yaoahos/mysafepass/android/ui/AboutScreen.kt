package com.yaoahos.mysafepass.android.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yaoahos.mysafepass.android.BuildConfig
import com.yaoahos.mysafepass.android.R
import com.yaoahos.mysafepass.android.update.UpdateChannel

/** 项目开源地址：点击"关于"页中间的标题即可跳转。 */
private const val PROJECT_URL = "https://github.com/yaoahos/MySafePass"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(viewModel: AppViewModel, state: AppUiState) {
    val uriHandler = LocalUriHandler.current
    var showLicenses by remember { mutableStateOf(false) }
    var showChannelDialog by remember { mutableStateOf(false) }
    val channel = UpdateChannel.fromKey(state.settings.updateChannel)
    val openRepo: () -> Unit = {
        runCatching { uriHandler.openUri(PROJECT_URL) }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    RipplelessIconButton(onClick = { viewModel.goBack() }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                title = { Text("关于") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberEntryScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.app_logo),
                contentDescription = "MySafePass 开源仓库",
                modifier = Modifier
                    .size(78.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = openRepo)
            )
            Text(
                "MySafePass",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .clickable(onClick = openRepo)
            )
            Text(
                "版本 ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))

            SectionCard(title = "功能范围") {
                Text(
                    "离线优先的 Android 密码管理器：多密码库、自定义字段、上传图标、标签、回收站、" +
                        "密码生成器、强度分析、HIBP 泄露检查、WebDAV 同步、主题换色、系统生物识别。",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "不包含密码填充/自动填充、浏览器扩展填表、共享协作和 Passkey 登录。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SectionCard(title = "技术栈") {
                Text("Kotlin + Jetpack Compose（Android）")
                Text("Kotlin/JVM core 模块：加密、数据库、同步、导入导出")
                Text("Ktor Client + OkHttp（WebDAV 与 HIBP）")
                Text("AES-256-GCM + Argon2id（64 MiB / 3 轮 / 并行度 1）")
                Text(
                    "容器格式 v1，版本与 KDF 由头部声明",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SectionCard(title = "开源协议") {
                Text(
                    "本项目以 MIT 许可证发布，允许自由使用、复制、修改、合并、发布、分发及销售，" +
                        "但须在所有副本或实质性部分中保留版权声明与许可声明。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "软件按「原样」提供，不作任何明示或默示担保。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SectionCard(title = "开源致谢", edgeToEdge = true) {
                Text(
                    "本项目使用 Kotlin、Jetpack Compose、AndroidX、Ktor、OkHttp、ZXing、Bouncy Castle 等开源项目，" +
                        "各自遵循其仓库中的开源许可证。安装包内附组件清单与许可全文，可离线查看。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Spacer(Modifier.height(4.dp))
                // 参考 MyPurePlayer：外部链接列表收拢为单一「查看完整许可」入口，
                // 点开即用安装包内置的许可全文（不必联网）。
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showLicenses = true }
                        .padding(horizontal = 14.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "查看完整许可",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            SectionCard(title = "安全说明") {
                Text(
                    "主密码只在本机用于派生密钥，不会上传。数据库文件在设备上加密后再同步。" +
                        "生物识别通过系统 BiometricPrompt 调起，主密码用 Android Keystore 密钥加密后才会落盘。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SectionCard(title = "更新", edgeToEdge = true) {
                SettingRow(
                    title = "启动时检查更新",
                    subtitle = "每次冷启动自动检查一次",
                    onClick = { viewModel.setCheckUpdatesOnLaunch(!state.settings.checkUpdatesOnLaunch) },
                    trailing = {
                        Switch(
                            checked = state.settings.checkUpdatesOnLaunch,
                            onCheckedChange = { viewModel.setCheckUpdatesOnLaunch(it) }
                        )
                    }
                )
                SettingRow(
                    title = "更新渠道",
                    subtitle = channel.label,
                    onClick = { showChannelDialog = true },
                    trailing = { Icon(Icons.Outlined.ChevronRight, contentDescription = null) }
                )
                SettingRow(
                    title = "检查更新",
                    subtitle = when {
                        state.updateChecking -> "正在检查…"
                        state.updateDownloading -> "正在下载新版本：${state.updateProgress.coerceIn(0, 100)}%"
                        state.updateInfo != null -> "发现新版本 v${state.updateInfo.version}"
                        else -> "当前版本 ${BuildConfig.VERSION_NAME}"
                    },
                    onClick = { viewModel.checkForUpdates() },
                    trailing = {
                        if (state.updateChecking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Outlined.Refresh, contentDescription = null)
                        }
                    }
                )
                SettingRow(
                    title = "更新日志",
                    subtitle = "查看各版本的新增功能与修复",
                    onClick = { viewModel.openChangelog() },
                    trailing = { Icon(Icons.Outlined.History, contentDescription = null) }
                )
            }

            Spacer(Modifier.height(24.dp))
            Text(
                "MySafePass 是独立实现，与任何第三方产品无关联。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    if (showChannelDialog) {
        val current = UpdateChannel.fromKey(state.settings.updateChannel)
        AlertDialog(
            onDismissRequest = { showChannelDialog = false },
            title = { Text("更新渠道") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    UpdateChannel.entries.forEach { option ->
                        val active = option == current
                        SelectionDialogRow(
                            selected = active,
                            onClick = {
                                if (option != current) viewModel.setUpdateChannel(option.key)
                                showChannelDialog = false
                            }
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    option.label,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    when (option) {
                                        UpdateChannel.GITEE -> "国内直连，默认"
                                        UpdateChannel.GITHUB -> "GitHub Releases"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (active) SelectedCheck(size = 18.dp)
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }
    if (showLicenses) {
        LicenseNoticesDialog(onDismiss = { showLicenses = false })
    }
}
