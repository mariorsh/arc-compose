package arc.compose.motion

import androidx.compose.runtime.withFrameMillis

/**
 * A delay measured on the frame clock, like the browser's timers relative to animation frames. Unlike coroutine delay it
 * follows a controlled clock (tests, screenshot rendering) and pauses with the composition.
 */
suspend fun frameDelay(millis: Long) {
    if (millis <= 0) return
    val start = withFrameMillis { it }
    while (withFrameMillis { it } - start < millis) { /* next frame */ }
}
