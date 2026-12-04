package arc.compose.components

/** True on macOS and iOS, where `mod` is ⌘; elsewhere it is Ctrl. */
internal expect fun isApplePlatform(): Boolean
