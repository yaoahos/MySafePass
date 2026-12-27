# MySafePass

MySafePass 是一个离线优先的密码管理器。当前提供 Android 客户端，使用 Kotlin + Jetpack Compose 实现；共享核心为纯 Kotlin/JVM。数据默认只保存在本机，通过主密码派生密钥后加密存储；需要多设备同步时，可选用任意兼容 WebDAV 的网盘。

- 项目名：`MySafePass`
- 包名：`com.yaoahos.mysafepass`
- 正式版本：`1.0.4`（versionCode 5）
- 最低系统：Android 8.0（API 26）
- 目标系统：Android 15（API 35）
- 正式 APK：`MySafePass-1.0.4-release.apk`
- APK 大小：3,880,666 字节
- SHA-256：`4A6DA719AC9B9A8071F6EEBFF239370F1751A25A2716A0A078B51CF7F9B3D973`
- 发布下载：[Releases](https://github.com/yaoahos/MySafePass/releases)

> 本项目为独立实现，未使用任何第三方应用的源代码；界面与交互仅作设计参考。

---

## 界面预览

| 解锁 | 侧边导航 | 密码库 |
| :---: | :---: | :---: |
| <img src="docs/screenshots/01-unlock.png" width="268" alt="解锁"> | <img src="docs/screenshots/02-drawer.png" width="268" alt="侧边导航"> | <img src="docs/screenshots/03-vault.png" width="268" alt="密码库"> |

| 工具 | 设置 | 安全中心 |
| :---: | :---: | :---: |
| <img src="docs/screenshots/04-tools.png" width="268" alt="工具"> | <img src="docs/screenshots/05-settings.png" width="268" alt="设置"> | <img src="docs/screenshots/06-security.png" width="268" alt="安全中心"> |

---

## 一、软件介绍

MySafePass 面向希望把密码数据掌握在自己手里的用户。它不依赖厂商云，不要求注册账号，也不包含密码填充、共享协作或广告分析。密码库文件在离开设备前已经完成加密，WebDAV 只负责传输密文。

设计目标：

1. **本地优先**：没有网络也能完整使用。
2. **可迁移**：密码库、备份和导出文件可以自由复制。
3. **可审计**：核心加密与同步逻辑位于独立的纯 Kotlin 模块，便于测试和复用。
4. **克制**：不申请无关权限，不接入统计 SDK，不做后台常驻。
5. **跨尺寸可用**：手机、平板和横屏共用一套 Compose UI。

---

## 二、功能一览

**密码库**
- 创建多个密码库，每个使用独立主密码；主密码解锁、指纹解锁、自动锁定。
- 重命名、切换、删除；本地加密备份与恢复。
- 新设备或重装后可从本地文件或 WebDAV 恢复。

**条目**
- 新建、编辑、查看、复制、删除；回收站支持软删除、恢复与永久删除。
- 字段类型：文本、密码、秘密、网址、邮箱、电话、文件（单个 ≤50KB 小文件）、TOTP 动态验证码；支持增删、改名与上下移动。
- 密码独立显示/隐藏，附强度提示；可收藏、打多标签、批量选择。
- 支持自定义图片图标：按 192×192 归一化（4:3 内居中裁切、超出等比留白），编码时 PNG / WebP 择优（图形类 PNG 约 1KB，照片类 WebP 约 15KB），按需解码。

**搜索与排序**
- 常驻搜索框，可搜标题、账号、网址，可选是否搜索密码内容。
- 排序支持标题、最近修改、最近创建，默认按最近修改（修改时间降序）；重复点击同一种排序会反转方向。标题按自然序排列：符号与数字在前，中文按拼音，英文按字母（不分大小写），数字按数值比较（`2` 在 `11` 之前）。

**同步与安全**
- 任意标准 WebDAV 同步，测试连接、拉取云端、保存并同步；删除以墓碑方式同步，避免其他设备把已删条目传回云端。
- 可选自动拉取云端更新（关闭 / 30 秒 / 1 分钟 / 5 分钟），只发 HEAD 判断是否有改动。
- 密码生成器（随机密码与口令短语）、安全检查（强度、重复、长期未修改、HIBP k-匿名泄露查询）。

**导入导出与外观**
- 导入 CSV、JSON 与兼容格式 XML，支持多选；导出 CSV、JSON、XML。
- 预置主题色与自定义颜色；平板/横屏使用限宽内容区和多列网格；可配置是否允许截屏。

---

## 三、技术选型

| 层次 | 选型 | 说明 |
| --- | --- | --- |
| 语言 | Kotlin 2.1.0 | Android 与共享核心均使用 Kotlin |
| UI | Jetpack Compose + Material 3 | 声明式 UI，支持手机/平板 |
| 构建 | Gradle 8.11.1 + AGP 8.7.3 | JDK 17 字节码 |
| 共享核心 | 纯 Kotlin/JVM `:core` | 加密、模型、导入导出、WebDAV、同步 |
| 网络 | Ktor Client 3.0.3 + OkHttp | WebDAV 与 HIBP 请求 |
| 序列化 | kotlinx.serialization 1.7.3 | JSON 密码库与配置 |
| 协程 | kotlinx.coroutines 1.9.0 | IO 与 UI 状态切换 |
| 设置存储 | 自实现 Keystore 加密存储 | 每条配置用 Android Keystore 的 AES-256-GCM 密钥加密后落盘 |
| 生物识别 | AndroidX Biometric 1.1.0 | 指纹解锁，调用系统能力 |
| 图标 | Material Icons Extended | 界面图标 |
| 最低版本 | API 26 | Android 8.0 |
| 目标版本 | API 35 | Android 15 |

核心模块不依赖 Android，只承载与平台无关的加密、模型与同步逻辑，便于单元测试与复用。Android 层负责 Compose UI、文件选择器、生物识别和系统设置跳转。

---

## 四、安全设计

### 1. 密码库加密

- 密码库统一使用 **Argon2id**（64 MiB 内存 / 3 轮 / 并行度 1）派生密钥。内存硬设计让攻击者无法靠 GPU 堆并行度，离线爆破成本显著高于同耗时的 CPU 派生方案。
- 容器当前格式 **v1**：magic `SPV1`、version=1，头部固定 Argon2id 参数，参数与库内容绑定；版本号由头部声明，后续升级按声明值分派。
- 使用 **AES-256-GCM** 加密密码库内容。
- 每次加密生成随机 12 字节 IV，GCM 认证标签 128 位。
- 密码库内容使用数据密钥（DEK）加密，DEK 再由主密码派生的密钥包裹，便于后续更换主密码而无需重加密全部数据。
- 当前 v1 头部 KDF 为 Argon2id，内存 / 轮数 / 并行度必须逐项等于固定值，否则拒绝读取。
- 主密码只允许英文字母、数字和符号，不接受空格、汉字与全角字符；至少 8 位，不接受纯数字、常见弱口令与重复片段；不足 12 位需包含数字、大写字母、小写字母、特殊符号中至少 3 类，12 位以上只需通过弱口令检查。
- 主密码不写入磁盘，也不上传到任何服务器。
- 密码库文件、备份文件在离开设备前均为密文。

### 2. 本地配置

- WebDAV 地址、用户名、密码等敏感配置逐条加密后保存在本地偏好文件中。
- 加密密钥由 Android Keystore 持有（AES-256-GCM，不可导出），应用只拿得到密文。
- 键名不含敏感信息，因此只加密值；换机或清数据导致密钥失效时丢弃旧值重新开始，不会读出错乱内容。
- Keystore 不可用时不会静默改存明文：设置只在内存生效，并拒绝保存主密码、WebDAV 口令等敏感字段。

### 3. 生物识别与自动锁定

- 使用 AndroidX BiometricPrompt 调用系统指纹能力，不接触指纹原始数据。
- 指纹开关的开启和关闭都需要系统生物识别确认。
- **指纹解锁不是界面门禁**：主密码用 Android Keystore 中一把「每次使用都要用户认证」的 AES-256 密钥加密后存储，解密必须通过 BiometricPrompt 的 CryptoObject 授权；没有指纹就无法还原主密码。
- 指纹被重新录入或全部删除时，系统会作废该密钥，应用自动清除失效凭据并要求重新开启。
- 指纹传感器硬件损坏等无法使用的情况出现时，应用自动关闭指纹解锁，不再要求先验证指纹才能关闭。
- 修改主密码后指纹凭据自动失效，需要重新开启（避免旧密码残留在磁盘上）。
- 支持自动锁定；应用退到后台、或停留在前台闲置超过设定时间后回到解锁界面，需重新解锁（主密码或指纹）。手动锁定与超时锁定都停留在应用内的解锁界面，不会把应用退回桌面。
- 两段计时：退到后台记录时刻（`onStop` → `onAppBackgrounded`），前台闲置按最近一次触摸计时（`AppRoot` 上报 `onUserInteraction`，解锁后由 `restartIdleWatch` 每秒检查）。计时一律用 `SystemClock.elapsedRealtime()` 开机时钟，改系统时间或自动对时不会影响判定；设为「从不」时不启动前台计时。
- 锁定会清除内存中的主密码与解密后的数据，但不结束应用进程，也不重建界面。
- 生物识别失败时保留主密码解锁入口。

### 4. 网络与隐私

- 仅在用户主动配置 WebDAV 或启用 HIBP 查询时访问网络。
- 不包含统计、广告、崩溃上报 SDK。
- HIBP 使用 SHA-1 前缀查询，服务端无法从请求中直接得到完整密码。
- 密码库同步传输的是密文文件；WebDAV 服务商只能看到密文和文件大小。
- 明文流量策略集中在 `apps/android/src/main/res/xml/network_security_config.xml`：因为要支持用户自建的 HTTP WebDAV 服务才允许 cleartext，TLS 仍只信任系统 CA。
- WebDAV 的 Basic 认证凭据只在目标主机上附加，服务端发生跨域重定向时不会把密码带给第三方主机。
- 截屏默认禁止（FLAG_SECURE 阻止截屏与最近任务预览），需要时可在设置里手动允许。
- 复制的密码会标记为敏感剪贴板内容，Android 13 及以上不会在剪贴板预览中显示明文；不做后台定时清空（受系统限制不可靠）。
- 安装更新只接受应用自己下载到 `cache/updates/` 的 APK，其他应用无法通过外部 Intent 触发安装。
- 条目删除以墓碑方式同步：本机删除的条目不会被云端旧数据复活，墓碑默认保留 90 天。

### 5. 发布签名

- 正式 APK 使用独立的 release keystore 签名。
- 一旦丢失 release keystore，已安装用户将无法覆盖升级，务必备份到设备之外。

> 安全边界：主密码遗忘后无法恢复；请同时保留加密备份。任何密码管理器都不能防御已 root、被植入木马或被实时录屏的设备。

---

## 五、项目构建

### 1. 环境要求

- JDK 17 或更高。
- Android SDK Platform 35、Build-Tools 35.0.0（仅构建 Android 版需要）。
- Gradle 使用项目自带的 Wrapper（8.11.1），无需单独安装。
- Windows、macOS、Linux 均可构建 Android 版。

### 2. 配置 SDK 路径

在项目根目录创建 `local.properties`：

```properties
sdk.dir=C\:\\path\\to\\Android\\Sdk
```

也可以直接使用 Android Studio 打开项目，由 IDE 生成。

### 3. 调试构建

```bat
gradlew.bat :core:test :apps:android:assembleDebug
```

产物：

```text
apps/android/build/outputs/apk/debug/MySafePass-1.0.4-debug.apk
```

### 4. 正式构建

正式构建需要自己的 release keystore，统一放在项目 `signing/` 目录：

```text
signing/mysafepass-release.keystore
signing/mysafepass-debug.keystore   # 调试包签名，标准 androiddebugkey / 口令 android
signing/keystore.properties
```

`signing/keystore.properties` 示例（`storeFile` 按相对 `signing/` 目录解析，也可写绝对路径）：

```properties
# release（storeFile 相对 signing/ 目录解析，也可写绝对路径）
release.storeFile=mysafepass-release.keystore
release.storePassword=你的_store_password
release.keyAlias=mysafepass
release.keyPassword=你的_key_password

# debug，文件或配置缺失时构建脚本按标准 androiddebugkey 兜底
debug.storeFile=mysafepass-debug.keystore
debug.storePassword=android
debug.keyAlias=androiddebugkey
debug.keyPassword=android
```

两个库都按 `MySafePass-<变体>.keystore` 命名，配置键也统一加变体前缀；`storeFile` 只写文件名，换目录不用改路径。release 四项缺任何一项会直接报错，不会用空口令签名。

生成新的 keystore：

```bat
keytool -genkeypair -v -keystore signing/mysafepass-release.keystore -alias mysafepass -keyalg RSA -keysize 4096 -validity 10000
keytool -genkeypair -v -keystore signing/mysafepass-debug.keystore -storetype PKCS12 ^
  -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 ^
  -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
```

构建：

```bat
gradlew.bat :core:test :apps:android:assembleRelease
```

release 构建已启用代码压缩与资源收缩，并只保留真机 ABI：

- R8 代码压缩与混淆（`isMinifyEnabled = true`）
- 资源收缩（`isShrinkResources = true`），只保留中文与英文两套本地化
- ABI 仅 `arm64-v8a`、`armeabi-v7a`（去掉模拟器专用的 x86 / x86_64）
- 压缩后 APK 体积约 3.9 MB

混淆映射保存在 `apps/android/build/outputs/mapping/release/mapping.txt`，排查线上崩溃时用它将堆栈还原为可读的类名与方法名。debug 构建不做压缩和 ABI 过滤，便于独立调试。

产物（文件名由 Gradle 按 `MySafePass-<版本>-<变体>.apk` 规则生成，无需再改名）：

```text
apps/android/build/outputs/apk/release/MySafePass-1.0.4-release.apk
```

### 5. 校验 APK

```bat
apksigner.bat verify --verbose MySafePass-1.0.4-release.apk
aapt.exe dump badging MySafePass-1.0.4-release.apk
```

当前正式包的校验结果：

- `package: com.yaoahos.mysafepass`
- `versionCode: 5`
- `versionName: 1.0.4`
- `application-label: MySafePass`
- APK Signature Scheme v2：通过
- 权限：`INTERNET`、`USE_BIOMETRIC`、`USE_FINGERPRINT`、`POST_NOTIFICATIONS`、`REQUEST_INSTALL_PACKAGES`、`CAMERA`（仅扫码录入动态验证码时使用，可拒绝并从相册选图）

### 6. 测试

- `:core:test` 覆盖加密、密码库容器、WebDAV 客户端、XML 导入导出、TOTP（RFC 6238 向量）、工具函数等。
- 当前核心测试 98 项全部通过（含加密、容器、同步、XML 导入导出、TOTP RFC 6238 向量、二维码解码与图标归一化），应用层单元测试另行单独跑。

---

## 六、使用说明

**首次启动**：只有在不存在任何密码库时，欢迎页才显示「创建密码库 / 从本地恢复 / 从云端恢复」；已有密码库时只显示解锁入口，避免误操作覆盖现有数据。

**恢复数据**

- 从本地恢复：欢迎页选 `.spv` 导出文件 → 输入该文件主密码 → 可改名 → 进入密码库。
- 从云端恢复：填 WebDAV 地址、用户名、密码、远程目录 → 「读取云端密码库」列出云端已有的库 → 选中一个 → 输入该库的主密码 → 下载并导入本地。失败会保留配置并提示原因。

**日常使用**

- 解锁：主密码，或在设置中开启指纹后按系统提示验证。指纹开关的开启与关闭都会再次验证指纹。
- 条目：点条目进详情，右下角按钮新建或编辑，长按进入多选可批量删除或设置标签，星标即时生效，删除后进回收站。
- 标签：侧边栏 → 标签管理，新建时可设名称、颜色和排序值（排序值越小越靠前），长按可批量删除。
- 搜索：顶部搜索框输入标题、账号或网址；设置中可开启「搜索密码」；搜索框聚焦后侧滑或返回会先清空搜索而不退出页面。
- 主题：工具 → 主题，预置色为圆形色块，也支持输入 `#RRGGBB` 自定义，可切换深色模式。
- 同步：工具 → WebDAV 同步，填写服务器地址、用户名、密码和远程目录后先「测试连接」再「保存并立即同步」；多设备用同一远程目录即可共享同一批密码库文件，每个密码库各自一个文件，由 `MySafePass-index.json` 记录清单。
- 备份：设置 → 本地备份，先选择保存目录（系统文件选择器，可放 SD 卡或网盘同步目录），再创建加密备份或设置自动备份间隔；恢复时需输入该备份的主密码。
- 导入导出：工具 → 导入密码支持多选 CSV、JSON 与 XML；设置 → 数据可导出 CSV、JSON、XML。
- TOTP 认证器：新建/编辑字段时选「动态验证码」类型，字段右侧 ⋮ 菜单里的「扫码录入密钥」可直接对着网站给出的二维码扫，也能从相册选一张二维码截图识别；也可以手动粘贴 `otpauth://` 链接或 Base32 密钥（密钥文件码）。详情页实时显示 6 位动态码与剩余秒数，复制按钮复制的是当前动态码，眼睛按钮可查看密钥原文。

**平板与横屏**：内容区限宽，密码库与工具页使用多列布局，顶栏、抽屉、详情和编辑页保持同一套结构，旋转屏幕后页面状态尽量保留。

---

## 七、项目结构

项目采用"平台应用 + 共享核心"的结构。`core` 是纯 Kotlin/JVM 共享核心，Android 应用层直接复用它的加密、模型、导入导出和 WebDAV 能力，UI 与平台粘合层在 `apps/android` 内实现。

```text
MySafePass/
├── apps/
│   └── android/                Android 应用层（Compose UI、Activity、文件选择器）
│       ├── src/main/kotlin/com/yaoahos/mysafepass/android/
│       │   ├── ui/             页面、组件、主题、导航
│       │   ├── data/           设置、备份、同步调度
│       │   ├── security/       生物识别
│       │   └── MainActivity.kt
│       └── src/main/res/       图标、字符串、主题资源
├── core/                       纯 Kotlin/JVM 共享核心
│   └── src/main/kotlin/com/yaoahos/mysafepass/core/
│       ├── crypto/             AES-GCM、Argon2id、密钥包裹
│       ├── model/              密码库、条目、标签、字段、模板
│       ├── storage/            密码库容器、本地存储
│       ├── io/                 文件读写、导入导出、XML
│       ├── sync/               WebDAV、同步引擎、合并策略
│       ├── json/               序列化配置
│       └── security/           密码强度、生成器、HIBP
├── gradle/                     Gradle Wrapper
├── build.gradle.kts
├── settings.gradle.kts
└── README.md
```

Gradle 模块路径：

- `:core`：共享核心
- `:apps:android`：Android 客户端

包名说明：

- Android `applicationId`：`com.yaoahos.mysafepass`
- Android 命名空间：`com.yaoahos.mysafepass.android`
- 核心库包名：`com.yaoahos.mysafepass.core`

---

## 八、兼容性与限制

- 仅支持 Android 8.0 及以上。
- 仅支持 WebDAV 同步，不接入专有云 API。
- 不包含密码填充/自动填充。
- 不包含共享协作、团队空间。
- 不提供浏览器密码自动填充或系统级凭据注入。
- 不支持条目级附件管理；字段级仅限单个 ≤50KB 小文件，且不支持应用内预览（可导出到本地查看）。
- 主密码遗忘后无法恢复；请务必保留备份。
- XML 导入以标准条目、字段、标签、备注和图标为主；原版附件文件不会导入。
- 云端冲突默认本地优先；如需以云端为准，请使用“拉取云端数据（覆盖本地）”。
- 密码库文件与备份均为加密的 gzip 压缩内容。

---

## 九、开源组件与致谢

本项目使用或依赖以下开源项目，感谢其作者与社区：

- [Kotlin](https://kotlinlang.org/) — Apache-2.0
- [Jetpack Compose](https://developer.android.com/jetpack/compose) — Apache-2.0
- [AndroidX](https://developer.android.com/jetpack/androidx) — Apache-2.0
- [AndroidX CameraX](https://developer.android.com/jetpack/androidx/releases/camera) — Apache-2.0
- [AndroidX Biometric](https://developer.android.com/jetpack/androidx/releases/biometric) — Apache-2.0
- [Ktor](https://ktor.io/) — Apache-2.0
- [OkHttp](https://square.github.io/okhttp/) / [Okio](https://square.github.io/okio/) — Apache-2.0
- [kotlinx.serialization](https://github.com/Kotlin/kotlinx.serialization) — Apache-2.0
- [kotlinx.coroutines](https://github.com/Kotlin/kotlinx.coroutines) — Apache-2.0
- [ZXing](https://github.com/zxing/zxing) — Apache-2.0
- [Bouncy Castle](https://www.bouncycastle.org/) — Bouncy Castle Licence（MIT 风格）
- [Have I Been Pwned](https://haveibeenpwned.com/) — 泄露查询 API

运行时依赖全部为宽松许可证，不包含 GPL / AGPL / LGPL / MPL 组件；JUnit、Hamcrest 仅用于单元测试，不随 APK 分发。完整清单、版本与许可文本见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) 与 `apps/android/src/main/assets/licenses/` 目录。

界面设计参考公开截图，代码、数据结构和实现均为独立完成。

---

## 十、版本记录

**2026/12/27 · 1.0.4**
- 新增：Gitee 更新渠道，不可用时自动回退 GitHub
- 优化：关于页更新区块顺序与文案，简化启动检查及当前版本说明
- 优化：安装包下载校验，补充 Gitee 渠道域名白名单与文件头、体积及签名一致性检查
- 优化：弹窗容器外观与按钮配色，统一底色、描边与圆角
- 优化：设置项按压亮片覆盖整行并与卡片边界对齐
- 优化：「默认展示」改为弹窗选项，单选弹窗点选即生效并以主题色对勾标识
- 优化：条目与标签多选改为右侧方框标记
- 优化：选择型弹窗选项补齐按压亮片与描边
- 修复：长按取消选择型弹窗时误选中选项

**2026/12/24 · 1.0.3**
- 优化：底栏切换转场时长统一为 240ms
- 优化：排序、收藏与行内图标按钮的按压反馈口径统一
- 修复：条目预览页整行按压亮片与卡片边界重叠
- 修复：条目预览页字段文字与按压亮片及行内图标贴合
- 修复：密码强度徽标在深色主题下显示突兀

**2026/12/21 · 1.0.2**
- 优化：全局按压触感反馈统一，去除重叠波纹
- 优化：第三方许可清单支持滑动切换，补充项目自身 MIT 许可说明
- 优化：回收站清空改为图标按钮
- 优化：顶部提示在切换页面时自动关闭
- 变更：移除剪贴板内容自动清除功能
- 变更：禁止截图时最近任务显示空白画面，避免内容泄露
- 修复：返回转场偶发方向错误

**2026/12/02 · 1.0.1**
- 修复：条目详情页操作按钮与字段值对齐，点击不再显示水波纹
- 修复：标题与标签改为自然序，11、12、13 不再排在 2、3 之前，中文按拼音
- 修复：删除历史、字段、备注、附件与标签，以及放弃未保存修改前缺少确认
- 修复：返回与侧栏手势互相抢占，偶需滑动两次，切页时抽屉不再与页面转场叠加
- 优化：标签编辑改为独立页面，补齐顶部标题与返回，删除确认不再退回标签管理
- 修复：检查更新时把安装包下载地址误判为无效，无法直接下载安装包

**2026/11/29 · 1.0.0**
- 加密存储：主密码经 Argon2id（64 MiB / 3 轮 / 并行度 1）派生密钥，库内容先 gzip 压缩再用 AES-256-GCM 加密，完整文件头作为附加认证数据；主密码不离开设备
- 解锁方式：主密码解锁、指纹解锁；指纹凭据保存在 Android Keystore，指纹变更或改主密码后自动失效
- 密码库管理：支持多个密码库，可新建、重命名、切换与删除；库文件与桌面版逐字节兼容，可直接互相打开
- 条目管理：内置登录、银行卡、WiFi、笔记等模板，支持自定义字段与字段类型
- 字段历史：密码与秘密字段保留历史值，可查看、复制或逐条删除
- 整理与检索：标签分类、收藏、回收站、按标题或时间排序、标题与字段搜索
- 云端同步：标准 WebDAV，多端增量合并与冲突提示；云端清单条件写，两个设备同时同步不会互相覆盖
- 云端密码库：列出云端已有密码库，可直接切换或删除；被其它设备删除时提示处理
- 本地备份：加密快照，可自选保存目录，支持自动备份间隔与一键恢复
- 安全中心：弱密码、重复使用、已泄露、长期未更新检测
- 工具与外观：密码生成器、CSV / JSON / XML 导入导出、主题配色、标签 20 色与自定义色值
- 应用更新：内置检查更新、下载与安装
- 界面适配：手机、平板与横屏布局
