package arc.compose.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import arc.compose.color.animateCssColorAsState
import arc.compose.motion.ArcMotion
import arc.compose.theme.ArcTheme
import arc.compose.theme.LocalArcContentColor
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ArcIconMorphName { Menu, Play, Plus, Copy, Theme, Chevron, Bell, Heart }
enum class ArcChevronPointing { Down, Right }

private val EaseOutCss: Easing = CubicBezierEasing(0f, 0f, .58f, 1f)
private fun path(d: String) = PathParser().parsePathString(d).toPath()
private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

/**
 * Port of registry/components/icon-morph: icons that morph between two states instead of swapping. Lines rotate and slide
 * into place, shapes interpolate their outlines, the bell rings when it turns on and the heart bursts when liked. Every
 * morph rides an interruptible spring, so toggling quickly reverses from wherever the icon is. Decorative: put it inside a
 * control that carries the accessible name and pressed state.
 */
@Composable
fun ArcIconMorph(
    name: ArcIconMorphName,
    state: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    strokeWidth: Float = 1.75f,
    color: Color = Color.Unspecified,
    /** Chevron only: degrees it turns when [state] is true, and where it points at rest. */
    turn: Float = 180f,
    pointing: ArcChevronPointing = ArcChevronPointing.Down,
    /** Heart only: the colour of a like; the danger role by default. */
    likeColor: Color = Color.Unspecified,
) {
    val tint = if (color != Color.Unspecified) color else LocalArcContentColor.current.takeIf { it != Color.Unspecified } ?: ArcTheme.colors.foreground
    val reduced = ArcTheme.reducedMotion
    val m = Modifier.size(size).then(modifier)
    when (name) {
        ArcIconMorphName.Menu -> MenuMorph(state, m, strokeWidth, tint, reduced)
        ArcIconMorphName.Play -> PlayMorph(state, m, tint, reduced)
        ArcIconMorphName.Plus -> PlusMorph(state, m, strokeWidth, tint, reduced)
        ArcIconMorphName.Copy -> CopyMorph(state, m, strokeWidth, tint, reduced)
        ArcIconMorphName.Theme -> ThemeMorph(state, m, strokeWidth, tint, reduced)
        ArcIconMorphName.Chevron -> ChevronMorph(state, m, strokeWidth, tint, reduced, turn, pointing)
        ArcIconMorphName.Bell -> BellMorph(state, m, strokeWidth, tint, reduced)
        ArcIconMorphName.Heart -> HeartMorph(state, m, strokeWidth, tint, reduced, if (likeColor != Color.Unspecified) likeColor else ArcTheme.colors.danger)
    }
}

@Composable
private fun progress(state: Boolean, spec: AnimationSpec<Float>, reduced: Boolean): Float {
    val p by animateFloatAsState(if (state) 1f else 0f, if (reduced) snap() else spec)
    return p
}

/** Draws in the 24-unit grid of the web icons. */
private inline fun DrawScope.grid(block: DrawScope.() -> Unit) = scale(size.width / 24f, size.height / 24f, pivot = Offset.Zero) { block() }
private fun DrawScope.stroke(w: Float) = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)

/** Menu to close: the outer lines slide to the middle as they rotate into an X, and the middle line folds away. */
@Composable
private fun MenuMorph(state: Boolean, modifier: Modifier, sw: Float, color: Color, reduced: Boolean) {
    val p = progress(state, ArcMotion.Spring.morph.spec(), reduced)
    val s = progress(state, ArcMotion.Spring.snappy.spec(), reduced)
    val o by animateFloatAsState(if (state) 0f else 1f, if (reduced) snap() else tween(ArcMotion.Duration.fast))
    Canvas(modifier) {
        grid {
            withTransform({ translate(0f, 6f * p); rotate(45f * p, Offset(12f, 6f)) }) { drawLine(color, Offset(4f, 6f), Offset(20f, 6f), sw, StrokeCap.Round) }
            val half = 8f * lerp(1f, .2f, s)
            drawLine(color.copy(alpha = color.alpha * o), Offset(12f - half, 12f), Offset(12f + half, 12f), sw, StrokeCap.Round)
            withTransform({ translate(0f, -6f * p); rotate(-45f * p, Offset(12f, 18f)) }) { drawLine(color, Offset(4f, 18f), Offset(20f, 18f), sw, StrokeCap.Round) }
        }
    }
}

private val PlayQuads = listOf(listOf(7f, 4.5f, 12f, 7.42f, 12f, 16.58f, 7f, 19.5f), listOf(12f, 7.42f, 19.5f, 11.8f, 19.5f, 12.2f, 12f, 16.58f))
private val PauseQuads = listOf(listOf(6.5f, 5f, 10f, 5f, 10f, 19f, 6.5f, 19f), listOf(14f, 5f, 17.5f, 5f, 17.5f, 19f, 14f, 19f))

/** Play to pause: the triangle splits into two halves that straighten into bars. */
@Composable
private fun PlayMorph(state: Boolean, modifier: Modifier, color: Color, reduced: Boolean) {
    val p = progress(state, ArcMotion.Spring.morph.spec(), reduced)
    Canvas(modifier) {
        grid {
            for (q in 0..1) {
                val a = PlayQuads[q]; val b = PauseQuads[q]
                val path = Path().apply {
                    for (i in 0 until 4) {
                        val x = lerp(a[i * 2], b[i * 2], p); val y = lerp(a[i * 2 + 1], b[i * 2 + 1], p)
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                drawPath(path, color)
                drawPath(path, color, style = stroke(1.5f))
            }
        }
    }
}

/** Plus to check: each bar swings its ends to become one leg of the check. */
@Composable
private fun PlusMorph(state: Boolean, modifier: Modifier, sw: Float, color: Color, reduced: Boolean) {
    val p = progress(state, ArcMotion.Spring.morph.spec(), reduced)
    Canvas(modifier) {
        grid {
            drawLine(color, Offset(lerp(12f, 20f, p), lerp(5f, 6.5f, p)), Offset(lerp(12f, 9.5f, p), lerp(19f, 17f, p)), sw, StrokeCap.Round)
            drawLine(color, Offset(lerp(5f, 4.5f, p), 12f), Offset(lerp(19f, 9.5f, p), lerp(12f, 17f, p)), sw, StrokeCap.Round)
        }
    }
}

private val CopyBack = path("M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2")
private val CopyCheck = path("M5 12.5 L9.5 17 L19 7.5")

/** Copy to check: the back sheet tucks under the front one, the front one settles away, and the check draws in. */
@Composable
private fun CopyMorph(state: Boolean, modifier: Modifier, sw: Float, color: Color, reduced: Boolean) {
    val p = progress(state, ArcMotion.Spring.smooth.spec(), reduced)
    val o by animateFloatAsState(if (state) 0f else 1f, if (reduced) snap() else tween(ArcMotion.Duration.fast))
    // The check waits 60ms on the way in, and leaves at once.
    val draw = remember { Animatable(if (state) 1f else 0f) }
    val drawAlpha = remember { Animatable(if (state) 1f else 0f) }
    LaunchedEffect(state, reduced) {
        if (reduced) { draw.snapTo(if (state) 1f else 0f); drawAlpha.snapTo(if (state) 1f else 0f); return@LaunchedEffect }
        val d = if (state) 60 else 0
        kotlinx.coroutines.coroutineScope {
            launch { draw.animateTo(if (state) 1f else 0f, arc.compose.motion.delayed(d, ArcMotion.Spring.smooth.spec())) }
            launch { drawAlpha.animateTo(if (state) 1f else 0f, tween(80, d)) }
        }
    }
    val measure = remember { PathMeasure().apply { setPath(CopyCheck, false) } }
    Canvas(modifier) {
        grid {
            val st = stroke(sw)
            translate(4f * p, 4f * p) { drawPath(CopyBack, color.copy(alpha = color.alpha * o), style = st) }
            val k = lerp(1f, .7f, p)
            scale(k, k, Offset(15f, 15f)) {
                drawRoundRect(color.copy(alpha = color.alpha * o), Offset(8f, 8f), Size(14f, 14f), androidx.compose.ui.geometry.CornerRadius(2f), style = st)
            }
            val f = draw.value.coerceIn(0f, 1f)
            if (drawAlpha.value > 0f && f > 0f) {
                val part = Path(); measure.getSegment(0f, measure.length * f, part, true)
                drawPath(part, color.copy(alpha = color.alpha * drawAlpha.value.coerceIn(0f, 1f)), style = st)
            }
        }
    }
}

private val Rays = (0 until 8).map { i ->
    val a = i * PI / 4; val c = cos(a).toFloat(); val s = sin(a).toFloat()
    fun r(v: Float) = (v * 100).roundToInt() / 100f
    Offset(r(12 + c * 7.5f), r(12 + s * 7.5f)) to Offset(r(12 + c * 10), r(12 + s * 10))
}

/** Sun to moon: the disc grows while a shadow slides across it from the corner, carving the crescent, and the rays fold in. */
@Composable
private fun ThemeMorph(state: Boolean, modifier: Modifier, sw: Float, color: Color, reduced: Boolean) {
    val p = progress(state, ArcMotion.Spring.morph.spec(), reduced)
    val o by animateFloatAsState(if (state) 0f else 1f, if (reduced) snap() else tween(ArcMotion.Duration.fast))
    Canvas(modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        grid {
            val st = stroke(sw)
            val r = lerp(4.5f, 8.5f, p)
            val shadow = Offset(lerp(30f, 18f, p), lerp(-6f, 6f, p))
            val disc = Path().apply { addOval(Rect(Offset(12f, 12f), r)) }
            val bite = Path().apply { addOval(Rect(shadow, 6.5f)) }
            // The disc's edge outside the shadow...
            val outside = Path().apply { addRect(Rect(-8f, -8f, 32f, 32f)); op(this, bite, androidx.compose.ui.graphics.PathOperation.Difference) }
            clipPath(outside) { drawPath(disc, color, style = st) }
            // ...and the shadow's edge inside the disc.
            clipPath(disc) { drawPath(bite, color, style = st) }
            if (o > 0f) withTransform({ rotate(90f * p, Offset(12f, 12f)); scale(lerp(1f, .4f, p), lerp(1f, .4f, p), Offset(12f, 12f)) }) {
                Rays.forEach { (a, b) -> drawLine(color.copy(alpha = color.alpha * o), a, b, sw, StrokeCap.Round) }
            }
        }
    }
}

/** A chevron that turns on a spring, for disclosure and sort controls. */
@Composable
private fun ChevronMorph(state: Boolean, modifier: Modifier, sw: Float, color: Color, reduced: Boolean, turn: Float, pointing: ArcChevronPointing) {
    val p = progress(state, ArcMotion.Spring.morph.spec(), reduced)
    val d = remember(pointing) { path(if (pointing == ArcChevronPointing.Down) "M6 9 L12 15 L18 9" else "M9 6 L15 12 L9 18") }
    Canvas(modifier) { grid { rotate(turn * p, Offset(12f, 12f)) { drawPath(d, color, style = stroke(sw)) } } }
}

private val BellPath = path("M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9")
private val ClapperPath = path("M10.3 21a1.94 1.94 0 0 0 3.4 0")
private val SlashPath = path("M3 3 L21 21")

/** Turning on rings the bell from its top, with the clapper lagging behind; turning off strikes it through. */
@Composable
private fun BellMorph(state: Boolean, modifier: Modifier, sw: Float, color: Color, reduced: Boolean) {
    var rings by remember { mutableIntStateOf(0) }
    val prev = remember { booleanArrayOf(state) }
    if (prev[0] != state) { prev[0] = state; if (state) rings++ }
    val swing = remember { Animatable(0f) }
    val shift = remember { Animatable(0f) }
    LaunchedEffect(rings) {
        if (rings == 0 || reduced) return@LaunchedEffect
        kotlinx.coroutines.coroutineScope {
            launch {
                swing.snapTo(0f)
                swing.animateTo(0f, keyframes { durationMillis = 900; val v = listOf(0f, 16f, -13f, 9f, -6f, 3f); v.forEachIndexed { i, x -> x at (900 * i / 6) using EaseOutCss } })
            }
            launch {
                shift.snapTo(0f)
                kotlinx.coroutines.delay(0)
                shift.animateTo(0f, keyframes { durationMillis = 940; val v = listOf(0f, 0f, -2.2f, 2f, -1.4f, .9f, -.4f); 0f at 0; v.drop(1).forEachIndexed { i, x -> x at (40 + 900 * i / 6) using EaseOutCss } })
            }
        }
    }
    val slash by animateFloatAsState(if (state) 0f else 1f, if (reduced) snap() else ArcMotion.Spring.smooth.spec())
    val slashAlpha by animateFloatAsState(if (state) 0f else 1f, if (reduced) snap() else tween(80))
    val measure = remember { PathMeasure().apply { setPath(SlashPath, false) } }
    Canvas(modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        grid {
            val st = stroke(sw)
            val part = Path().also { measure.getSegment(0f, measure.length * slash.coerceIn(0f, 1f), it, true) }
            rotate(swing.value, Offset(12f, 2f)) { drawPath(BellPath, color, style = st) }
            translate(shift.value, 0f) { drawPath(ClapperPath, color, style = st) }
            // The mask cuts a 5-unit gap where the slash crosses the bell.
            if (slashAlpha > 0f && slash > 0f) {
                drawPath(part, Color.Black.copy(alpha = slashAlpha.coerceIn(0f, 1f)), style = Stroke(5f, cap = StrokeCap.Round, join = StrokeJoin.Round), blendMode = BlendMode.DstOut)
                drawPath(part, color.copy(alpha = color.alpha * slashAlpha.coerceIn(0f, 1f)), style = st)
            }
        }
    }
}

private val HeartPath = path("M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7Z")
private val Sparks = (0 until 7).map { i ->
    val a = -PI / 2 + i * 2 * PI / 7
    Triple(cos(a).toFloat(), sin(a).toFloat(), if (i % 2 == 1) 1f else 1.4f)
}

/** Like: the heart fills with a pop, and a ring and a few sparks burst out once. Unliking simply empties it. */
@Composable
private fun HeartMorph(state: Boolean, modifier: Modifier, sw: Float, color: Color, reduced: Boolean, like: Color) {
    var likes by remember { mutableIntStateOf(0) }
    val prev = remember { booleanArrayOf(state) }
    if (prev[0] != state) { prev[0] = state; if (state) likes++ }
    val burst = likes > 0 && state && !reduced
    val tint by animateCssColorAsState(if (state) like else color, if (reduced) snap() else tween(ArcMotion.Duration.fast, easing = ArcMotion.Ease.standard))
    val fill by animateFloatAsState(if (state) 1f else 0f, if (reduced) snap() else tween(ArcMotion.Duration.fast))
    val pop = remember { Animatable(1f) }
    val ring = remember { Animatable(1f) }
    val spark = remember { Animatable(1f) }
    LaunchedEffect(likes) {
        if (likes == 0 || reduced || !state) return@LaunchedEffect
        kotlinx.coroutines.coroutineScope {
            launch { pop.snapTo(.72f); pop.animateTo(1f, keyframes { durationMillis = 450; .72f at 0 using ArcMotion.Ease.enter; 1.14f at 225 using ArcMotion.Ease.enter }) }
            launch { ring.snapTo(0f); ring.animateTo(1f, tween(500, easing = ArcMotion.Ease.enter)) }
            launch { spark.snapTo(0f); spark.animateTo(1f, tween(550, 50, ArcMotion.Ease.enter)) }
        }
    }
    Canvas(modifier) {
        grid {
            if (burst) {
                val t = ring.value
                if (t < 1f) {
                    val w = lerp(3f, 0f, t)
                    if (w > 0f) drawCircle(tint.copy(alpha = tint.alpha * lerp(.5f, 0f, t)), lerp(4f, 13f, t), Offset(12f, 12f), style = Stroke(w))
                }
                val u = spark.value
                if (u < 1f) Sparks.forEach { (x, y, r) ->
                    drawCircle(tint.copy(alpha = tint.alpha * (1f - u)), r * lerp(1f, .3f, u), Offset(12f + x * lerp(7f, 14f, u), 12f + y * lerp(7f, 14f, u)))
                }
            }
            val k = if (burst) pop.value else 1f
            scale(k, k, Offset(12f, 12f)) {
                if (fill > 0f) drawPath(HeartPath, tint.copy(alpha = tint.alpha * fill.coerceIn(0f, 1f)), style = Fill)
                drawPath(HeartPath, tint, style = stroke(sw))
            }
        }
    }
}

