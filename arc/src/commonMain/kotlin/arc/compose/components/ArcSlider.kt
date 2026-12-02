package arc.compose.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.zIndex
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.ArcSpring
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.frameDelay
import arc.compose.motion.gradientMask
import arc.compose.motion.motionFrame
import arc.compose.motion.presence
import arc.compose.theme.ArcControlHeight
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sign

/** A tick on the track; with a [label] it is also printed under the track, and pressing it moves there. */
@Immutable
data class ArcSliderMark(val value: Float, val label: String? = null)

private val Thumb = 22.dp
private val TrackH = 6.dp
private const val STRETCH = 9f
private const val BUMP_PX = 150f
private const val SNAP_PX = 12f
private val ThumbSpring = ArcMotion.Spring.snappy
private val KickSpring = ArcMotion.Spring.morph

/** iOS style resistance: travel past a limit gives less and less, and never more than [limit] pixels. */
private fun rubber(distance: Float, limit: Float = STRETCH) = sign(distance) * (1 - 1 / (abs(distance) * .55f / limit + 1)) * limit

private fun decimalsOf(v: Float): Int {
    val s = v.toString().removeSuffix(".0")
    return if ('.' in s && !s.contains('E')) s.substringAfter('.').length else 0
}

/** `toLocaleString("en-US")` with fixed decimals: grouped thousands, no exponent. */
fun formatEnUs(v: Float, decimals: Int): String {
    var f = 1L; repeat(decimals) { f *= 10 }
    val n = round(abs(v.toDouble()) * f).toLong()
    val whole = (n / f).toString().reversed().chunked(3).joinToString(",").reversed()
    val frac = if (decimals > 0) "." + (n % f).toString().padStart(decimals, '0') else ""
    return (if (v < 0 && n != 0L) "-" else "") + whole + frac
}

/**
 * Port of registry/components/slider, one thumb. The thumb follows the pointer 1:1, rubber-bands past its limits and
 * settles on the step grid with the velocity of the release; pressing the track springs the thumb there. A bubble with
 * rolling digits rides the thumb while it is dragged or moved with keys.
 */
@Composable
fun ArcSlider(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    min: Float = 0f,
    max: Float = 100f,
    step: Float = 1f,
    largeStep: Float? = null,
    marks: List<ArcSliderMark> = emptyList(),
    format: ((Float) -> String)? = null,
    showValue: Boolean = true,
    start: (@Composable () -> Unit)? = null,
    end: (@Composable () -> Unit)? = null,
    disabled: Boolean = false,
    onValueCommit: (Float) -> Unit = {},
) = SliderCore(label, listOf(value), { onValueChange(it[0]) }, modifier, min, max, step, largeStep, marks, 0, format, showValue, start, end, disabled) { onValueCommit(it[0]) }

/** Port of registry/components/slider with a pair of thumbs. */
@Composable
fun ArcRangeSlider(
    label: String,
    value: Pair<Float, Float>,
    onValueChange: (Pair<Float, Float>) -> Unit,
    modifier: Modifier = Modifier,
    min: Float = 0f,
    max: Float = 100f,
    step: Float = 1f,
    largeStep: Float? = null,
    marks: List<ArcSliderMark> = emptyList(),
    minStepsBetweenThumbs: Int = 0,
    format: ((Float) -> String)? = null,
    showValue: Boolean = true,
    disabled: Boolean = false,
    onValueCommit: (Pair<Float, Float>) -> Unit = {},
) = SliderCore(label, listOf(value.first, value.second), { onValueChange(it[0] to it[1]) }, modifier, min, max, step, largeStep, marks, minStepsBetweenThumbs, format, showValue, null, null, disabled) { onValueCommit(it[0] to it[1]) }

private class ThumbMotion(val pos: Animatable<Float, AnimationVector1D>, val lag: Animatable<Float, AnimationVector1D>) {
    val shown get() = pos.value + lag.value
    var goal = Float.NaN
    var lagJob: Job? = null
    var posJob: Job? = null
}

@Composable
private fun SliderCore(
    label: String,
    values: List<Float>,
    onChange: (List<Float>) -> Unit,
    modifier: Modifier,
    min: Float, max: Float, stepIn: Float, largeStep: Float?,
    marks: List<ArcSliderMark>, minSteps: Int,
    format: ((Float) -> String)?, showValue: Boolean,
    start: (@Composable () -> Unit)?, end: (@Composable () -> Unit)?,
    disabled: Boolean, onCommit: (List<Float>) -> Unit,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val step = if (stepIn > 0f) stepIn else 1f
    val span = (max - min).takeIf { it != 0f } ?: 1f
    val isRange = values.size == 2
    val decimals = max(decimalsOf(step), decimalsOf(min))
    val fmt: (Float) -> String = format ?: { formatEnUs(it, decimals) }
    val gap = if (isRange) minSteps * step else 0f
    fun pct(v: Float) = (v - min) / span * 100f
    fun valueAt(p: Float) = min + p / 100f * span
    fun snap(v: Float): Float { val n = min + round((v - min) / step) * step; var f = 1f; repeat(decimals) { f *= 10f }; return round(n * f) / f }
    fun lowOf(i: Int, cur: List<Float>) = if (i == 1) cur[0] + gap else min
    fun highOf(i: Int, cur: List<Float>) = if (i == 0 && isRange) cur[1] - gap else max
    fun settle(i: Int, v: Float, cur: List<Float>) = snap(v.coerceIn(min, max)).coerceIn(lowOf(i, cur), highOf(i, cur))

    val thumbs = remember { List(2) { i -> ThumbMotion(Animatable(pct(values.getOrElse(i) { values[0] })), Animatable(0f)) } }
    val latest = remember { mutableStateOf(values) }
    val onChangeNow by rememberUpdatedState(onChange)
    val onCommitNow by rememberUpdatedState(onCommit)
    var dragging by remember { mutableStateOf<Int?>(null) }
    var keyFocus by remember { mutableStateOf<Int?>(null) }
    var linger by remember { mutableStateOf<Int?>(null) }
    var lingerGen by remember { mutableIntStateOf(0) }
    var lastActive by remember { mutableIntStateOf(if (isRange) 1 else 0) }
    var trackW by remember { mutableStateOf(1f) }
    val thumbPx = with(density) { Thumb.toPx() }
    val focus = remember { List(2) { FocusRequester() } }

    LaunchedEffect(lingerGen) { if (lingerGen > 0) { frameDelay(700); linger = null } }

    // Values that arrive from outside a drag (keys, props, a pressed mark) spring the thumb to their place.
    latest.value = values
    values.forEachIndexed { i, v ->
        key(i) {
            val t = thumbs[i]
            val target = pct(v)
            if (t.goal.isNaN()) t.goal = target
            LaunchedEffect(target, reduced) {
                if (dragging == i || t.goal == target) return@LaunchedEffect
                t.goal = target
                val from = t.shown
                t.lagJob?.cancel(); t.posJob?.cancel()
                t.lag.snapTo(0f); t.pos.snapTo(from)
                if (reduced) t.pos.snapTo(target) else t.pos.animateTo(target, ThumbSpring.spec(.002f))
            }
        }
    }

    fun commit(i: Int, next: Float) {
        val cur = latest.value
        if (cur[i] == next) return
        val updated = cur.mapIndexed { at, v -> if (at == i) next else v }
        latest.value = updated
        onChangeNow(updated)
    }
    fun nearest(at: Float, cur: List<Float>): Int {
        if (!isRange) return 0
        val lo = abs(at - pct(cur[0])); val hi = abs(at - pct(cur[1]))
        return if (lo == hi) (if (at < pct(cur[0])) 0 else 1) else if (lo < hi) 0 else 1
    }

    Column(
        modifier.fillMaxWidth().alpha(if (disabled) .5f else 1f),
    ) {
        val body = ArcTheme.fonts.body(ArcTextSize.sm)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            ArcText(label, Modifier.weight(1f, fill = false), style = body.copy(fontWeight = FontWeight.Medium), color = c.foreground)
            if (showValue) Row(Modifier.padding(start = ArcSpace.s4), verticalAlignment = Alignment.CenterVertically) {
                val em = with(density) { body.fontSize.toDp() }
                SliderNumber(values[0], fmt(values[0]), body, c.textSecondary)
                if (isRange) {
                    ArcText("–", Modifier.padding(horizontal = em * .3f), style = body, color = c.textMuted)
                    SliderNumber(values[1], fmt(values[1]), body, c.textSecondary)
                }
            }
        }
        val ticks = marks.filter { it.value > min && it.value < max }
        val labelled = marks.filter { it.label != null && it.value in min..max }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (start != null) Box(Modifier.padding(end = ArcSpace.s3)) { start() }
            Box(
                Modifier
                    .weight(1f)
                    .height(ArcControlHeight.md)
                    .onSizeChanged { trackW = (it.width - thumbPx).coerceAtLeast(1f) }
                    .then(if (disabled) Modifier else Modifier.pointerInput(isRange, min, max, step) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            val half = thumbPx / 2
                            fun atOf(x: Float) = (x - half) / trackW * 100f
                            val at0 = atOf(down.position.x)
                            val cur = latest.value
                            // A thumb's hit area reaches 11px past it.
                            val grabbed = (if (isRange) listOf(lastActive, 1 - lastActive) else listOf(0)).firstOrNull { i ->
                                abs(down.position.x - (half + thumbs[i].shown / 100f * trackW)) <= half + 11.dp.toPx() &&
                                    abs(down.position.y - size.height / 2f) <= half + 11.dp.toPx()
                            }
                            val index = grabbed ?: nearest(at0, cur)
                            val t = thumbs[index]
                            val from = t.shown
                            val grab = if (grabbed != null) at0 - from else 0f
                            t.posJob?.cancel(); t.lagJob?.cancel()
                            scope.launch { t.lag.snapTo(0f); t.pos.snapTo(from) }
                            dragging = index; lastActive = index; linger = null
                            focus[index].requestFocus()
                            keyFocus = null
                            var raw = at0 - grab
                            fun place(at: Float, press: Boolean) {
                                raw = at - grab
                                val curr = latest.value
                                val lo = pct(lowOf(index, curr)); val hi = pct(highOf(index, curr))
                                val edge = raw.coerceIn(lo, hi)
                                val placed = if (reduced) edge else edge + rubber((raw - edge) / 100f * trackW) / trackW * 100f
                                if (press && !reduced) {
                                    val p = t.pos.value
                                    scope.launch { t.pos.snapTo(placed); t.lag.snapTo(p - placed) }
                                    t.lagJob = scope.launch { t.lag.snapTo(p - placed); t.lag.animateTo(0f, ThumbSpring.spec(.002f)) }
                                } else scope.launch { t.pos.snapTo(placed) }
                                commit(index, settle(index, valueAt(raw), curr))
                            }
                            if (grabbed == null) place(at0, true)
                            var released = true
                            var lastPlaced = t.pos.value
                            val tracker2 = VelocityTracker()
                            tracker2.addPosition(down.uptimeMillis, Offset(lastPlaced / 100f * trackW, 0f))
                            var lastTime = down.uptimeMillis
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) { released = true; lastTime = ch.uptimeMillis; break }
                                if (ch.positionChange() != Offset.Zero) {
                                    ch.consume()
                                    place(atOf(ch.position.x), false)
                                    tracker2.addPosition(ch.uptimeMillis, Offset(t.pos.value / 100f * trackW, 0f))
                                    lastTime = ch.uptimeMillis
                                }
                            }
                            // Velocity from the last few frames in percent per second, plus whatever the catch-up spring carries.
                            val v = tracker2.calculateVelocity().x / trackW * 100f + t.lag.velocity
                            val stepPct = step / span * 100f
                            val carry = if (released && stepPct / 100f * trackW >= SNAP_PX) (v * .099f).coerceIn(-stepPct, stepPct) else 0f
                            val curr = latest.value
                            val next = settle(index, valueAt(raw + carry), curr)
                            val target = pct(next)
                            val fromNow = t.shown
                            t.lagJob?.cancel()
                            t.goal = target
                            t.posJob = scope.launch {
                                t.lag.snapTo(0f); t.pos.snapTo(fromNow)
                                if (reduced) t.pos.snapTo(target) else t.pos.animateTo(target, ThumbSpring.spec(.002f), initialVelocity = v)
                            }
                            commit(index, next)
                            dragging = null
                            linger = index; lingerGen++
                            onCommitNow(latest.value)
                        }
                    }),
            ) {
                // Track, ticks and the fill clipped between the thumbs on the same frame.
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = Thumb / 2)
                        .fillMaxWidth()
                        .height(TrackH)
                        .drawBehind {
                            val r = CornerRadius(size.height / 2)
                            drawRoundRect(c.controlTrack, cornerRadius = r)
                            val tickOff = c.foreground.copy(alpha = .3f)
                            val tickOn = c.controlGlyph.copy(alpha = c.controlGlyph.alpha * .6f)
                            val tr = 2.dp.toPx()
                            ticks.forEach { drawCircle(tickOff, tr, Offset(pct(it.value) / 100f * size.width, size.height / 2)) }
                            val from = if (isRange) thumbs[0].shown.coerceIn(0f, 100f) else 0f
                            val to = (if (isRange) thumbs[1] else thumbs[0]).shown.coerceIn(0f, 100f)
                            val l = from / 100f * size.width; val rr = to / 100f * size.width
                            if (rr > l) clipPath(Path().apply { addRoundRect(RoundRect(l, 0f, rr, size.height, CornerRadius(999f))) }) {
                                drawRoundRect(c.controlFill, cornerRadius = r)
                                ticks.forEach { drawCircle(tickOn, tr, Offset(pct(it.value) / 100f * size.width, size.height / 2)) }
                            }
                        },
                )
                values.indices.forEach { i ->
                    key(i) {
                        val t = thumbs[i]
                        val lifted = dragging == i
                        val scale = remember { Animatable(1f) }
                        LaunchedEffect(lifted, reduced) { if (reduced) scale.snapTo(if (lifted) 1.16f else 1f) else scale.animateTo(if (lifted) 1.16f else 1f, ThumbSpring.spec()) }
                        val bubble = dragging == i || keyFocus == i || linger == i
                        val text = fmt(values[i])
                        Box(
                            Modifier
                                .zIndex(if (lastActive == i) 2f else 1f)
                                .layout { m, cs ->
                                    val p = m.measure(Constraints.fixed(thumbPx.roundToInt(), thumbPx.roundToInt()))
                                    layout(cs.maxWidth, cs.maxHeight) {
                                        p.placeWithLayer(0, ((cs.maxHeight - p.height) / 2f).roundToInt()) {
                                            translationX = t.shown / 100f * trackW
                                        }
                                    }
                                }
                                .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
                                .boxShadow(ArcTheme.shadows.controlThumb, CircleShape)
                                .background(c.controlThumb, CircleShape)
                                .focusRequester(focus[i])
                                .onFocusChanged { if (!it.isFocused && keyFocus == i) keyFocus = null }
                                .focusable(!disabled)
                                .onKeyEvent { e ->
                                    if (e.type != KeyEventType.KeyDown || disabled) return@onKeyEvent false
                                    val cur = latest.value; val now = cur[i]
                                    val large = largeStep ?: max(step, snap(min + span / 10f) - min)
                                    val move = when (e.key) {
                                        Key.DirectionRight, Key.DirectionUp -> step; Key.DirectionLeft, Key.DirectionDown -> -step
                                        Key.PageUp -> large; Key.PageDown -> -large; else -> null
                                    }
                                    val wanted = when (e.key) {
                                        Key.MoveHome -> lowOf(i, cur); Key.MoveEnd -> highOf(i, cur)
                                        else -> move?.let { now + if (e.isShiftPressed && e.key != Key.PageUp && e.key != Key.PageDown) sign(it) * large else it } ?: return@onKeyEvent false
                                    }
                                    keyFocus = i; lastActive = i
                                    val next = settle(i, wanted, cur)
                                    if (next == now) {
                                        // At a limit the thumb strains toward the press and springs home, so the key still answers.
                                        val toward = sign(wanted - now)
                                        if (toward != 0f && !reduced) t.posJob = scope.launch { t.pos.animateTo(t.goal, KickSpring.spec(.002f), initialVelocity = toward * BUMP_PX / trackW * 100f) }
                                        return@onKeyEvent true
                                    }
                                    commit(i, next); onCommitNow(latest.value)
                                    true
                                }
                                .semantics {
                                    contentDescription = if (isRange) "$label, ${if (i == 0) "minimum" else "maximum"}" else label
                                    stateDescription = text
                                    progressBarRangeInfo = ProgressBarRangeInfo(values[i], lowOf(i, values)..highOf(i, values))
                                },
                        )
                        Bubble(bubble, values[i], text, { t.shown / 100f * trackW + thumbPx / 2 }, { trackW + thumbPx }, reduced, Modifier.zIndex(3f))
                    }
                }
            }
            if (end != null) Box(Modifier.padding(start = ArcSpace.s3)) { end() }
        }
        if (labelled.isNotEmpty()) MarkLabels(labelled, min, max, values, isRange, ::pct, disabled) { target ->
            val cur = latest.value
            val i = nearest(pct(target), cur)
            val next = settle(i, target, cur)
            lastActive = i
            if (next != cur[i]) { commit(i, next); onCommitNow(latest.value) }
        }
    }
}

@Composable
private fun MarkLabels(labelled: List<ArcSliderMark>, min: Float, max: Float, values: List<Float>, isRange: Boolean, pct: (Float) -> Float, disabled: Boolean, onPick: (Float) -> Unit) {
    val c = ArcTheme.colors
    val density = LocalDensity.current
    val style = ArcTheme.fonts.body(ArcTextSize.xs).copy(fontFeatureSettings = "tnum")
    val half = with(density) { (Thumb / 2).toPx() }
    Layout(
        content = {
            labelled.forEach { m ->
                val on = if (isRange) m.value >= values[0] && m.value <= values[1] else m.value <= values[0]
                val color by animateColorAsState(if (on) c.textSecondary else c.textMuted, ArcMotion.tween(ArcMotion.Duration.fast))
                ArcText(m.label!!, Modifier.clickable(enabled = !disabled, indication = null, interactionSource = null) { onPick(m.value) }, style = style, color = color, maxLines = 1)
            }
        },
        modifier = Modifier.layout { m, cs ->
            // margin-top: −4px pulls the labels up under the control.
            val p = m.measure(cs); val up = 4.dp.roundToPx()
            layout(p.width, p.height - up) { p.place(0, -up) }
        }.fillMaxWidth().height(20.dp),
    ) { ms, cs ->
        val w = cs.maxWidth - 2 * half
        val ps = ms.map { it.measure(Constraints()) }
        layout(cs.maxWidth, cs.maxHeight) {
            ps.forEachIndexed { i, p ->
                val mark = labelled[i]
                val x = half + pct(mark.value) / 100f * w
                val shift = when (mark.value) {
                    min -> max(-p.width / 2f, -half)
                    max -> min(-p.width / 2f, -p.width + half)
                    else -> -p.width / 2f
                }
                p.place((x + shift).roundToInt(), 0)
            }
        }
    }
}

/** The bubble centres on the thumb until it would pass the component's edge, then holds there. */
@Composable
private fun Bubble(show: Boolean, value: Float, text: String, centerX: () -> Float, width: () -> Float, reduced: Boolean, modifier: Modifier) {
    val c = ArcTheme.colors
    val state = remember { MutableTransitionState(show) }
    state.targetState = show
    val body = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium)
    Box(modifier.layout { m, cs ->
        val p = m.measure(Constraints())
        layout(cs.maxWidth, cs.maxHeight) {
            val half = (Thumb / 2).toPx()
            val x = (centerX() - p.width / 2f).coerceIn(0f, max(0f, width() - p.width))
            p.place(x.roundToInt(), (cs.maxHeight / 2f - half - 8.dp.toPx() - p.height).roundToInt())
        }
    }) {
        AnimatedVisibility(state, enter = EnterTransition.None, exit = ExitTransition.None) {
            val m = if (reduced) presence(
                MotionFrame(alpha = 0f), MotionFrame(alpha = 0f),
                MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)),
            ) else presence(
                MotionFrame(alpha = 0f, scale = .6f, y = 6.dp, blur = ArcMotion.Blur.subtle.dp),
                MotionFrame(alpha = 0f, scale = .8f, y = 4.dp, blur = ArcMotion.Blur.subtle.dp),
                MotionSpecs(ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.enter), ThumbSpring.spec(), ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.enter)),
                MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)),
                origin = TransformOrigin(.5f, 1f),
            )
            Box(
                m.defaultMinSize(minHeight = 28.dp)
                    .boxShadow(ArcTheme.shadows.raised, ArcRadius.pill)
                    .background(c.foreground, ArcRadius.pill)
                    .border(1.dp, mixOklab(c.background, c.foreground, .14f), ArcRadius.pill)
                    .padding(horizontal = ArcSpace.s3 + 1.dp),
                contentAlignment = Alignment.Center,
            ) { SliderNumber(value, text, body, c.background) }
        }
    }
}

private sealed class NumPart(val key: String) {
    class Digit(key: String, val digit: Int) : NumPart(key)
    class Text(key: String, val text: String) : NumPart(key)
}

/** Digits are keyed by place value and the text around them by side, so $950 → $1,000 opens a column and a comma. */
private fun partsOf(text: String): List<NumPart> {
    val first = text.indexOfFirst { it.isDigit() }
    val last = text.indexOfLast { it.isDigit() }
    var place = text.count { it.isDigit() }
    return text.mapIndexed { i, ch ->
        when {
            first < 0 || i < first -> NumPart.Text("p$i$ch", "$ch")
            i > last -> NumPart.Text("s${text.length - i}$ch", "$ch")
            ch.isDigit() -> NumPart.Digit("d${--place}", ch - '0')
            else -> NumPart.Text("g$place$ch", "$ch")
        }
    }
}

/** A formatted value whose digits roll the way it moved and whose width follows new columns on a spring. */
@Composable
private fun SliderNumber(value: Float, text: String, style: TextStyle, color: Color) {
    val reduced = ArcTheme.reducedMotion
    val tab = style.copy(fontFeatureSettings = "tnum")
    val em = with(LocalDensity.current) { style.fontSize.toDp() }
    val trail = remember { floatArrayOf(value, 1f) }
    if (trail[0] != value) { trail[1] = if (value > trail[0]) 1f else -1f; trail[0] = value }
    val direction = trail[1].toInt()
    val parts = partsOf(text)
    val known = remember { mutableStateOf(parts.map { it.key }) }
    val keys = parts.map { it.key }
    val order = (known.value.filter { it !in keys }.let { gone ->
        val r = keys.toMutableList(); known.value.forEachIndexed { i, k -> if (k in gone) r.add(min(i, r.size), k) }; r
    }).also { known.value = it }
    val last = remember { mutableMapOf<String, NumPart>() }
    parts.forEach { last[it.key] = it }
    Row(verticalAlignment = Alignment.CenterVertically) {
        for (k in order) key(k) {
            val part = last[k]
            val present = k in keys
            val st = remember { MutableTransitionState(!present) }
            st.targetState = present
            val morph = ArcMotion.Spring.morph
            if (part != null) AnimatedVisibility(
                st,
                enter = if (reduced) EnterTransition.None else expandHorizontally(morph.spec(IntSize(1, 1)), Alignment.CenterHorizontally, clip = false),
                exit = if (reduced) shrinkHorizontally(tween(0), clip = false) else shrinkHorizontally(ArcMotion.Spring.smooth.spec(IntSize(1, 1)), Alignment.CenterHorizontally, clip = false),
            ) {
                val dir = direction
                val m = if (reduced) presence(
                    MotionFrame(alpha = 0f), MotionFrame(alpha = 0f),
                    MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)), MotionSpecs.Instant,
                ) else presence(
                    MotionFrame(alpha = 0f, scale = .6f, y = em * (.3f * dir), blur = ArcMotion.Blur.soft.dp),
                    MotionFrame(alpha = 0f, scale = .6f, y = em * (-.3f * dir), blur = ArcMotion.Blur.subtle.dp),
                    MotionSpecs(morph.spec(), morph.spec(), ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)),
                    MotionSpecs(ArcMotion.tween(ArcMotion.Duration.instant), ArcMotion.Spring.smooth.spec(), ArcMotion.tween(ArcMotion.Duration.instant)),
                )
                when (part) {
                    is NumPart.Digit -> Wheel((last[k] as? NumPart.Digit)?.digit ?: part.digit, dir, tab, color, em, reduced, m)
                    is NumPart.Text -> ArcText(part.text, m, style = tab, color = color, maxLines = 1)
                }
            }
        }
    }
}

/** An odometer wheel: it turns the way the value moved, wraps 9 → 0, and retargets mid spin while a drag keeps it busy. */
@Composable
private fun Wheel(digit: Int, direction: Int, style: TextStyle, color: Color, em: Dp, reduced: Boolean, modifier: Modifier) {
    val position = remember { Animatable(digit.toFloat()) }
    val state = remember { intArrayOf(digit, digit) } // digit, target
    if (state[0] != digit) {
        state[1] += if (direction > 0) (digit - state[0] + 10) % 10 else -((state[0] - digit + 10) % 10)
        state[0] = digit
    }
    val target = state[1]
    LaunchedEffect(target) { if (reduced) position.snapTo(target.toFloat()) else position.animateTo(target.toFloat(), ThumbSpring.spec(.002f)) }
    val feather = em * .2f
    val fpx = with(LocalDensity.current) { feather.toPx() }
    Box(
        modifier
            .layout { m, cs ->
                val p = m.measure(cs); val f = feather.roundToPx()
                layout(p.width, p.height - 2 * f) { p.place(0, -f) }
            }
            .gradientMask { _, h -> Brush.verticalGradient(0f to Color.Transparent, (fpx * 1.5f / h) to Color.Black, (1f - fpx * 1.5f / h) to Color.Black, 1f to Color.Transparent) }
            .drawWithContent { clipRect { this@drawWithContent.drawContent() } }
            .padding(vertical = feather),
        contentAlignment = Alignment.Center,
    ) {
        ArcText("0", Modifier.alpha(0f), style = style, color = color, maxLines = 1)
        for (d in 0..9) {
            Box(Modifier.motionFrame({
                val cur = position.value
                val o = (((d - cur) % 10f) + 15f) % 10f - 5f
                val a = abs(o)
                if (a >= 1f) MotionFrame(alpha = 0f) else MotionFrame(
                    alpha = max(0f, 1f - a.pow(1.5f) * 1.1f), y = em * (o * 1.05f),
                    blur = if (a < .02f) 0.dp else (a * ArcMotion.Blur.soft * .75f).dp,
                )
            })) { ArcText("$d", style = style, color = color, maxLines = 1) }
        }
    }
}
