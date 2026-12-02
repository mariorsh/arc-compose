rootProject.name = "arc-compose"

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        // Robolectric's native graphics runtime is a 160 MB jar that Maven Central often rate-limits; a copy in
        // ~/.m2 (mvn dependency:get or a manual download) is used first when present.
        mavenLocal { content { includeModule("org.robolectric", "nativeruntime-dist-compat") } }
        google()
        mavenCentral()
    }
}

include(":arc")
include(":gallery")
