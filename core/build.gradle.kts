plugins {
    kotlin("jvm")
    kotlin("plugin.serialization")
}

group = "com.yaoahos.mysafepass"
version = "1.0.0"

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    api("io.ktor:ktor-client-core:3.0.3")
    api("io.ktor:ktor-client-auth:3.0.3")
    // 扫码解动态验证码密钥：zxing 是纯 Java，放在 core 里就能用真实合成帧做单测。
    api("com.google.zxing:core:3.5.3")
    // Argon2id（容器 v1 的主密码 KDF）：Android 平台没有系统 API，用 BouncyCastle 纯 Java 实现。
    // 只用到 Argon2BytesGenerator 一条路径，R8 会把其余 Provider/算法裁掉。
    implementation("org.bouncycastle:bcprov-jdk18on:1.85")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    testImplementation("io.ktor:ktor-client-mock:3.0.3")
}

tasks.test {
    testLogging {
        events("passed", "skipped", "failed")
    }
}
