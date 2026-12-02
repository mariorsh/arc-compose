package arc.compose.motion

import androidx.compose.runtime.Composable
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled

@Composable
actual fun systemPrefersReducedMotion(): Boolean = UIAccessibilityIsReduceMotionEnabled()
