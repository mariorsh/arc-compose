package arc.compose.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.ArcSpring
import arc.compose.motion.gradientMask
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sign

/** Pixels the tape may be pulled past either end, and how far a tap may wander before it counts as a drag. */
private const val R_STRETCH = 44f
private const val TAP_SLOP = 4f
/** Flick momentum: a scroll-like throw that eases onto a tick. */
private const val POWER = .42f
private const val TIME_CONSTANT = 260f
private val GlideSpring = ArcMotion.Spring.snappy
private val HomeSpring = ArcSpring.visual(.5f, .1f)

private fun rRubber(distance: Float, limit: Float = R_STRETCH) = sign(distance) * (1 - 1 / (abs(distance) * .55f / limit + 1)) * limit
private fun rDecimals(v: Float): Int {
    val s = v.toString().removeSuffix(".0")
    return if ('.' in s && !s.contains('E')) s.substringAfter('.').length else 0
}

/**
 * Port of registry/components/ruler-slider. A precise value input shaped like a tape measure: a ruler of ticks slides under a
 * fixed needle. Drag it 1:1, flick it and it coasts with momentum onto a tick, pull it past either end and it rubber-bands back, or
 * tap a spot to glide it there. The readout rolls each digit as the tape passes.
 */
@Composable
fun ArcRulerSlider(
    label: String,
    modifier: Modifier = Modifier,
    value: Float? = null,
    defaultValue: Float? = null,
    onValueChange: ((Float) -> Unit)? = null,
    onValueCommit: ((Float) -> Unit)? = null,
    min: Float = 0f,
    max: Float = 100f,
    step: Float = 1f,
    largeStep: Float? = null,
    majorEvery: Int = 10,
    spacing: Float = 10f,
    format: ((Float) -> String)? = null,
    unit: String? = null,
    disabled: Boolean = false,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val stepV = if (step > 0f) step else 1f
    val decimals = max(rDecimals(stepV), rDecimals(min))
    val perUnit = spacing / stepV
    fun round(v: Float, d: Int): Float { var f = 1.0; repeat(d) { f *= 10 }; return (kotlin.math.round(v * f) / f).toFloat() }
    fun snap(v: Float) = round(min + round((v - min) / stepV) * stepV, decimals).coerceIn(min, max)
    var internal by remember { mutableStateOf(snap(defaultValue ?: min)) }
    val current = value?.let(::snap) ?: internal
    val fmt: (Float) -> String = format ?: { formatEnUs(it, decimals) }
    val large = largeStep ?: (stepV * majorEvery)
    val onChangeNow by rememberUpdatedState(onValueChange)
    val onCommitNow by rememberUpdatedState(onValueCommit)

    val latest = remember { floatArrayOf(current) }
    // `pos` is the value under the needle as a float; the tape is drawn from it, and whole ticks are committed as they pass.
    val pos = remember { mutableStateOf(current) }
    val velocity = remember { floatArrayOf(0f) }
    val flight = remember { arrayOfNulls<Job>(1) }
    val focus = remember { FocusRequester() }

    fun emit(next: Float) {
        if (latest[0] == next) return
        latest[0] = next
        if (value == null) internal = next
        onChangeNow?.invoke(next)
    }
    fun stop() { flight[0]?.cancel(); flight[0] = null; velocity[0] = 0f }
    fun fly(to: Float, spec: androidx.compose.animation.core.AnimationSpec<Float>, v: Float, coast: Boolean, done: (() -> Unit)? = null) {
        stop()
        flight[0] = scope.launch {
            animate(pos.value, to, v, spec) { x, vel -> pos.value = x; velocity[0] = vel; if (coast) emit(snap(x)) }
            velocity[0] = 0f
            done?.invoke()
        }
    }
    /** Lands the tape on a value. Keys and taps glide on a spring that keeps any speed already in the tape. */
    fun glideTo(next: Float, commit: Boolean = true) {
        val v = velocity[0]
        stop()
        emit(next)
        if (reduced) pos.value = next else fly(next, GlideSpring.spec(stepV / 200f), v, false)
        if (commit) onCommitNow?.invoke(next)
    }

    // A value from outside (a reset, a linked field) moves the tape there. Values this component emitted are already under the needle.
    LaunchedEffect(current) {
        if (current == latest[0]) return@LaunchedEffect
        latest[0] = current
        if (reduced) { stop(); pos.value = current } else fly(current, GlideSpring.spec(), 0f, false)
    }

    val body = ArcTheme.fonts.body(ArcTextSize.sm).copy(letterSpacing = (-.14).sp)
    Column(
        modifier.fillMaxWidth().alpha(if (disabled) .5f else 1f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ArcSpace.s1),
    ) {
        ArcText(label, style = body, color = c.textSecondary)
        val readout = ArcTheme.fonts.body(ArcTextSize.xxl, FontWeight.Medium).copy(letterSpacing = (-.14).sp, lineHeight = 1.1.em, fontFeatureSettings = "tnum")
        Row(Modifier.padding(bottom = ArcSpace.s3)) {
            RollingText(fmt(current), readout, reduced, Modifier.alignByBaseline())
            if (unit != null) ArcText(unit, Modifier.padding(start = with(density) { (ArcTextSize.xxl.toPx() * .3f).toDp() }).alignByBaseline(),
                style = ArcTheme.fonts.body(ArcTextSize.base).copy(letterSpacing = (-.14).sp, lineHeight = 1.1.em), color = c.textSecondary)
        }

        val measurer = rememberTextMeasurer()
        val tickStyle = ArcTheme.fonts.body(ArcTextSize.xs).copy(letterSpacing = (-.14).sp, fontFeatureSettings = "tnum", color = c.textMuted)
        val majorStep = stepV * majorEvery
        val labelDecimals = rDecimals(round(majorStep, decimals))
        val labelFmt: (Float) -> String = format ?: { formatEnUs(it, labelDecimals).let { s -> if ('.' in s) s.trimEnd('0').trimEnd('.') else s } }
        val majors = remember(min, max, majorStep, decimals) { List(floor((max - min) / majorStep + 1e-6f).toInt() + 1) { round(min + it * majorStep, decimals) } }
        val tick = mixOklab(c.foreground, Color.Transparent, .2f)
        val tickMajor = mixOklab(c.foreground, Color.Transparent, .48f)
        val shape = RoundedCornerShape(ArcRadius.control)
        Box(
            Modifier
                .fillMaxWidth()
                .height(72.dp)
                .border(1.dp, c.border, shape)
                .background(c.surface, shape)
                .clipToBounds()
                .focusRequester(focus)
                .focusable(!disabled)
                .semantics {
                    contentDescription = label
                    stateDescription = if (unit != null) "${fmt(current)} $unit" else fmt(current)
                    progressBarRangeInfo = ProgressBarRangeInfo(current, min..max)
                }
                .onKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown || disabled) return@onKeyEvent false
                    val now = latest[0]
                    val move = when (e.key) {
                        Key.DirectionRight, Key.DirectionUp -> stepV; Key.DirectionLeft, Key.DirectionDown -> -stepV
                        Key.PageUp -> large; Key.PageDown -> -large; else -> null
                    }
                    val wanted = when (e.key) {
                        Key.MoveHome -> min; Key.MoveEnd -> max
                        else -> move?.let { now + if (e.isShiftPressed && e.key != Key.PageUp && e.key != Key.PageDown) sign(it) * large else it } ?: return@onKeyEvent false
                    }
                    val next = snap(wanted)
                    if (next != now) glideTo(next)
                    true
                }
                .then(if (disabled) Modifier else Modifier.pointerInput(min, max, stepV, perUnit) {
                    // Horizontal trackpad scrolling moves the tape; vertical scrolling is left to the page.
                    awaitPointerEventScope {
                        var wheelGen = 0
                        while (true) {
                            val ev = awaitPointerEvent()
                            if (ev.type != PointerEventType.Scroll) continue
                            val d = ev.changes.first().scrollDelta
                            if (abs(d.x) <= abs(d.y)) continue
                            ev.changes.forEach { it.consume() }
                            stop()
                            val next = (pos.value + d.x * 40f / perUnit).coerceIn(min, max)
                            pos.value = next
                            emit(snap(next))
                            val gen = ++wheelGen
                            flight[0] = scope.launch { arc.compose.motion.frameDelay(120); if (gen == wheelGen) glideTo(snap(pos.value)) }
                        }
                    }
                })
                .then(if (disabled) Modifier else Modifier.pointerInput(min, max, stepV, perUnit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        focus.requestFocus()
                        // Grabbing a coasting tape catches it where it is, like a finger on a spinning wheel.
                        stop()
                        val from = pos.value
                        var moved = false
                        val samples = ArrayDeque<Pair<Long, Float>>().apply { addLast(down.uptimeMillis to from) }
                        var lastX = down.position.x
                        var upTime = down.uptimeMillis
                        var released = false
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            upTime = ch.uptimeMillis
                            lastX = ch.position.x
                            if (!ch.pressed) { released = true; break }
                            val dx = ch.position.x - down.position.x
                            if (!moved) { if (abs(dx) < TAP_SLOP * density.density) continue; moved = true }
                            ch.consume()
                            val raw = from - dx / density.density / perUnit
                            val edge = raw.coerceIn(min, max)
                            val placed = if (reduced) edge else edge + rRubber((raw - edge) * perUnit) / perUnit
                            pos.value = placed
                            samples.addLast(ch.uptimeMillis to placed)
                            if (samples.size > 6) samples.removeFirst()
                            emit(snap(edge))
                        }
                        if (!moved) {
                            // A tap glides the tape so the tapped tick comes to the needle.
                            if (released) glideTo(snap(pos.value + (lastX - size.width / 2f) / density.density / perUnit))
                            return@awaitEachGesture
                        }
                        val first = samples.first(); val last = samples.last()
                        val elapsed = (last.first - first.first) / 1000f
                        val v = if (released && elapsed > .008f && upTime - last.first < 60) (last.second - first.second) / elapsed else 0f
                        if (reduced) { val next = snap(pos.value); pos.value = next; emit(next); onCommitNow?.invoke(next); return@awaitEachGesture }
                        val release = pos.value
                        val done = { val next = snap(pos.value); emit(next); onCommitNow?.invoke(next) }
                        if (release < min || release > max) {
                            // Past an end the band pulls the tape home with the speed it was thrown at.
                            fly(release.coerceIn(min, max), HomeSpring.spec(), v, true) { done() }
                            return@awaitEachGesture
                        }
                        // Motion's inertia: an exponential ease onto the tick nearest where the throw would land.
                        stop()
                        val target = snap(release + POWER * v)
                        val amplitude = target - release
                        val rest = stepV / 200f
                        flight[0] = scope.launch {
                            if (amplitude == 0f) { done(); return@launch }
                            val t0 = withFrameNanos { it }
                            while (true) {
                                val t = (withFrameNanos { it } - t0) / 1e6f
                                val delta = -amplitude * exp(-t / TIME_CONSTANT)
                                if (abs(delta) <= rest) { pos.value = target; emit(snap(target)); break }
                                pos.value = target + delta
                                velocity[0] = -delta / TIME_CONSTANT * 1000f
                                emit(snap(pos.value))
                            }
                            velocity[0] = 0f
                            done()
                        }
                    }
                }),
        ) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .gradientMask { w, _ -> Brush.horizontalGradient(0f to Color.Transparent, .22f to Color.Black, .78f to Color.Black, 1f to Color.Transparent, startX = 0f, endX = w) },
            ) {
                val px = density.density
                val tapeLeft = size.width / 2f - .5f - (pos.value - min) * perUnit * px
                val tapeW = (max - min) * perUnit * px + px
                val sp = spacing * px
                val major = spacing * majorEvery * px
                fun layer(period: Float, h: Float, col: Color) {
                    if (period <= 0f) return
                    val i0 = max(0, floor((-tapeLeft) / period).toInt())
                    val i1 = min(floor((tapeW - px) / period).toInt(), ceil((size.width - tapeLeft) / period).toInt())
                    for (i in i0..i1) drawRect(col, Offset(tapeLeft + i * period, 0f), Size(px, h * px))
                }
                // Three repeating layers, as the web draws them: small ticks under half ticks under labelled ticks.
                layer(sp, 12f, tick)
                if (majorEvery % 2 == 0) layer(major / 2f, 20f, tick)
                layer(major, 28f, tickMajor)
                majors.forEachIndexed { i, m ->
                    val x = tapeLeft + i * major
                    if (x < -60 * px || x > size.width + 60 * px) return@forEachIndexed
                    val r = measurer.measure(labelFmt(m), tickStyle, constraints = Constraints())
                    drawText(r, topLeft = Offset(x - r.size.width / 2f, 36f * px))
                }
            }
            // The needle stays put; the tape moves under it.
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .layout { m, cs ->
                        val p = m.measure(Constraints.fixed(2.dp.roundToPx(), 36.dp.roundToPx()))
                        layout(p.width, p.height) { p.place(0, 0) }
                    }
                    .background(c.accent, RoundedCornerShape(bottomStart = 999.dp, bottomEnd = 999.dp)),
            )
        }
    }
}

/**
 * Digits keyed by place value from the right, so a column keeps its identity as the number grows and each one rolls on its own: a
 * strip of 0–9 that slides to its digit on a 240ms transition, retargeting mid flight. A column that appears or leaves opens or closes
 * its width on the morph spring, so the centred readout never jumps a digit in one frame.
 */
@Composable
private fun RollingText(text: String, style: TextStyle, reduced: Boolean, modifier: Modifier) {
    data class Part(val key: String, val char: Char)
    var place = text.count { it.isDigit() }
    var run = 0
    val parts = text.map { ch ->
        if (ch.isDigit()) { run = 0; Part("d${--place}", ch) } else Part("s$place-${run++}", ch)
    }
    val keys = parts.map { it.key }
    val known = remember { mutableStateOf(keys) }
    val order = known.value.filter { it !in keys }.let { gone ->
        val r = keys.toMutableList(); known.value.forEachIndexed { i, k -> if (k in gone) r.add(min(i, r.size), k) }; r
    }
    val last = remember { mutableMapOf<String, Char>() }
    parts.forEach { last[it.key] = it.char }
    val first = remember { booleanArrayOf(true) }
    val initial = first[0]
    first[0] = false
    Row(modifier) {
        for (k in order) key(k) {
            val present = k in keys
            val ch = last[k] ?: ' '
            val shown = remember { Animatable(if (initial || reduced) 1f else 0f) }
            LaunchedEffect(present) {
                val to = if (present) 1f else 0f
                if (reduced) shown.snapTo(to) else shown.animateTo(to, ArcMotion.Spring.morph.spec())
                if (!present) { known.value = known.value - k; last.remove(k) }
            }
            val lh = with(LocalDensity.current) { (style.fontSize.toPx() * 1.1f) }
            val cell = Modifier.layout { m, cs ->
                val p = m.measure(Constraints())
                val w = (p.width * shown.value.coerceAtLeast(0f)).roundToInt()
                layout(w, p.height, alignmentLines = mapOf(androidx.compose.ui.layout.FirstBaseline to (p[androidx.compose.ui.layout.FirstBaseline]))) { p.place(0, 0) }
            }.clipToBounds().alpha(shown.value.coerceIn(0f, 1f))
            if (ch.isDigit()) {
                val d = ch - '0'
                val roll = remember { Animatable(d.toFloat()) }
                LaunchedEffect(d) { if (reduced) roll.snapTo(d.toFloat()) else roll.animateTo(d.toFloat(), tween(ArcMotion.Duration.standard, easing = ArcMotion.Ease.standard)) }
                androidx.compose.ui.layout.Layout(
                    content = {
                        ArcText("0", Modifier.alpha(0f), style = style, maxLines = 1)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) { for (n in 0..9) ArcText("$n", style = style, maxLines = 1) }
                    },
                    modifier = cell.gradientMask { _, h -> Brush.verticalGradient(0f to Color.Transparent, .1f to Color.Black, .9f to Color.Black, 1f to Color.Transparent, startY = 0f, endY = h) },
                ) { ms, _ ->
                    val sizer = ms[0].measure(Constraints())
                    val strip = ms[1].measure(Constraints.fixedWidth(sizer.width))
                    layout(sizer.width, sizer.height, mapOf(androidx.compose.ui.layout.FirstBaseline to sizer[androidx.compose.ui.layout.FirstBaseline])) {
                        sizer.place(0, 0)
                        strip.placeWithLayer(0, 0) { translationY = -roll.value * lh }
                    }
                }
            } else ArcText("$ch", cell, style = style, maxLines = 1)
        }
    }
}
