import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

val signingDir = rootProject.file("signing")
val keystorePropertiesFile = File(signingDir, "keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

// 签名参数统一从 signing/keystore.properties 读取（该文件含明文口令，不入库）。
// 键名按变体加前缀：release.* 与 debug.*。debug 项缺失时——例如 CI 上没放
// properties、只现场生成调试密钥——按标准 androiddebugkey 兜底；release 项缺失
// 则直接报错，避免用空口令签出一个装不上的包。
fun signingValue(key: String, fallback: String): String =
    keystoreProperties.getProperty(key) ?: fallback

fun signingFile(key: String, fallback: String): File =
    File(signingDir, signingValue(key, fallback))

fun requiredSigningValue(key: String): String =
    keystoreProperties.getProperty(key)
        ?: error("signing/keystore.properties 缺少 $key，无法签名正式包")

// 版本号只在这里写一次，defaultConfig 与产物文件名共用。
val appVersion = "1.0.0"

// 默认产物名取模块目录名（会得到 android-release.apk），改成与发布页一致的
// MySafePass-<版本>-<变体>.apk。
base {
    archivesName.set("MySafePass-$appVersion")
}

android {
    namespace = "com.yaoahos.mysafepass.android"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.yaoahos.mysafepass"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = appVersion
        // 依赖库自带上百种语言的翻译，本应用只有中文与英文两套，其余语言在打包时剔除。
        resourceConfigurations += listOf("en", "zh")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/AL2.0",
                "META-INF/LGPL2.1",
                "META-INF/DEPENDENCIES",
                "META-INF/INDEX.LIST",
                // bcprov 与 jspecify 都是 multi-release jar，会各带一份 OSGI 清单；
                // Android 不需要 OSGI / module-info，直接排除，否则 mergeReleaseJavaResource 冲突。
                "META-INF/versions/9/OSGI-INF/MANIFEST.MF",
                "META-INF/versions/**/module-info.class",
                "META-INF/{AL2.0,LGPL2.1}"
            )
        }
    }

    signingConfigs {
        // 调试包统一用 signing/mysafepass-debug.keystore（标准 androiddebugkey / 口令 android），
        // 不用 ~/.android/debug.keystore，换机器打出来的调试包签名也一致。
        getByName("debug") {
            storeFile = signingFile("debug.storeFile", "mysafepass-debug.keystore")
            storePassword = signingValue("debug.storePassword", "android")
            keyAlias = signingValue("debug.keyAlias", "androiddebugkey")
            keyPassword = signingValue("debug.keyPassword", "android")
        }
        create("release") {
            // CI 不提供 properties（signing/ 不入库），此处留空，release 构建不在 CI 跑。
            if (keystorePropertiesFile.exists()) {
                // storeFile 按相对 signing 目录解析。
                storeFile = File(signingDir, requiredSigningValue("release.storeFile"))
                storePassword = requiredSigningValue("release.storePassword")
                keyAlias = requiredSigningValue("release.keyAlias")
                keyPassword = requiredSigningValue("release.keyPassword")
            }
        }
    }

    buildTypes {
        // 调试版用独立包名，和正式版同机共存；显示名由 src/debug/res/values/strings.xml 覆盖。
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            ndk {
                // 发布包只保留真机 ABI，去掉模拟器专用的 x86 / x86_64
                abiFilters += listOf("arm64-v8a", "armeabi-v7a")
            }
        }
    }

    lint {
        abortOnError = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core"))

    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    // 不再依赖 appcompat：Activity 基类用 FragmentActivity，主题用平台 Material，
    // 避免 AppCompatDelegate.applyDayNight() 在冷启动时触发 recreate()。
    // fragment 必须显式给 ≥1.3.0：registerForActivityResult 依赖它的 onRequestPermissionsResult
    // 转发（以前由 appcompat 传递依赖兜着，移除后会解析到旧版本并触发 lintVital 报错）。
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("io.ktor:ktor-client-okhttp:3.0.3")
    // 扫码录入动态验证码密钥：CameraX 取景 + ZXing 纯 Java 解码（体积小、无需反射规则）。
    // ZXing 依赖由 :core 以 api 方式导出（解码逻辑和单测都在 core 里）。
    implementation("androidx.camera:camera-core:1.4.1")
    implementation("androidx.camera:camera-camera2:1.4.1")
    implementation("androidx.camera:camera-lifecycle:1.4.1")
    implementation("androidx.camera:camera-view:1.4.1")

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
}
