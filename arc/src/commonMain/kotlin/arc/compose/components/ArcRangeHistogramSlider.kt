package arc.compose.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.SpringValue
import arc.compose.theme.ArcControlHeight
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sign

private val HThumb = 22.dp
private val HTrack = 4.dp
private val HChart = 76.dp
/** Pixels of rubber-band travel past a limit, pixel reach of a bar edge on release, and the speed a key press at a limit strains with. */
private const val H_STRETCH = 10f
private const val BIN_SNAP_PX = 9f
private const val H_BUMP_PX = 150f
private val HThumbSpring = ArcMotion.Spring.snappy
private val HKickSpring = ArcMotion.Spring.morph

private fun hRubber(distance: Float, limit: Float = H_STRETCH) = sign(distance) * (1 - 1 / (abs(distance) * .55f / limit + 1)) * limit
private fun hDecimals(v: Float): Int {
    val s = v.toString().removeSuffix(".0")
    return if ('.' in s && !s.contains('E')) s.substringAfter('.').length else 0
}

/** Counts values into equal bars between [min] and [max]. The last bar keeps [max] itself. */
fun histogram(data: List<Float>, min: Float, max: Float, bins: Int): IntArray {
    val counts = IntArray(bins)
    val width = ((max - min) / bins).takeIf { it != 0f } ?: 1f
    for (item in data) if (item in min..max) counts[min(bins - 1, floor((item - min) / width).toInt())]++
    return counts
}

private class HDrag(var index: Int?, val x: Float) {
    var grab = 0f
    var raw = 0f
    val samples = ArrayDeque<Pair<Long, Float>>()
}

/**
 * Port of registry/components/range-histogram-slider. A two thumb range over a histogram of the data it filters. Bars inside the
 * range light up, cut exactly at each thumb on the frame it moves; the thumbs follow the pointer 1:1, never cross, rubber-band at
 * the ends, and settle on bar edges with the release velocity. A press anywhere on the histogram or track springs the nearest thumb there.
 */
@Composable
fun ArcRangeHistogramSlider(
    label: String,
    data: List<Float>,
    modifier: Modifier = Modifier,
    value: Pair<Float, Float>? = null,
    defaultValue: Pair<Float, Float>? = null,
    onValueChange: ((Pair<Float, Float>) -> Unit)? = null,
    onValueCommit: ((Pair<Float, Float>) -> Unit)? = null,
    min: Float? = null,
    max: Float? = null,
    step: Float = 1f,
    bins: Int = 32,
    snapToBins: Boolean = true,
    minStepsBetweenThumbs: Int = 1,
    format: ((Float) -> String)? = null,
    thumbLabels: Pair<String, String>? = null,
    disabled: Boolean = false,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val stepV = if (step > 0f) step else 1f
    val lo = min ?: floor(min(data.minOrNull() ?: 0f, 0f))
    val hi = max ?: ceil(max(data.maxOrNull() ?: (lo + stepV), lo + stepV))
    val span = (hi - lo).takeIf { it != 0f } ?: 1f
    val decimals = max(hDecimals(stepV), hDecimals(lo))
    val gap = minStepsBetweenThumbs * stepV
    var internal by remember { mutableStateOf(defaultValue ?: (lo to hi)) }
    val values = value ?: internal
    val fmt: (Float) -> String = format ?: { formatEnUs(it, decimals) }
    val counts = remember(data, lo, hi, bins) { histogram(data, lo, hi, bins) }
    val tallest = max(1, counts.maxOrNull() ?: 1)
    val binSpan = span / bins

    fun pct(v: Float) = (v - lo) / span * 100f
    fun valueAt(p: Float) = lo + p / 100f * span
    fun snap(v: Float): Float { val n = lo + round((v - lo) / stepV) * stepV; var f = 1f; repeat(decimals) { f *= 10f }; return round(n * f) / f }
    fun get(cur: Pair<Float, Float>, i: Int) = if (i == 0) cur.first else cur.second
    fun lowOf(i: Int, cur: Pair<Float, Float>) = if (i == 1) cur.first + gap else lo
    fun highOf(i: Int, cur: Pair<Float, Float>) = if (i == 0) cur.second - gap else hi
    fun settle(i: Int, v: Float, cur: Pair<Float, Float>) = snap(v.coerceIn(lo, hi)).coerceIn(lowOf(i, cur), highOf(i, cur))

    val latest = remember { mutableStateOf(values) }
    latest.value = values
    val goal = remember { floatArrayOf(pct(values.first), pct(values.second)) }
    val drag = remember { arrayOfNulls<HDrag>(1) }
    var dragging by remember { mutableStateOf<Int?>(null) }
    var lastActive by remember { mutableStateOf(1) }
    var trackW by remember { mutableStateOf(1f) }
    val pos = remember { listOf(SpringValue(pct(values.first)), SpringValue(pct(values.second))) }
    val lag = remember { listOf(SpringValue(0f), SpringValue(0f)) }
    fun shown(i: Int) = pos[i].value + lag[i].value
    val onChangeNow by rememberUpdatedState(onValueChange)
    val onCommitNow by rememberUpdatedState(onValueCommit)
    val focus = remember { listOf(FocusRequester(), FocusRequester()) }

    // Values from outside a drag spring the thumbs to their place.
    for (i in 0..1) key(i) {
        val target = pct(get(values, i))
        LaunchedEffect(target) {
            if (drag[0]?.index == i || goal[i] == target) return@LaunchedEffect
            goal[i] = target
            val from = shown(i)
            lag[i].jump(0f); pos[i].jump(from)
            if (reduced) pos[i].jump(target) else pos[i].animateTo(scope, target, HThumbSpring.spec(.002f))
        }
    }

    fun commit(i: Int, next: Float) {
        val cur = latest.value
        if (get(cur, i) == next) return
        val updated = if (i == 0) next to cur.second else cur.first to next
        latest.value = updated
        if (value == null) internal = updated
        onChangeNow?.invoke(updated)
    }
    fun nearest(at: Float, cur: Pair<Float, Float>): Int {
        val l = abs(at - pct(cur.first)); val h = abs(at - pct(cur.second))
        return if (l == h) (if (at < pct(cur.first)) 0 else 1) else if (l < h) 0 else 1
    }
    fun follow(state: HDrag, at: Float, time: Long, press: Boolean = false) {
        val i = state.index ?: return
        val cur = latest.value
        val raw = at - state.grab
        val edge = raw.coerceIn(pct(lowOf(i, cur)), pct(highOf(i, cur)))
        val placed = if (reduced) edge else edge + hRubber((raw - edge) / 100f * trackW) / trackW * 100f
        if (press && !reduced) {
            val from = pos[i].value
            pos[i].jump(placed)
            lag[i].jump(from - placed)
            lag[i].animateTo(scope, 0f, HThumbSpring.spec(.002f))
        } else pos[i].jump(placed)
        state.raw = raw
        state.samples.addLast(time to placed)
        if (state.samples.size > 6) state.samples.removeFirst()
        commit(i, settle(i, valueAt(raw), cur))
    }
    fun begin(state: HDrag, i: Int, at: Float, press: Boolean, time: Long) {
        val from = shown(i)
        state.index = i
        state.grab = if (press) 0f else at - from
        lag[i].jump(0f); pos[i].jump(from)
        dragging = i; lastActive = i
        focus[i].requestFocus()
        if (press) follow(state, at, time, true)
        state.samples.clear()
        state.samples.addLast(time to pos[i].value)
    }
    fun end(time: Long, released: Boolean) {
        val state = drag[0] ?: return
        drag[0] = null
        val i = state.index ?: return
        val cur = latest.value
        val first = state.samples.firstOrNull(); val last = state.samples.lastOrNull()
        val elapsed = if (first != null && last != null) (last.first - first.first) / 1000f else 0f
        val v = (if (elapsed > .008f && time - last!!.first < 60) (last.second - first!!.second) / elapsed else 0f) + lag[i].velocity
        // Momentum may carry the thumb at most one bar further; then a nearby bar edge claims it, so the range lines up with the data.
        val binPct = 100f / bins
        val landing = (state.raw + if (released) (v * .099f).coerceIn(-binPct, binPct) else 0f).coerceIn(0f, 100f)
        var target = valueAt(landing)
        if (snapToBins) {
            val edgeValue = lo + round((target - lo) / binSpan) * binSpan
            if (abs(pct(edgeValue) - landing) / 100f * trackW <= BIN_SNAP_PX) target = edgeValue
        }
        val next = settle(i, target, cur)
        val from = shown(i); val goalPct = pct(next)
        lag[i].jump(0f); pos[i].jump(from)
        goal[i] = goalPct
        if (reduced) pos[i].jump(goalPct) else pos[i].animateTo(scope, goalPct, HThumbSpring.spec(.002f), initialVelocity = v)
        commit(i, next)
        dragging = null
        onCommitNow?.invoke(latest.value)
    }

    val half = with(density) { (HThumb / 2).toPx() }
    val barOff = mixOklab(c.foreground, Color.Transparent, .11f)
    val body = ArcTheme.fonts.body(ArcTextSize.sm)
    val names = thumbLabels ?: ("$label, minimum" to "$label, maximum")

    Column(modifier.fillMaxWidth().alpha(if (disabled) .5f else 1f), verticalArrangement = Arrangement.spacedBy(ArcSpace.s3)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            ArcText(label, Modifier.weight(1f, fill = false).alignByBaseline(), style = body.copy(fontWeight = FontWeight.Medium), color = c.foreground)
            val tab = body.copy(fontFeatureSettings = "tnum")
            val em = with(density) { (body.fontSize.toPx() * .3f).toDp() }
            Row(Modifier.padding(start = ArcSpace.s4).alignByBaseline(), horizontalArrangement = Arrangement.spacedBy(em)) {
                ArcText(fmt(values.first), Modifier.alignByBaseline(), style = tab, color = c.textSecondary, maxLines = 1)
                ArcText("–", Modifier.alignByBaseline(), style = tab, color = c.textMuted, maxLines = 1)
                ArcText(fmt(values.second), Modifier.alignByBaseline(), style = tab, color = c.textSecondary, maxLines = 1)
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .onSizeChanged { trackW = (it.width - 2 * half).coerceAtLeast(1f) }
                .then(if (disabled) Modifier else Modifier.pointerInput(lo, hi, stepV, bins, gap) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        fun atOf(x: Float) = (x - half) / trackW * 100f
                        val at = atOf(down.position.x)
                        val cur = latest.value
                        val rowTop = size.height - ArcControlHeight.sm.toPx()
                        val hit = half + 11.dp.toPx()
                        val grabbed = listOf(lastActive, 1 - lastActive).firstOrNull { i ->
                            abs(down.position.x - (half + shown(i) / 100f * trackW)) <= hit && abs(down.position.y - (rowTop + ArcControlHeight.sm.toPx() / 2)) <= hit
                        }
                        val state = HDrag(null, down.position.x)
                        drag[0] = state
                        // Stacked thumbs wait for the first movement to decide which one the pointer means.
                        if (grabbed != null && cur.second - cur.first <= gap) focus[grabbed].requestFocus()
                        else begin(state, grabbed ?: nearest(at, cur), at, grabbed == null, down.uptimeMillis)
                        var upTime = down.uptimeMillis
                        var released = false
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            upTime = ch.uptimeMillis
                            if (!ch.pressed) { released = true; break }
                            if (ch.positionChange() == Offset.Zero) continue
                            ch.consume()
                            val now = atOf(ch.position.x)
                            if (state.index == null) {
                                val dx = ch.position.x - state.x
                                if (abs(dx) < 2.dp.toPx()) continue
                                begin(state, if (dx < 0) 0 else 1, now - dx / trackW * 100f, false, ch.uptimeMillis)
                            }
                            follow(state, now, ch.uptimeMillis)
                        }
                        end(upTime, released)
                        drag[0] = null
                    }
                }),
        ) {
            // The lit copy is revealed between the thumbs, so a bar a thumb stops in is cut exactly there.
            Box(Modifier.fillMaxWidth().height(HChart).padding(horizontal = HThumb / 2).drawBehind {
                val g = 2.dp.toPx()
                val bw = (size.width - g * (bins - 1)) / bins
                val rTop = CornerRadius(3.dp.toPx()); val rBottom = CornerRadius(1.dp.toPx())
                fun DrawScope.bars(color: Color) {
                    counts.forEachIndexed { i, n ->
                        if (n == 0) return@forEachIndexed
                        val h = max(.04f, n.toFloat() / tallest) * size.height
                        val x = i * (bw + g)
                        drawPath(Path().apply { addRoundRect(RoundRect(x, size.height - h, x + bw, size.height, rTop, rTop, rBottom, rBottom)) }, color)
                    }
                }
                bars(barOff)
                val l = shown(0).coerceIn(0f, 100f) / 100f * size.width
                val r = shown(1).coerceIn(0f, 100f) / 100f * size.width
                if (r > l) clipRect(l, 0f, r, size.height) { bars(c.controlFill) }
            })
            Box(Modifier.fillMaxWidth().height(ArcControlHeight.sm).drawBehind {
                val h = HTrack.toPx(); val top = size.height / 2 - h / 2
                val w = size.width - 2 * half
                val r = CornerRadius(h / 2)
                drawRoundRect(c.controlTrack, Offset(half, top), Size(w, h), r)
                val l = shown(0).coerceIn(0f, 100f) / 100f * w
                val rr = shown(1).coerceIn(0f, 100f) / 100f * w
                if (rr > l) clipRect(half + l, 0f, half + rr, size.height) { drawRoundRect(c.controlFill, Offset(half, top), Size(w, h), r) }
            }) {
                for (i in 0..1) key(i) {
                    val lifted = dragging == i
                    val scale = remember { Animatable(1f) }
                    LaunchedEffect(lifted, reduced) { if (reduced) scale.snapTo(if (lifted) 1.18f else 1f) else scale.animateTo(if (lifted) 1.18f else 1f, HThumbSpring.spec()) }
                    val guideAlpha by animateFloatAsState(if (lifted) 1f else 0f, if (reduced) tween(0) else ArcMotion.tween(ArcMotion.Duration.fast))
                    val guideScale by animateFloatAsState(if (lifted || reduced) 1f else .6f, if (reduced) tween(0) else tween(ArcMotion.Duration.standard, easing = ArcMotion.Ease.enter))
                    val v = get(values, i)
                    val thumbPx = with(density) { HThumb.roundToPx() }
                    Box(Modifier.zIndex(if (lastActive == i) 2f else 1f).layout { m, cs ->
                        val p = m.measure(Constraints())
                        layout(cs.maxWidth, cs.maxHeight) { p.placeWithLayer(0, 0) { translationX = shown(i) / 100f * trackW } }
                    }) {
                        // While a thumb is held, a hairline rises from it through the chart to show exactly where the range cuts.
                        val guideH = HChart + ArcControlHeight.sm / 2 + 2.dp
                        Box(
                            Modifier
                                .layout { m, _ ->
                                    val p = m.measure(Constraints.fixed(1.dp.roundToPx(), guideH.roundToPx()))
                                    layout(0, 0) { p.place((half - p.width / 2f).roundToInt(), (ArcControlHeight.sm / 2).roundToPx() - p.height) }
                                }
                                .graphicsLayer { alpha = guideAlpha; scaleY = guideScale; transformOrigin = TransformOrigin(.5f, 1f) }
                                .background(mixOklab(c.foreground, Color.Transparent, .4f)),
                        )
                        Box(
                            Modifier
                                .layout { m, _ ->
                                    val p = m.measure(Constraints.fixed(thumbPx, thumbPx))
                                    layout(thumbPx, ArcControlHeight.sm.roundToPx()) { p.place(0, ((ArcControlHeight.sm.roundToPx() - thumbPx) / 2f).roundToInt()) }
                                }
                                .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
                                .boxShadow(ArcTheme.shadows.controlThumb, CircleShape)
                                .background(c.controlThumb, CircleShape)
                                .focusRequester(focus[i])
                                .focusable(!disabled)
                                .onKeyEvent { e ->
                                    if (e.type != KeyEventType.KeyDown || disabled) return@onKeyEvent false
                                    val cur = latest.value; val now = get(cur, i)
                                    // A large move goes to the next bar edge in that direction, so keys walk the histogram bar by bar.
                                    fun edgeFrom(dir: Int): Float { val at = (now - lo) / binSpan; val n = if (dir > 0) floor(at + 1e-4f) + 1 else ceil(at - 1e-4f) - 1; return lo + n * binSpan }
                                    val move = when (e.key) {
                                        Key.DirectionRight, Key.DirectionUp -> 1; Key.DirectionLeft, Key.DirectionDown -> -1
                                        Key.PageUp -> 2; Key.PageDown -> -2; else -> null
                                    }
                                    val wanted = when (e.key) {
                                        Key.MoveHome -> lowOf(i, cur); Key.MoveEnd -> highOf(i, cur)
                                        else -> move?.let { val d = sign(it.toFloat()).toInt(); if (abs(it) == 2 || e.isShiftPressed) edgeFrom(d) else now + d * stepV } ?: return@onKeyEvent false
                                    }
                                    lastActive = i
                                    val next = settle(i, wanted, cur)
                                    if (next == now) {
                                        val toward = sign(wanted - now)
                                        if (toward != 0f && !reduced) pos[i].animateTo(scope, goal[i], HKickSpring.spec(.002f), initialVelocity = toward * H_BUMP_PX / trackW * 100f)
                                        return@onKeyEvent true
                                    }
                                    commit(i, next); onCommitNow?.invoke(latest.value)
                                    true
                                }
                                .semantics {
                                    contentDescription = if (i == 0) names.first else names.second
                                    stateDescription = fmt(v)
                                    progressBarRangeInfo = ProgressBarRangeInfo(v, lowOf(i, values)..highOf(i, values))
                                },
                        )
                    }
                }
            }
        }
    }
}
