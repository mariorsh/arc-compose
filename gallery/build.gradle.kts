import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("multiplatform")
    kotlin("plugin.compose")
    id("org.jetbrains.compose")
}

val hasAndroidSdk = rootProject.extra["hasAndroidSdk"] as Boolean
if (hasAndroidSdk) apply(plugin = "com.android.application")

kotlin {
    jvm("desktop") { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
    if (hasAndroidSdk) androidTarget { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":arc"))
        }
        val desktopMain by getting {
            dependencies { implementation(compose.desktop.currentOs) }
        }
        if (hasAndroidSdk) {
            androidMain.dependencies { implementation("androidx.activity:activity-compose:1.10.1") }
            // Renders the gallery on Android's real graphics stack (hwui/Skia) on the JVM, no emulator needed.
            val androidUnitTest by getting {
                dependencies {
                    implementation("junit:junit:4.13.2")
                    implementation("org.robolectric:robolectric:4.18.1")
                    implementation("androidx.compose.ui:ui-test-junit4:1.9.5")
                }
            }
        }
    }
}

compose.desktop {
    application {
        mainClass = "arc.gallery.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "Arc Gallery"
            packageVersion = "1.0.0"
        }
    }
}

/** Renders the gallery and the animation filmstrips to PNG files, headless, for side-by-side review against the web original. */
tasks.register<JavaExec>("renderShots") {
    group = "verification"
    dependsOn("desktopMainClasses")
    val main = kotlin.jvm("desktop").compilations.getByName("main")
    classpath = files(main.output.allOutputs, main.runtimeDependencyFiles)
    mainClass.set("arc.gallery.RenderShotsKt")
    args(
        layout.buildDirectory.dir("shots").get().asFile.absolutePath,
        rootProject.file("scenes.txt").absolutePath,
        (project.findProperty("only") as String?) ?: ".",
    )
    systemProperty("java.awt.headless", "true")
    systemProperty("skiko.renderApi", "SOFTWARE")
}

if (hasAndroidSdk) {
    // Registers the empty test activity in the debug manifest, so the screenshot test can host compositions.
    dependencies { "debugImplementation"("androidx.compose.ui:ui-test-manifest:1.9.5") }
    extensions.configure<com.android.build.gradle.internal.dsl.BaseAppModuleExtension>("android") {
        namespace = "arc.gallery"
        compileSdk = 35
        defaultConfig {
            applicationId = "arc.gallery"
            minSdk = 26
            targetSdk = 35
            versionCode = 1
            versionName = "1.0"
        }
        compileOptions {
            sourceCompatibility = JavaVersion.VERSION_17
            targetCompatibility = JavaVersion.VERSION_17
        }
        testOptions.unitTests {
            isIncludeAndroidResources = true
            all {
                it.systemProperty("robolectric.graphicsMode", "NATIVE")
                it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                it.systemProperty("arc.shotsDir", layout.buildDirectory.dir("shots-android").get().asFile.absolutePath)
                it.systemProperty("arc.scenes", rootProject.file("scenes.txt").absolutePath)
                it.systemProperty("arc.only", (project.findProperty("only") as String?) ?: ".")
                it.maxHeapSize = "3g"
            }
        }
    }
}
