package arc.compose.components

internal actual fun isApplePlatform(): Boolean = System.getProperty("os.name").orEmpty().contains("mac", ignoreCase = true)
