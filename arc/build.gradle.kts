plugins {
    kotlin("multiplatform")
    kotlin("plugin.compose")
    id("org.jetbrains.compose")
    `maven-publish`
}

group = "io.github.mariorsh"
version = "0.1.0"

val hasAndroidSdk = rootProject.extra["hasAndroidSdk"] as Boolean
if (hasAndroidSdk) apply(plugin = "com.android.library")

kotlin {
    jvm("desktop") { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
    if (hasAndroidSdk) androidTarget {
        compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
        publishLibraryVariants("release")
    }
    iosX64(); iosArm64(); iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            api(compose.runtime)
            api(compose.foundation)
            api(compose.ui)
            implementation(compose.components.resources)
            api("org.jetbrains.kotlinx:kotlinx-datetime:0.6.2")
        }
    }
}

compose.resources {
    publicResClass = false
    packageOfResClass = "arc.compose.resources"
}

if (hasAndroidSdk) {
    extensions.configure<com.android.build.gradle.LibraryExtension>("android") {
        namespace = "arc.compose"
        compileSdk = 35
        defaultConfig { minSdk = 26 }
        compileOptions {
            sourceCompatibility = JavaVersion.VERSION_17
            targetCompatibility = JavaVersion.VERSION_17
        }
    }
}

publishing {
    publications.withType<MavenPublication>().configureEach {
        pom {
            name.set("arc-compose")
            description.set("Arc components for Compose Multiplatform")
            url.set("https://github.com/mariorsh/arc-compose")
            licenses { license { name.set("MIT"); url.set("https://opensource.org/licenses/MIT") } }
        }
    }
}
