package com.yaoahos.mysafepass.android.data

import android.content.Context
import com.yaoahos.mysafepass.core.json.AppJson
import com.yaoahos.mysafepass.core.sync.WebDavConfig
import kotlinx.serialization.Serializable

@Serializable
data class AppSettings(
    val autoLockSeconds: Int = 60,
    val fingerprintEnabled: Boolean = false,
    val screenshotAllowed: Boolean = false,
    /** 自动备份间隔（天）；0 表示关闭，默认关闭，开启时再让用户选择备份目录。 */
    val autoBackupDays: Int = 0,
    /** 用户选定的备份目录（SAF tree uri）；为空表示还没选。 */
    val backupTreeUri: String = "",
    val lastBackupAt: Long = 0,
    val autoSync: Boolean = true,
    val hibpApiKey: String = "",
    val themeColor: Long = 0xFF1677FF,
    /**
     * 动态取色：用系统按桌面壁纸生成的整套配色（Material You），开启时忽略 [themeColor]。
     * 只有 Android 12 及以上才有系统接口，低版本读出 true 也不会生效（主题页会置灰并说明）。
     */
    val dynamicColor: Boolean = false,
    /** 外观模式：SYSTEM 跟随系统 / LIGHT 日间 / DARK 夜间。 */
    val themeMode: String = "SYSTEM",
    /** 主题色亮度 / 饱和度微调开关；关闭时倍率不生效。 */
    val accentAdjustEnabled: Boolean = false,
    /** 主题色饱和度倍率，范围 0.5x ~ 1.5x。 */
    val accentSaturation: Float = 1f,
    /** 主题色亮度倍率，范围 0.5x ~ 1.5x。 */
    val accentBrightness: Float = 1f,
    /** Empty means all entries; otherwise a label id shown by default. */
    val defaultLabelId: String? = null,
    /** Whether the vault search box also matches password field values. */
    val searchPasswords: Boolean = false,
    /** 自动拉取云端更新的间隔（秒，0 = 关闭）。只做 HEAD 比对 Last-Modified，云上没有变化时不会整库下载。 */
    val pullIntervalSeconds: Int = 60,
    /** 每次启动时是否自动检查更新（静默检查，有新版本才提示）。 */
    val checkUpdatesOnLaunch: Boolean = true,
    /** 更新渠道：Gitee 国内直连（默认），GitHub 备用，失败自动回退。 */
    val updateChannel: String = "gitee"
)

class SettingsStore(context: Context) {
    private val prefs: SealedPrefs = SealedPrefs.open(context, "mysafepass_settings")

    /**
     * 加密存储是否真的可用。为 false 时设置只在内存中生效，调用方应拒绝写入主密码、
     * WebDAV 密码等敏感内容，而不是静默降级。
     */
    val encrypted: Boolean
        get() = prefs.encrypted

    var settings: AppSettings
        get() = read(AppSettings.serializer(), KEY_SETTINGS) ?: AppSettings()
        set(value) = write(AppSettings.serializer(), KEY_SETTINGS, value)

    var webDav: WebDavConfig
        get() = read(WebDavConfig.serializer(), KEY_WEBDAV) ?: WebDavConfig()
        set(value) = write(WebDavConfig.serializer(), KEY_WEBDAV, value)

    var lastVaultId: String?
        get() = prefs.getString(KEY_LAST_VAULT)
        set(value) = prefs.putString(KEY_LAST_VAULT, value)

    /** 解锁失败计数与锁定截止时间（单调时钟），持久化后重启 App 也绕不过限速。 */
    var unlockFailedAttempts: Int
        get() = prefs.getInt(KEY_UNLOCK_FAILED, 0)
        set(value) = prefs.putInt(KEY_UNLOCK_FAILED, value)

    var unlockLockedUntil: Long
        get() = prefs.getLong(KEY_UNLOCK_LOCKED_UNTIL, 0L)
        set(value) = prefs.putLong(KEY_UNLOCK_LOCKED_UNTIL, value)

    private fun <T> read(serializer: kotlinx.serialization.KSerializer<T>, key: String): T? {
        val text = prefs.getString(key) ?: return null
        return runCatching { AppJson.instance.decodeFromString(serializer, text) }.getOrNull()
    }

    private fun <T> write(serializer: kotlinx.serialization.KSerializer<T>, key: String, value: T) {
        prefs.putString(key, AppJson.instance.encodeToString(serializer, value))
    }

    private companion object {
        const val KEY_SETTINGS = "settings"
        const val KEY_WEBDAV = "webdav"
        const val KEY_LAST_VAULT = "last_vault"
        const val KEY_UNLOCK_FAILED = "unlock_failed_attempts"
        const val KEY_UNLOCK_LOCKED_UNTIL = "unlock_locked_until"
    }
}
