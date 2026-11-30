package com.yaoahos.mysafepass.android.data

import android.content.Context
import com.yaoahos.mysafepass.core.storage.VaultStore
import java.io.File

/**
 * 应用级单例依赖。
 *
 * 四个 store 全部懒加载：Application.onCreate 里只 new 一个空壳，不在主线程碰
 * 磁盘与 Keystore；真正构造发生在 ViewModel 的 IO 协程首次访问时。
 * （设置项走 Keystore 加密存储，构造期就要生成/读取密钥，放到主线程会拖慢冷启动首帧。）
 */
class AppContainer(context: Context) {
    private val appContext: Context = context.applicationContext

    val vaultStore: VaultStore by lazy { VaultStore(File(appContext.filesDir, "data").toPath()) }
    val backupStore: BackupStore by lazy { BackupStore(appContext) }
    val settings: SettingsStore by lazy { SettingsStore(appContext) }
    val biometric: BiometricStore by lazy { BiometricStore(appContext) }
}
