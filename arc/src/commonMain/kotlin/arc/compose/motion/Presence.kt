package arc.compose.motion

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max

/**
 * One Motion target (`{ opacity, x, y, scale, filter: blur() }`). [blur] is the CSS blur length, which is a Gaussian
 * standard deviation; it is converted for Compose's BlurEffect, which takes a radius.
 */
@Immutable
data class MotionFrame(
    val alpha: Float = 1f,
    val x: Dp = 0.dp,
    val y: Dp = 0.dp,
    val scale: Float = 1f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val blur: Dp = 0.dp,
    /** Degrees, clockwise. */
    val rotate: Float = 0f,
) {
    companion object { val Rest = MotionFrame() }
}

/** Per-property transitions, like Motion's `transition={{ opacity: …, y: …, filter: … }}`. */
@Immutable
data class MotionSpecs(
    val opacity: FiniteAnimationSpec<Float>,
    val transform: FiniteAnimationSpec<Float> = opacity,
    val blur: FiniteAnimationSpec<Float> = opacity,
) {
    companion object {
        fun all(spec: FiniteAnimationSpec<Float>) = MotionSpecs(spec, spec, spec)
        val Instant = all(snap())
    }
}

/** CSS `filter: blur(σ)` to Compose's BlurEffect radius (Skia and Android use σ = 0.57735·r + 0.5). */
fun Density.cssBlurRadiusPx(sigma: Dp): Float {
    val s = sigma.toPx()
    return if (s <= 0f) 0f else max(0f, (s - .5f) / .57735f)
}

/** Applies a frame to the layer. */
fun Modifier.motionFrame(frame: () -> MotionFrame, origin: TransformOrigin = TransformOrigin.Center): Modifier = graphicsLayer {
    val f = frame()
    alpha = f.alpha.coerceIn(0f, 1f)
    translationX = f.x.toPx()
    translationY = f.y.toPx()
    scaleX = f.scale * f.scaleX
    scaleY = f.scale * f.scaleY
    rotationZ = f.rotate
    transformOrigin = origin
    val r = cssBlurRadiusPx(f.blur)
    renderEffect = if (r > .01f) BlurEffect(r, r, TileMode.Decal) else null
}

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun lerp(a: Dp, b: Dp, t: Float) = a + (b - a) * t

/**
 * Motion's `initial` / `animate` / `exit` for content inside AnimatedVisibility or AnimatedContent. Opacity, transform
 * and blur each run on their own spec, entering and leaving. Use with EnterTransition.None / ExitTransition.None: the
 * scope waits for these animations before removing exiting content.
 */
@Composable
fun AnimatedVisibilityScope.presence(
    initial: MotionFrame,
    exit: MotionFrame,
    enterSpecs: MotionSpecs,
    exitSpecs: MotionSpecs,
    origin: TransformOrigin = TransformOrigin.Center,
): Modifier {
    val t = transition
    val alphaP = t.phase(enterSpecs.opacity, exitSpecs.opacity, "alpha")
    val transformP = t.phase(enterSpecs.transform, exitSpecs.transform, "transform")
    val blurP = t.phase(enterSpecs.blur, exitSpecs.blur, "blur")
    return Modifier.motionFrame({
        fun <T> pick(p: Float, rest: T, mix: (T, T, Float) -> T, from: T, to: T) = if (p <= 1f) mix(from, rest, p) else mix(rest, to, p - 1f)
        val a = alphaP.value
        val m = transformP.value
        val b = blurP.value
        MotionFrame(
            alpha = pick(a, 1f, ::lerp, initial.alpha, exit.alpha),
            x = pick(m, 0.dp, ::lerp, initial.x, exit.x),
            y = pick(m, 0.dp, ::lerp, initial.y, exit.y),
            scale = pick(m, 1f, ::lerp, initial.scale, exit.scale),
            scaleX = pick(m, 1f, ::lerp, initial.scaleX, exit.scaleX),
            scaleY = pick(m, 1f, ::lerp, initial.scaleY, exit.scaleY),
            blur = pick(b, 0.dp, ::lerp, initial.blur, exit.blur).coerceAtLeast(0.dp),
            rotate = pick(m, 0f, ::lerp, initial.rotate, exit.rotate),
        )
    }, origin)
}

/** 0 before entering, 1 visible, 2 after leaving. */
@Composable
private fun Transition<EnterExitState>.phase(enter: FiniteAnimationSpec<Float>, exit: FiniteAnimationSpec<Float>, label: String) =
    animateFloat(transitionSpec = { if (targetState == EnterExitState.PostExit) exit else enter }, label = label) {
        when (it) { EnterExitState.PreEnter -> 0f; EnterExitState.Visible -> 1f; EnterExitState.PostExit -> 2f }
    }
