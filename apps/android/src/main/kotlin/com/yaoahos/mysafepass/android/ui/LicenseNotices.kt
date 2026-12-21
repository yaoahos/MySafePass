package com.yaoahos.mysafepass.android.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 离线开源许可查看器：从 APK 内置的 `assets/licenses/` 读取许可全文，
 * 不需要联网即可查看。安装包含许可证副本，满足 Apache-2.0 / MPL-2.0
 * 随分发附带许可文本的要求。
 *
 * 交互参照 MyPurePlayer 的「查看完整许可」：
 *  - 标签小号（labelSmall + 圆角），点标签无位移跳页 + 正文淡入；
 *  - 正文左右滑动跟手翻页，不再只靠点击 chip 切换。
 */
private data class LicenseDoc(val label: String, val asset: String)

private val LICENSE_DOCS = listOf(
    // 读纯文本版：md 原文的 #/|/** 等符号在等宽文本里会原样外露。
    LicenseDoc("本项目许可", "licenses/MIT-License.txt"),
    LicenseDoc("组件清单", "licenses/THIRD_PARTY_NOTICES.txt"),
    LicenseDoc("Apache-2.0", "licenses/Apache-2.0.txt"),
    LicenseDoc("Bouncy Castle Licence（MIT 风格）", "licenses/BouncyCastle-License.txt")
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LicenseNoticesDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // 一次读完并缓存：左右拖动翻页时不再重读文件，切换只是一次页面动画。
    val texts by produceState(initialValue = emptyList<String>(), context) {
        value = withContext(Dispatchers.IO) {
            LICENSE_DOCS.map { doc ->
                runCatching {
                    context.assets.open(doc.asset).bufferedReader().use { it.readText() }
                }.getOrElse { "无法读取内置许可文本：${it.message}" }
            }
        }
    }
    val pagerState = rememberPagerState(pageCount = { LICENSE_DOCS.size })
    // 点标签自增，驱动整个 pager 淡入一次；拖拽翻页不走这里，仍跟手横移。
    var fadeTick by remember { mutableIntStateOf(0) }
    // 淡入作用于整个 pager（而非每个 page）：此前把 Animatable 放在 page 内部并依赖
    // fadeTick，点过标签后 fadeTick>0，之后拖到的新页面首次组合时 alpha 从 0 起淡入，
    // 快速滑动就会反复出现空白。现在只保留一个作用于 pager 的淡入，拖拽不改 fadeTick，
    // 正文始终 alpha=1，不再有空白。
    val fade = remember { Animatable(1f) }
    LaunchedEffect(fadeTick) {
        if (fadeTick > 0) {
            fade.snapTo(0f)
            fade.animateTo(1f, tween(durationMillis = 160))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("开源许可") },
        text = {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LICENSE_DOCS.forEachIndexed { i, doc ->
                        val on = i == pagerState.currentPage
                        Text(
                            doc.label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            color = if (on) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .background(
                                    if (on) MaterialTheme.colorScheme.primaryContainer
                                    else Color.Transparent,
                                    RoundedCornerShape(9.dp)
                                )
                                .clickable {
                                    // 无位移跳页，避免整屏正文横着「溜过去」。
                                    scope.launch { pagerState.scrollToPage(i) }
                                    fadeTick++
                                }
                                .padding(horizontal = 9.dp, vertical = 6.dp)
                        )
                    }
                }
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 420.dp)
                        .alpha(fade.value)
                ) { page ->
                    Text(
                        texts.getOrElse(page) { "正在读取…" },
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        confirmButton = {
            DialogTextButton(text = "关闭", onClick = onDismiss, neutral = true)
        }
    )
}
