package arc.compose.components.text

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.ArcSpring
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.bleed
import arc.compose.motion.gradientMask
import arc.compose.motion.motionFrame
import arc.compose.motion.presence
import arc.compose.motion.springWidth
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTheme
import arc.compose.motion.frameDelay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private const val BAND = 2.2f
private val Falloff = listOf(-1f to 0f, -.5f to .5f, -.2f to .9f, 0f to 1f, .2f to .9f, .5f to .5f, 1f to 0f)

/** The shimmer gradient at sweep [t] over a base [settle] of the way to solid, with CSS's stop fix-up (no stop before the previous one). */
private class ShimmerBrush(val t: Float, val settle: Float, val emPx: Float, val highlight: Color, val baseColor: Color) : ShaderBrush() {
    override fun createShader(size: Size): Shader {
        val w = size.width.coerceAtLeast(1f)
        val base = mixOklab(highlight, baseColor, settle)
        val stops = mutableListOf(0f to base)
        Falloff.forEach { (offset, strength) -> stops += (t * w + (2 * t - 1 + offset) * BAND * emPx) to mixOklab(highlight, base, strength) }
        stops += w to base
        for (i in 1 until stops.size) if (stops[i].first < stops[i - 1].first) stops[i] = stops[i - 1].first to stops[i].second
        val from = stops.first().first; val to = stops.last().first.coerceAtLeast(from + 1f)
        return LinearGradientShader(Offset(from, 0f), Offset(to, 0f), stops.map { it.second }, stops.map { (it.first - from) / (to - from) })
    }
    override fun equals(other: Any?) = other is ShimmerBrush && other.t == t && other.settle == settle && other.emPx == emPx && other.highlight == highlight && other.baseColor == baseColor
    override fun hashCode() = t.hashCode() * 31 + settle.hashCode()
}

/**
 * Port of registry/components/text-shimmer: a calm light sweep across a short status line while work is ongoing. When
 * [active] turns false the band glides off and the text settles to solid; a changed label rises in place while the line
 * springs to its new width.
 */
@Composable
fun ArcTextShimmer(text: String, style: TextStyle, modifier: Modifier = Modifier, active: Boolean = true, durationSeconds: Float = 1.8f, color: Color = ArcTheme.colors.foreground) {
    val reduced = ArcTheme.reducedMotion
    val c = ArcTheme.colors
    val density = LocalDensity.current
    val sweep = remember { Animatable(0f) }
    val settle = remember { Animatable(if (active) 0f else 1f) }
    LaunchedEffect(active, reduced) {
        if (reduced) sweep.snapTo(0f)
        if (!(active && !reduced)) return@LaunchedEffect
        var wait = if (sweep.value > 0f) 0L else 120L
        while (true) {
            if (sweep.value >= 1f) sweep.snapTo(0f)
            frameDelay(wait)
            sweep.animateTo(1f, tween((durationSeconds * 1000 * (1f - sweep.value)).toInt(), easing = LinearEasing))
            wait = (durationSeconds * 320).toLong()
        }
    }
    LaunchedEffect(active) {
        if (active) { settle.animateTo(0f, ArcMotion.tween(if (reduced) 0 else ArcMotion.Duration.standard)); return@LaunchedEffect }
        val t = sweep.value
        if (!reduced && t > 0f && t < 1f) launch { sweep.animateTo(1f, tween((minOf(.42f, durationSeconds * (1 - t) * .5f) * 1000).toInt(), easing = ArcMotion.Ease.enter)) }
        settle.animateTo(1f, ArcMotion.tween(if (reduced) ArcMotion.Duration.instant else 360))
    }
    val emPx = with(density) { style.fontSize.toPx() }
    val base = mixOklab(color, c.textMuted, .12f)
    val em = with(density) { style.fontSize.toDp() }
    Box(modifier.springWidth(ArcMotion.Spring.morph.spec(), !reduced).clearAndSetSemantics { contentDescription = text }) {
        PopSwap(text) { label ->
            val m = if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(tween(ArcMotion.Duration.instant)), MotionSpecs.all(tween(ArcMotion.Duration.instant)))
            else presence(
                MotionFrame(alpha = 0f, y = em * .3f, blur = ArcMotion.Blur.soft.dp), MotionFrame(alpha = 0f, y = em * -.24f, blur = ArcMotion.Blur.subtle.dp),
                MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast)),
            )
            ArcText(label, m, style = style.copy(brush = ShimmerBrush(sweep.value, settle.value, emPx, color, base)), maxLines = 1)
        }
    }
}

private const val CELL = 1.6f
private val Landing = CubicBezierEasing(.12f, .8f, .16f, 1f)
private const val DIGITS = "0123456789"
private const val LOWER = "abcdefghijklmnopqrstuvwxyz"
private val UPPER = LOWER.uppercase()

private fun classOf(c: Char) = when { c in DIGITS -> DIGITS; c in LOWER -> LOWER; c in UPPER -> UPPER; else -> null }

/** The same LCG as the original, so the same change always spins the same letters. */
private fun seeded(seed: Long): () -> Double {
    var state = (seed and 0xffffffffL).let { if (it == 0L) 1L else it }
    return { state = (state * 1664525L + 1013904223L) and 0xffffffffL; state / 4294967296.0 }
}

private fun buildStrip(from: String, to: Char, spins: Int, rising: Boolean, seed: Long): List<String> {
    val target = to.toString()
    if (from == target) return listOf(target)
    val set = classOf(to) ?: return listOf(from, target)
    if (set == DIGITS && from.length == 1 && classOf(from[0]) == DIGITS) {
        val a = from[0] - '0'; val b = to - '0'
        val steps = spins * 10 + if (rising) (b - a + 10) % 10 else (a - b + 10) % 10
        return (0..steps).map { i -> "${((a + if (rising) i else -i) + 100) % 10}" }
    }
    val random = seeded(seed)
    val fillers = (0 until maxOf(2, spins * 5 + 2)).map { set[(random() * set.length).toInt()].toString() }
    return listOf(from) + fillers + target
}

private class Reel(val key: String, char: Char, val strip0: List<String>, val grow: Boolean, val time: Int) {
    var char by mutableStateOf(char)
    var strip by mutableStateOf(strip0)
    var from = 0f
    var time2 = time
    val pos = Animatable(0f)
    var leaving by mutableStateOf(false)
    var generation by mutableStateOf(0)
}

/**
 * Port of registry/components/slot-text: every character is a reel. Digits count through the wheel the way the number
 * moved, letters shuffle through the alphabet, reels land one after another left to right with a soft, overshoot-free
 * landing and a motion blur that follows their speed; each slot's width follows its character on a spring.
 */
@Composable
fun ArcSlotText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    rising: Boolean = true,
    numeric: Boolean = false,
    durationSeconds: Float = .9f,
    staggerSeconds: Float = .07f,
    spins: Int = 1,
) {
    val reduced = ArcTheme.reducedMotion
    val chars = text.toList()
    val fromEnd = numeric
    val lead = if (fromEnd) chars.indexOfFirst { it.isLetterOrDigit() } else 0
    val prefix = if (lead < 0) chars.size else lead
    fun keyOf(i: Int) = if (i < prefix) "p$i" else if (fromEnd) "e${chars.size - 1 - i}" else "s$i"
    val reels = remember { mutableStateListOf<Reel>() }
    val first = reels.isEmpty()
    val keys = chars.indices.map(::keyOf)
    chars.forEachIndexed { i, ch ->
        val k = keyOf(i)
        val time = ((durationSeconds + i * staggerSeconds) * 1000).toInt()
        val r = reels.firstOrNull { it.key == k && !it.leaving }
        if (r == null) {
            val strip = if (!first && !reduced) buildStrip("", ch, spins, rising, ch.code.toLong() + i) else listOf(ch.toString())
            val nr = Reel(k, ch, strip, grow = !first, time = time)
            // Keep reading order: insert where this key belongs.
            val at = reels.indexOfFirst { o -> keys.indexOf(o.key).let { it > i } }
            if (at < 0) reels.add(nr) else reels.add(at, nr)
        } else if (r.char != ch) {
            val current = r.pos.value
            val index = current.roundToInt().coerceIn(0, r.strip.size - 1)
            val visible = r.strip[index]
            r.strip = if (reduced) listOf(ch.toString()) else buildStrip(visible, ch, spins, rising, ch.code * 31L + visible[0].code * 7L + i + r.strip.size)
            r.from = if (reduced) 0f else current - index
            r.time2 = time
            r.char = ch
            r.generation++
        }
    }
    reels.forEach { if (it.key !in keys) it.leaving = true }

    val em = with(LocalDensity.current) { style.fontSize.toDp() }
    val reelStyle = style.copy(lineHeight = 1.15.em, fontFeatureSettings = "tnum")
    Row(modifier.height(em * 1.15f).clearAndSetSemantics { contentDescription = text }, verticalAlignment = Alignment.Top) {
        reels.toList().forEach { r -> key(r) { ReelView(r, reelStyle, em, reduced) { reels.remove(r) } } }
    }
}

@Composable
private fun ReelView(r: Reel, style: TextStyle, em: androidx.compose.ui.unit.Dp, reduced: Boolean, remove: () -> Unit) {
    val measurer = rememberTextMeasurer()
    val target = measurer.measure(if (r.char == ' ') " " else r.char.toString(), style).size.width.toFloat()
    val width = remember { Animatable(if (r.grow && !reduced) 0f else target) }
    LaunchedEffect(r.generation, reduced) {
        val last = (r.strip.size - 1).toFloat()
        if (reduced) { r.pos.snapTo(last); width.snapTo(target); return@LaunchedEffect }
        r.pos.snapTo(r.from)
        launch { r.pos.animateTo(last, tween(if (last == 0f) 200 else r.time2, easing = Landing)) }
        if (width.value != target) launch { width.animateTo(target, ArcSpring.visual(minOf(r.time2 / 1000f, .6f)).spec()) }
    }
    LaunchedEffect(r.leaving) {
        if (!r.leaving) return@LaunchedEffect
        if (!reduced) width.animateTo(0f, ArcSpring.visual(.35f).spec())
        remove()
    }
    val density = LocalDensity.current
    val pitchPx = with(density) { (em * CELL).toPx() }
    val feather = with(density) { (em * .24f).toPx() }
    Box(Modifier.layout { m, c ->
        val p = m.measure(c.copy(minWidth = 0, maxWidth = androidx.compose.ui.unit.Constraints.Infinity))
        // The strip centres its glyphs in the slot, so a slot narrower than its glyph overflows evenly while it springs.
        layout(width.value.roundToInt(), (em * 1.15f).roundToPx()) { p.place(((width.value - p.width) / 2).roundToInt(), 0) }
    }) {
        // The window reaches .22em past the line (and .08em sideways) and feathers its top and bottom .24em.
        Box(
            Modifier.bleed(em * .08f, em * .22f, em * .08f, em * .22f).clipToBounds()
                .gradientMask { _, h -> Brush.verticalGradient(0f to Color.Transparent, (feather / h) to Color.Black, (1f - feather / h) to Color.Black, 1f to Color.Transparent) }
                .padding(horizontal = em * .08f, vertical = em * .22f),
        ) {
            Column(
                Modifier.layout { m, c -> val p = m.measure(c.copy(maxHeight = androidx.compose.ui.unit.Constraints.Infinity)); layout(p.width, (em * 1.15f).roundToPx()) { p.place(0, 0) } }
                    .motionFrame({
                        val v = abs(r.pos.velocity) * .05f
                        MotionFrame(y = em * (-.225f - r.pos.value * CELL), blur = if (v < .15f) 0.dp else minOf(v, 2.4f).dp)
                    }),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                r.strip.forEach { cell ->
                    Box(Modifier.height(em * CELL).padding(top = em * .225f)) { ArcText(if (cell == " ") " " else cell, style = style, maxLines = 1) }
                }
            }
        }
    }
}
