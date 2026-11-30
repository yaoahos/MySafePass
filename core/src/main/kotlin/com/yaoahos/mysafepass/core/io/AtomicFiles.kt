package com.yaoahos.mysafepass.core.io

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption

/**
 * 稳健的原子写工具：先写临时文件再替换目标文件。
 *
 * 相比裸写，这里对常见的瞬时失败做了兜底：
 * - 系统服务（杀软 / 索引程序）可能短暂占用刚写好的 .tmp，导致基于 rename 的 [Files.move] 失败；
 *   此处对 move 做多次退避重试。
 * - ATOMIC_MOVE 不被支持或仍失败时，回退到普通 move。
 * - 全部失败时明确抛错并保留 tmp 文件，绝不用 copy 兜底：copy 中途崩溃会留下半截库文件。
 *
 * 注意：调用方应保证目标父目录可写。
 */
object AtomicFiles {
    fun writeAtomic(path: Path, bytes: ByteArray) {
        val parent = path.parent
        if (parent != null) Files.createDirectories(parent)
        // 随机后缀：并发写同一库时不会互相覆盖。
        val tmp = path.resolveSibling("${path.fileName}.${java.util.UUID.randomUUID()}.tmp")
        Files.write(tmp, bytes, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)

        var last: Exception? = null
        for (attempt in 0 until 5) {
            try {
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
                return
            } catch (e: Exception) {
                last = e
                try {
                    Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING)
                    return
                } catch (e2: Exception) {
                    last = e2
                }
            }
            if (attempt < 4) {
                try {
                    Thread.sleep(30L * (attempt + 1))
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
        }

        // 绝不 copy 兜底：中途被杀会把正式库截断。保留 tmp，明确报错让调用方重试。
        throw last ?: IllegalStateException("写入临时文件后无法替换目标文件：$tmp")
    }
}
