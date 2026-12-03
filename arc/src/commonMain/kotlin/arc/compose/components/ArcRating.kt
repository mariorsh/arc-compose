package arc.compose.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import arc.compose.motion.ArcMotion
import arc.compose.motion.ArcSpring
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.delayed
import arc.compose.motion.presence
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class ArcRatingSize(val cell: Dp, val glyph: Dp) { Sm(28.dp, 18.dp), Md(36.dp, 24.dp), Lg(44.dp, 30.dp) }

private val DefaultWords = listOf("Poor", "Fair", "Good", "Great", "Excellent")
/** Scale per second handed to a resting star: it peaks near 1.18, then the snappy spring settles it back to 1. */
private const val POP_VELOCITY = 9f
/** Commits closer together than this pop only the chosen star, so held arrow keys stay calm. */
private const val WAVE_GAP = 260L

private class Pulse(val key: Int, val value: Float, val wave: Boolean)

/**
 * Port of registry/components/rating. The fill sweeps star by star away from where the value was; a commit pops the
 * stars in a short wave; the word beside them rolls the way the value moved. Hovering previews, pressing dips the star,
 * dragging scrubs, and arrows, digits, Home/End and Backspace work from the keyboard.
 */
@Composable
fun ArcRating(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    max: Int = 5,
    readOnly: Boolean = false,
    disabled: Boolean = false,
    description: String? = null,
    size: ArcRatingSize = ArcRatingSize.Md,
    allowHalf: Boolean = false,
    allowClear: Boolean = true,
    showValue: Boolean = true,
    valueLabels: List<String>? = null,
    emptyLabel: String = "Not rated",
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val step = if (allowHalf) .5f else 1f
    fun normalize(v: Float) = (kotlin.math.round(v / step) * step).coerceIn(0f, max.toFloat())
    val current = normalize(value)
    var preview by remember { mutableStateOf<Float?>(null) }
    var pressed by remember { mutableStateOf<Int?>(null) }
    var pulse by remember { mutableStateOf<Pulse?>(null) }
    var pulseKey by remember { mutableIntStateOf(0) }
    val lastCommit = remember { longArrayOf(Long.MIN_VALUE / 2) }
    val heldAt = remember { arrayOf<Float?>(null) }
    val display = preview ?: current
    val sweep = remember { floatArrayOf(display, display) } // from, to
    if (sweep[1] != display) { sweep[0] = sweep[1]; sweep[1] = display }
    val direction = if (sweep[1] >= sweep[0]) 1 else -1
    val interactive = !readOnly && !disabled
    val onChange by rememberUpdatedState(onValueChange)

    val words = valueLabels ?: if (max == 5 && !allowHalf) DefaultWords else null
    fun wordFor(v: Float) = if (v % 1f == 0f) words?.getOrNull(v.toInt() - 1) else null
    fun numText(v: Float) = if (v % 1f == 0f) "${v.toInt()}" else "$v"
    fun textFor(v: Float) = if (v <= 0f) emptyLabel else wordFor(v) ?: "${numText(v)} out of $max"

    fun commit(next: Float, toggle: Boolean, time: Long) {
        if (!interactive) return
        var chosen = normalize(next)
        if (toggle && allowClear && chosen == current) chosen = 0f
        if (!allowClear) chosen = max(step, chosen)
        if (preview != null) heldAt[0] = preview
        preview = null
        pulseKey++
        pulse = Pulse(pulseKey, chosen, time - lastCommit[0] > WAVE_GAP)
        lastCommit[0] = time
        if (chosen != current) onChange(chosen)
    }

    val cellPx = with(density) { size.cell.toPx() }
    val gapPx = with(density) { 2.dp.toPx() }
    val inset = (size.glyph - size.cell) / 2
    // The stars' row is shifted by `inset` (negative margins), so pointer x is measured from the first cell's edge.
    fun valueAt(x: Float): Float {
        for (i in 0 until max) {
            val left = i * (cellPx + gapPx)
            if (i == 0 && x < left - cellPx / 2) return if (allowClear) 0f else step
            if (x <= left + cellPx + 1 || i == max - 1) return if (allowHalf && x < left + cellPx / 2) i + .5f else i + 1f
        }
        return current
    }
    fun starOf(v: Float): Int? = if (v > 0f) ceil(v).toInt() - 1 else null

    Column(modifier.semantics { contentDescription = label; stateDescription = textFor(current) }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ArcText(label, style = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium), color = c.foreground)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .layout { m, cs ->
                        val d = inset.roundToPx()
                        val p = m.measure(cs)
                        layout(p.width + 2 * d, p.height) { p.place(d, 0) }
                    }
                    .alpha(if (disabled) .5f else 1f)
                    .then(if (!interactive) Modifier else Modifier.pointerInput(max, allowHalf, allowClear, current) {
                        awaitPointerEventScope {
                            var down: Float? = null
                            var last = 0f
                            var scrub = false
                            var touch = false
                            while (true) {
                                val e = awaitPointerEvent()
                                val ch = e.changes.first()
                                val at = valueAt(ch.position.x)
                                when (e.type) {
                                    PointerEventType.Press -> {
                                        down = at; last = at; scrub = false; touch = ch.type != PointerType.Mouse
                                        if (touch) preview = at
                                        pressed = starOf(at)
                                    }
                                    PointerEventType.Move, PointerEventType.Enter -> if (down != null) {
                                        if (at != last) { last = at; scrub = true }
                                        pressed = starOf(at)
                                        if (touch || scrub) preview = at
                                    } else if (ch.type == PointerType.Mouse && heldAt[0] != at) { heldAt[0] = null; preview = at }
                                    PointerEventType.Release -> if (down != null) {
                                        down = null; pressed = null
                                        commit(at, !scrub, nowMs())
                                        heldAt[0] = if (touch) null else at
                                        if (touch) preview = null
                                    }
                                    PointerEventType.Exit -> if (!touch) { down = null; heldAt[0] = null; pressed = null; if (ch.type == PointerType.Mouse) preview = null }
                                }
                            }
                        }
                    })
                    .focusable(interactive)
                    .onKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown || !interactive) return@onKeyEvent false
                        val next: Float = when (e.key) {
                            Key.DirectionRight, Key.DirectionUp -> current + step
                            Key.DirectionLeft, Key.DirectionDown -> current - step
                            Key.MoveHome -> step
                            Key.MoveEnd -> max.toFloat()
                            Key.Backspace, Key.Delete -> if (allowClear) 0f else return@onKeyEvent false
                            else -> {
                                val d = (e.key.keyCode - Key.One.keyCode).toInt()
                                if (d in 0..8 && d + 1 <= max) d + 1f else return@onKeyEvent false
                            }
                        }
                        commit(if (next == 0f) 0f else next.coerceIn(step, max.toFloat()), false, nowMs())
                        true
                    },
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                for (i in 0 until max) key(i) {
                    val fill = (display - i).coerceIn(0f, 1f)
                    val order = if (sweep[1] > sweep[0]) i - floor(sweep[0]).toInt() else ceil(sweep[0]).toInt() - 1 - i
                    val p = pulse?.takeIf { it.value == current && current > 0f }
                    val popping = p != null && i < ceil(p.value).toInt() && (p.wave || i == ceil(p.value).toInt() - 1)
                    Box(Modifier.size(size.cell), contentAlignment = Alignment.Center) {
                        StarGlyph(
                            fill, (current - i).coerceIn(0f, 1f), max(0, order) * ArcMotion.Stagger.item,
                            soft = display > 0f && fill == 0f, rated = display > 0f, pressed = pressed == i,
                            popKey = if (popping) p!!.key else null, popDelay = if (p?.wave == true) i * ArcMotion.Stagger.item else 0,
                            glyph = size.glyph, reduced = reduced,
                        )
                    }
                }
            }
            if (showValue) {
                val style = ArcTheme.fonts.body(ArcTextSize.sm).copy(fontFeatureSettings = "tnum")
                val color by animateColorAsState(if (display == 0f) c.textMuted else c.textSecondary, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
                val steps = (1..(max / step).roundToInt()).map { it * step }
                val measurer = rememberTextMeasurer()
                val width = remember(style, max, step, words, emptyLabel) { (listOf(0f) + steps).maxOf { measurer.measure(textFor(it), style).size.width } }
                Box(Modifier.padding8().alpha(if (disabled) .5f else 1f).layout { m, cs ->
                    val p = m.measure(Constraints(maxWidth = Constraints.Infinity))
                    layout(max(width, p.width), p.height) { p.place(0, 0) }
                }) { RollingWords(textFor(display), direction, style, color, reduced) }
            }
        }
        if (description != null) RollingWords(description, direction, ArcTheme.fonts.body(ArcTextSize.xs).copy(fontFeatureSettings = "tnum"), c.textMuted, reduced)
    }
}

private fun Modifier.padding8() = this.then(Modifier.layout { m, cs ->
    val g = 8.dp.roundToPx()
    val p = m.measure(cs.copy(maxWidth = (cs.maxWidth - g).coerceAtLeast(0)))
    layout(p.width + g, p.height) { p.place(g, 0) }
})

/** Commit times on one monotonic clock, for the wave gap. */
private val Clock0 = kotlin.time.TimeSource.Monotonic.markNow()
private fun nowMs(): Long = Clock0.elapsedNow().inWholeMilliseconds

/** One star in three layers: the empty outline, a faint mark of the committed value, and the live fill that sweeps left to right. */
@Composable
private fun StarGlyph(fill: Float, kept: Float, delay: Int, soft: Boolean, rated: Boolean, pressed: Boolean, popKey: Int?, popDelay: Int, glyph: Dp, reduced: Boolean) {
    val c = ArcTheme.colors
    val fillA = remember { Animatable(fill) }
    val keptA = remember { Animatable(kept) }
    val pop = remember { Animatable(1f) }
    val lift = remember { Animatable(1f) }
    LaunchedEffect(fill) { if (reduced) fillA.snapTo(fill) else fillA.animateTo(fill, delayed(delay, ArcMotion.Spring.snappy.spec(.001f))) }
    LaunchedEffect(kept) { if (reduced) keptA.snapTo(kept) else keptA.animateTo(kept, ArcMotion.Spring.smooth.spec(.001f)) }
    val seen = remember { arrayOf(popKey) }
    LaunchedEffect(popKey) {
        if (popKey == null || seen[0] == popKey) return@LaunchedEffect
        seen[0] = popKey
        if (!reduced) pop.animateTo(1f, delayed(popDelay, ArcMotion.Spring.snappy.spec()), initialVelocity = POP_VELOCITY)
    }
    val liftTarget = if (pressed && !reduced) .86f else if (soft) .9f else 1f
    LaunchedEffect(liftTarget) { if (reduced) lift.snapTo(liftTarget) else lift.animateTo(liftTarget, ArcMotion.Spring.snappy.spec()) }
    val std = if (reduced) snap<Color>() else ArcMotion.tween(ArcMotion.Duration.standard)
    val baseFill by animateColorAsState(if (rated) c.border else c.border.copy(alpha = 0f), std)
    val baseStroke by animateColorAsState(if (rated) c.border else c.borderStrong, std)
    val keptColor = c.warning.copy(alpha = c.warning.alpha * .3f)
    val fillColor = c.warning
    val star = ArcIcon.Star.paths
    Canvas(Modifier.size(glyph).graphicsLayer { val s = lift.value * pop.value; scaleX = s; scaleY = s }) {
        val k = size.width / 24f
        val stroke = Stroke(1.75f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun layer(color: Color, fraction: Float) {
            if (fraction <= 0f || color.alpha <= 0f) return
            // clip-path: inset(0 (1 − f)·100% 0 0); the stroke may overhang the box on the left, as in CSS where clip-path is the border box.
            clipRect(left = -size.width, right = size.width * fraction.coerceAtMost(1f) + if (fraction >= 1f) size.width else 0f) {
                scale(k, k, pivot = Offset.Zero) { star.forEach { drawPath(it, color, style = Fill); drawPath(it, color, style = stroke) } }
            }
        }
        scale(k, k, pivot = Offset.Zero) {
            star.forEach { if (baseFill.alpha > 0f) drawPath(it, baseFill, style = Fill); drawPath(it, baseStroke, style = stroke) }
        }
        layer(keptColor, keptA.value)
        layer(fillColor, fillA.value)
    }
}

/** Changed words roll in the direction the value moved; unchanged words stay put. */
@Composable
private fun RollingWords(text: String, direction: Int, style: TextStyle, color: Color, reduced: Boolean) {
    val parts = Regex("""\s+|\S+""").findAll(text).map { it.value }.toList()
    val em = with(LocalDensity.current) { style.fontSize.toDp() }
    var slots by remember { mutableIntStateOf(parts.size) }
    if (parts.size > slots) slots = parts.size
    Row(Modifier.semantics { contentDescription = text }) {
        for (i in 0 until slots) {
            val w = parts.getOrNull(i)
            PopSwap(w?.let { "$i:$it" }) { k ->
                if (k != null) {
                    val m = if (reduced) Modifier else presence(
                        MotionFrame(alpha = 0f, y = em * (.3f * direction), blur = ArcMotion.Blur.soft.dp),
                        MotionFrame(alpha = 0f, y = em * (-.25f * direction), blur = ArcMotion.Blur.subtle.dp),
                        MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)),
                        MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)),
                    )
                    ArcText(k.substringAfter(':'), m, style = style, color = color, maxLines = 1)
                }
            }
        }
    }
}
