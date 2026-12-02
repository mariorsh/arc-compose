import java.util.Properties

plugins {
    kotlin("multiplatform") version "2.2.21" apply false
    kotlin("plugin.compose") version "2.2.21" apply false
    id("org.jetbrains.compose") version "1.9.3" apply false
    id("com.android.library") version "8.12.3" apply false
    id("com.android.application") version "8.12.3" apply false
}

/**
 * The Android targets are configured only when an Android SDK is available (local.properties sdk.dir, ANDROID_HOME or
 * ANDROID_SDK_ROOT). Without one the desktop (JVM) and iOS targets still build, so the shared code can be checked anywhere.
 */
val androidSdkDir: String? = run {
    val local = rootDir.resolve("local.properties")
    val fromLocal = if (local.exists()) Properties().apply { local.inputStream().use(::load) }.getProperty("sdk.dir") else null
    listOfNotNull(fromLocal, System.getenv("ANDROID_HOME"), System.getenv("ANDROID_SDK_ROOT"))
        .firstOrNull { File(it, "platforms").isDirectory }
}
extra["hasAndroidSdk"] = androidSdkDir != null
if (androidSdkDir == null) logger.lifecycle("arc-compose: no Android SDK found, Android targets are skipped.")

subprojects {
    tasks.withType<JavaCompile>().configureEach {
        sourceCompatibility = "17"
        targetCompatibility = "17"
    }
}
