package arc.compose.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import kotlinx.coroutines.launch

/** How a press answers: dip to [scale] on [press], come back on [release]. */
class PressSpec(val scale: Float, val press: AnimationSpec<Float>, val release: AnimationSpec<Float>) {
    companion object {
        /** CSS `:active { transform: scale(s); transition: transform <ms> ease-standard }`, released on `--ease-spring` over 580ms. */
        fun css(scale: Float, pressMs: Int = 100) = PressSpec(scale, ArcMotion.tween(pressMs), tween(ArcMotion.Duration.spring, easing = ArcMotion.Ease.spring))
        /** Motion `whileTap` with a 120ms standard dip and the snappy spring back. */
        fun motion(scale: Float) = PressSpec(scale, ArcMotion.tween(ArcMotion.Duration.instant), ArcMotion.Spring.snappy.spec())
    }
}

/** The scale a press drives, for a graphicsLayer. Disabled or reduced motion stays at 1. */
@Composable
fun rememberPressScale(source: InteractionSource, spec: PressSpec, enabled: Boolean = true): State<Float> {
    val reduced = LocalArcReducedMotion.current
    val scale = remember { Animatable(1f) }
    LaunchedEffect(source, enabled, reduced) {
        // Turning off mid-press (say, a trigger that becomes something else on click) still lets go.
        if ((!enabled || reduced) && scale.value != 1f) launch { if (reduced) scale.snapTo(1f) else scale.animateTo(1f, spec.release) }
        source.interactions.collect {
            if (!enabled || reduced) return@collect
            when (it) {
                is PressInteraction.Press -> launch { scale.animateTo(spec.scale, spec.press) }
                is PressInteraction.Release, is PressInteraction.Cancel -> launch { scale.animateTo(1f, spec.release) }
            }
        }
    }
    return scale.asState()
}
