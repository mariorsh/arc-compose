package arc.compose.motion

import androidx.compose.runtime.Composable

/** Desktop JVM exposes no system setting; set [LocalArcReducedMotion] yourself if the app offers one. */
@Composable
actual fun systemPrefersReducedMotion(): Boolean = false
