# MySafePass Android 第三方组件声明

本项目以 MIT 许可证开源（见仓库 `LICENSE`）。第三方组件归各自作者所有，遵循各自许可证。
许可全文与组件清单随安装包分发，可在「关于 → 查看完整许可」离线阅读。

## 直接依赖

组件 — 版本 — 许可证 — 项目地址

1. Kotlin / kotlin-stdlib 2.1.0 — Apache-2.0 — https://kotlinlang.org
2. kotlinx-coroutines 1.9.0 — Apache-2.0 — https://github.com/Kotlin/kotlinx.coroutines
3. kotlinx-serialization-json 1.7.3 — Apache-2.0 — https://github.com/Kotlin/kotlinx.serialization
4. Jetpack Compose 1.7.6（BOM 2024.12.01） — Apache-2.0 — https://developer.android.com/jetpack/compose
5. Compose Material3 1.3.1 — Apache-2.0 — https://developer.android.com/jetpack/compose
6. AndroidX Activity Compose 1.9.3 — Apache-2.0 — https://developer.android.com/jetpack/androidx
7. AndroidX Fragment KTX 1.8.5 — Apache-2.0 — https://developer.android.com/jetpack/androidx
8. AndroidX Core KTX 1.15.0 — Apache-2.0 — https://developer.android.com/jetpack/androidx
9. AndroidX DocumentFile 1.0.1 — Apache-2.0 — https://developer.android.com/jetpack/androidx
10. AndroidX Lifecycle 2.8.7 — Apache-2.0 — https://developer.android.com/jetpack/androidx
11. AndroidX Biometric 1.1.0 — Apache-2.0 — https://developer.android.com/jetpack/androidx
12. AndroidX CameraX 1.4.1 — Apache-2.0 — https://developer.android.com/jetpack/androidx
13. Ktor Client 3.0.3 — Apache-2.0 — https://ktor.io
14. OkHttp 4.12.0 — Apache-2.0 — https://square.github.io/okhttp/
15. Okio 3.9.1 — Apache-2.0 — https://github.com/square/okio
16. ZXing Core 3.5.3 — Apache-2.0 — https://github.com/zxing/zxing
17. Bouncy Castle bcprov-jdk18on 1.85 — Bouncy Castle Licence（MIT 风格） — https://www.bouncycastle.org/
18. SLF4J API 2.0.16 — MIT — https://www.slf4j.org/

## 传递依赖

以下组件随上述主依赖引入，版本以仓库 build.gradle.kts 中的显式声明为准：

- AndroidX（annotation / collection / lifecycle / arch.core / appcompat / customview / drawerlayout / emoji2 / viewpager 等） — Apache-2.0 — https://developer.android.com/jetpack/androidx
- AndroidX Compose（runtime / foundation / ui / animation / material / material-icons） — Apache-2.0 — https://developer.android.com/jetpack/compose
- Ktor 内部模块（http / io / utils / serialization 等） — Apache-2.0 — https://ktor.io
- Kotlin 标准库补充（annotations 等） — Apache-2.0 — https://kotlinlang.org
- Guava ListenableFuture / AutoValue annotations — Apache-2.0 — https://github.com/google/guava

## 合规说明

- 运行时依赖均为 Apache-2.0、MIT 或 Bouncy Castle Licence 等宽松许可，未包含 GPL、AGPL、LGPL、MPL 等 copyleft 组件。
- ZXing、Bouncy Castle 仅通过公开 API 使用，未复制或修改其源码，其许可声明随包附带。
- MIT 许可依赖的版权声明与许可全文归各作者所有，保留在其上游发行物中；本项目未复制其源码，按 MIT 要求保留归属。
- 许可文本：Apache-2.0（Apache-2.0.txt）、Bouncy Castle Licence（BouncyCastle-License.txt）。
