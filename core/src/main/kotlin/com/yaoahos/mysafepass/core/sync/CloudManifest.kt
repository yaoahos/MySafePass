package com.yaoahos.mysafepass.core.sync

import com.yaoahos.mysafepass.core.json.AppJson
import kotlinx.serialization.Serializable

/**
 * 云端密码库清单。
 *
 * 云端文件名必须是纯 ASCII（有些网盘对中文文件名支持很差），所以文件名里不放库名。
 * 清单把「传输用的 key」映射回「人看的名字」，同时带更新时间和大小，供恢复时选择。
 *
 * 删除不做墓碑标记：桌面端（MySafePassDesktop `sp/cloud.rs`）的清单只有 `vaults`，
 * 写回时会把多出来的字段丢掉。判定「云端已删除」统一按
 * 「曾同步过（lastSyncedAt > 0）+ 云端文件确实不存在」来做，两端规则一致才不会互相打架。
 */
@Serializable
data class CloudVaultEntry(
    val key: String,
    var name: String,
    var updatedAt: Long = 0,
    var size: Long = 0
)

@Serializable
data class CloudManifest(
    var vaults: MutableList<CloudVaultEntry> = mutableListOf()
) {
    fun upsert(key: String, name: String, updatedAt: Long, size: Long) {
        val position = vaults.indexOfFirst { it.key == key }
        val entry = CloudVaultEntry(key, name, updatedAt, size)
        if (position >= 0) vaults[position] = entry else vaults.add(entry)
    }

    /** 移除指定条目（云端密码库删除时同步清单）。 */
    fun remove(key: String) {
        vaults.removeAll { it.key == key }
    }

    fun toJson(): String = AppJson.instance.encodeToString(serializer(), this)

    companion object {
        fun parse(text: String?): CloudManifest {
            if (text.isNullOrBlank()) return CloudManifest()
            val parsed = runCatching {
                AppJson.instance.decodeFromString(serializer(), text)
            }.getOrDefault(CloudManifest())
            // 服务端下发的 key 不可信：非法键不能进入列表，否则后续会拿它拼远端路径。
            parsed.vaults.removeAll { !isValidKey(it.key) }
            // 同一个 key 只保留最后一次出现，避免恢复列表出现重复项。
            val seen = HashSet<String>()
            parsed.vaults = parsed.vaults.asReversed().filter { seen.add(it.key) }.asReversed().toMutableList()
            return parsed
        }

        /** 合法云端键：`v`/`k` + 16 位 hex；空键、错前缀、长度不符一律拒绝。 */
        fun isValidKey(key: String): Boolean {
            val prefix = key.firstOrNull() ?: return false
            if (prefix != 'v' && prefix != 'k') return false
            val hex = key.substring(1)
            return hex.length == 16 && hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
        }

        /**
         * 密码库内容密钥 → 云端键。
         *
         * 与桌面端 `key_for_content` 一致：`k` + contentKey 前 8 字节的小写 hex（共 17 字符）。
         * contentKey 是建库时随机生成的 32 字节，改名、改主密码都不会变，
         * 所以它就是这个密码库的身份——键因此唯一且终身不变。
         * 只取前 8 字节是为了文件名短一些（64 位随机，实际不会撞）。
         */
        fun keyForContent(contentKey: String): String? {
            val trimmed = contentKey.trim()
            if (trimmed.isEmpty()) return null
            val bytes = runCatching {
                java.util.Base64.getDecoder().decode(trimmed)
            }.getOrNull() ?: return null
            if (bytes.size != 32) return null
            return "k" + bytes.take(8).joinToString("") { "%02x".format(it) }
        }
    }
}
