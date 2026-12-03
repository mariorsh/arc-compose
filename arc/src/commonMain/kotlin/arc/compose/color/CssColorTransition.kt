package arc.compose.color

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color

/** CSS transitions blend colours in premultiplied sRGB, not Oklab: a fade between translucent tints never dips darker. */
fun lerpCss(a: Color, b: Color, t: Float): Color {
    val alpha = a.alpha + (b.alpha - a.alpha) * t
    if (alpha <= 0f) return Color.Transparent
    fun ch(x: Float, xa: Float, y: Float, ya: Float) = ((x * xa) + ((y * ya) - (x * xa)) * t) / alpha
    return Color(ch(a.red, a.alpha, b.red, b.alpha).coerceIn(0f, 1f), ch(a.green, a.alpha, b.green, b.alpha).coerceIn(0f, 1f), ch(a.blue, a.alpha, b.blue, b.alpha).coerceIn(0f, 1f), alpha)
}

/** animateColorAsState with CSS's interpolation; a retarget starts from the colour on screen. */
@Composable
fun animateCssColorAsState(target: Color, spec: AnimationSpec<Float>): State<Color> {
    val ends = remember { arrayOf(target, target) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(target) {
        if (ends[1] == target) return@LaunchedEffect
        ends[0] = lerpCss(ends[0], ends[1], progress.value)
        ends[1] = target
        progress.snapTo(0f)
        progress.animateTo(1f, spec)
    }
    return remember { derivedStateOf { lerpCss(ends[0], ends[1], progress.value) } }
}
