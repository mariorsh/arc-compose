package arc.compose.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker1D
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import arc.compose.color.animateCssColorAsState
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.ArcSpring
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.SpringValue
import arc.compose.motion.frameDelay
import arc.compose.motion.presence
import arc.compose.theme.ArcControlHeight
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sqrt

/** A detent on the track. A dragged thumb clicks into it; with a [label] it is printed under the track and pressing it moves there. */
@Immutable
data class ArcElasticSliderMark(val value: Float, val label: String? = null)

private val EThumb = 24.dp
private val ETrack = 8.dp
/** Pixels the track may stretch past a limit, the pixel reach of a detent, and the speed a key press at a limit hits the wall with. */
private const val E_STRETCH = 26f
private const val E_DETENT_PX = 7f
private const val E_BUMP_PX = 260f
private val EThumbSpring = ArcMotion.Spring.snappy
/** The stretch lets go with more life than anything else here: it is the one thing the user threw. */
private val SnapBack = ArcSpring.visual(.5f, .42f)

private fun eRubber(distance: Float, limit: Float = E_STRETCH) = sign(distance) * (1 - 1 / (abs(distance) * .55f / limit + 1)) * limit

private fun eDecimals(v: Float): Int {
    val s = v.toString().removeSuffix(".0")
    return if ('.' in s && !s.contains('E')) s.substringAfter('.').length else 0
}

private class ElasticDrag(val grab: Float, val touch: Boolean) {
    val samples = ArrayDeque<Pair<Long, Float>>()
    var detent: Float? = null
    var edge = 0f
}

/**
 * Port of registry/components/elastic-slider. A single value slider made of something that gives: the thumb swells under the
 * finger, the track stretches like rubber past either end and springs back with the release velocity, a value tag hangs off the
 * thumb and sways with its speed, and marks act as detents the thumb clicks into.
 */
@Composable
fun ArcElasticSlider(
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
    marks: List<ArcElasticSliderMark> = emptyList(),
    format: ((Float) -> String)? = null,
    showValue: Boolean = true,
    startIcon: (@Composable () -> Unit)? = null,
    endIcon: (@Composable () -> Unit)? = null,
    disabled: Boolean = false,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val stepV = if (step > 0f) step else 1f
    val span = (max - min).takeIf { it != 0f } ?: 1f
    val decimals = max(eDecimals(stepV), eDecimals(min))
    var internal by remember { mutableStateOf((defaultValue ?: min).coerceIn(min, max)) }
    val current = value?.coerceIn(min, max) ?: internal
    val fmt: (Float) -> String = format ?: { formatEnUs(it, decimals) }
    fun pct(v: Float) = (v - min) / span * 100f
    fun valueAt(p: Float) = min + p / 100f * span
    fun snap(v: Float): Float { val n = min + round((v - min) / stepV) * stepV; var f = 1f; repeat(decimals) { f *= 10f }; return (round(n * f) / f).coerceIn(min, max) }
    val markList = marks.filter { it.value in min..max }

    val latest = remember { floatArrayOf(current) }
    val goal = remember { floatArrayOf(pct(current)) }
    val drag = remember { arrayOfNulls<ElasticDrag>(1) }
    var railW by remember { mutableStateOf(1f) }
    var dragging by remember { mutableStateOf(false) }
    var keyed by remember { mutableStateOf(false) }
    var linger by remember { mutableStateOf(false) }
    var lingerGen by remember { mutableIntStateOf(0) }
    val onChangeNow by rememberUpdatedState(onValueChange)
    val onCommitNow by rememberUpdatedState(onValueCommit)
    val focus = remember { FocusRequester() }

    // The thumb is a committed position plus a catch-up offset, so it can glide into a detent or to a pressed spot while the
    // pointer keeps moving the position 1:1. `over` is the rubber-band stretch in pixels, signed by side.
    val pos = remember { SpringValue(pct(current)) }
    val lag = remember { SpringValue(0f) }
    val over = remember { SpringValue(0f) }
    val press = remember { SpringValue(0f) }
    fun shown() = pos.value + lag.value
    // The tag trails the thumb on a soft spring (stiffness 420, damping 30, mass .7), so it lags more the faster the thumb moves.
    val trailed = remember { TrailSpring(pct(current)) }
    LaunchedEffect(reduced) { trailed.run({ pos.value + lag.value }, reduced) }
    LaunchedEffect(lingerGen) { if (lingerGen > 0) { frameDelay(700); linger = false } }

    fun emit(next: Float) {
        if (latest[0] == next) return
        latest[0] = next
        if (value == null) internal = next
        onChangeNow?.invoke(next)
    }

    // Values from outside a drag (keys, props) spring the thumb to their place from wherever it is on screen.
    latest[0] = current
    val target = pct(current)
    LaunchedEffect(target) {
        if (drag[0] != null || goal[0] == target) return@LaunchedEffect
        goal[0] = target
        val from = shown()
        lag.jump(0f); pos.jump(from)
        if (reduced) pos.jump(target) else pos.animateTo(scope, target, EThumbSpring.spec(.002f))
    }

    val tickScale = remember { mutableMapOf<Float, Animatable<Float, *>>() }
    fun pulse(mark: Float, haptic: Boolean) {
        val a = tickScale[mark]
        if (a != null && !reduced) scope.launch {
            a.snapTo(1f)
            a.animateTo(2.1f, tween(170, easing = ArcMotion.Ease.enter))
            a.animateTo(1f, tween(170, easing = ArcMotion.Ease.enter))
        }
        if (haptic) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    fun glide(placed: Float) {
        val from = shown()
        pos.jump(placed)
        if (reduced) { lag.jump(0f); return }
        lag.jump(from - placed)
        lag.animateTo(scope, 0f, EThumbSpring.spec(.002f))
    }
    fun detentAt(percent: Float): Float? {
        var best: Float? = null; var gap = E_DETENT_PX + 1
        for (m in markList) { val d = abs((percent - pct(m.value)) / 100f * railW); if (d <= E_DETENT_PX && d < gap) { best = m.value; gap = d } }
        return best
    }
    val overTracker = remember { VelocityTracker1D(isDataDifferential = false) }
    fun follow(state: ElasticDrag, at: Float, time: Long, first: Boolean = false) {
        val raw = at - state.grab
        val edge = raw.coerceIn(0f, 100f)
        over.jump(if (reduced) 0f else eRubber((raw - edge) / 100f * railW))
        overTracker.addDataPoint(time, over.value)
        val detent = detentAt(edge)
        val placed = if (detent == null) edge else pct(detent)
        if (first || detent != state.detent) {
            if (detent != null && !first) pulse(detent, state.touch)
            glide(placed)
        } else pos.jump(placed)
        state.detent = detent
        state.edge = edge
        state.samples.addLast(time to placed)
        if (state.samples.size > 6) state.samples.removeFirst()
        emit(detent ?: snap(valueAt(edge)))
    }
    fun end(time: Long) {
        val state = drag[0] ?: return
        drag[0] = null
        val first = state.samples.firstOrNull(); val last = state.samples.lastOrNull()
        val elapsed = if (first != null && last != null) (last.first - first.first) / 1000f else 0f
        val v = (if (elapsed > .008f && time - last!!.first < 60) (last.second - first!!.second) / elapsed else 0f) + lag.velocity
        val overV = overTracker.calculateVelocity().takeIf { it.isFinite() } ?: 0f
        overTracker.resetTracking()
        val next = state.detent ?: snap(valueAt(state.edge))
        val from = shown(); val to = pct(next)
        lag.jump(0f); pos.jump(from)
        goal[0] = to
        if (reduced) { pos.jump(to); over.jump(0f); press.jump(0f) } else {
            pos.animateTo(scope, to, EThumbSpring.spec(.002f), initialVelocity = v)
            over.animateTo(scope, 0f, SnapBack.spec(.05f), initialVelocity = overV)
            press.animateTo(scope, 0f, EThumbSpring.spec())
        }
        emit(next)
        dragging = false
        linger = true; lingerGen++
        onCommitNow?.invoke(next)
    }

    val bubble = dragging || keyed || linger
    val text = fmt(current)
    val body = ArcTheme.fonts.body(ArcTextSize.sm)
    val thumbScale = remember { Animatable(1f) }
    LaunchedEffect(dragging, reduced) { if (reduced) thumbScale.snapTo(if (dragging) 1.28f else 1f) else thumbScale.animateTo(if (dragging) 1.28f else 1f, EThumbSpring.spec()) }
    val readoutAlpha by androidx.compose.animation.core.animateFloatAsState(if (bubble) 0f else 1f, if (reduced) tween(0) else ArcMotion.tween(ArcMotion.Duration.fast))
    val half = with(density) { (EThumb / 2).toPx() }

    Column(modifier.fillMaxWidth().alpha(if (disabled) .5f else 1f), verticalArrangement = Arrangement.spacedBy(ArcSpace.s2)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            ArcText(label, Modifier.weight(1f, fill = false).alignByBaseline(), style = body.copy(fontWeight = FontWeight.Medium), color = c.foreground)
            if (showValue) ArcText(text, Modifier.padding(start = ArcSpace.s4).alignByBaseline().alpha(readoutAlpha), style = body.copy(fontFeatureSettings = "tnum"), color = c.textSecondary, maxLines = 1)
        }
        Row(Modifier.fillMaxWidth()) {
            if (startIcon != null) Box(Modifier.height(ArcControlHeight.md).padding(end = ArcSpace.s3).graphicsLayer { translationX = min(0f, over.value) }, contentAlignment = Alignment.Center) {
                androidx.compose.runtime.CompositionLocalProvider(arc.compose.theme.LocalArcContentColor provides c.textMuted) { startIcon() }
            }
            Column(Modifier.weight(1f)) {
                val tickColors = markList.filter { it.value > min && it.value < max }.map { m ->
                    key(m.value) {
                        val pop = remember { Animatable(1f) }
                        tickScale[m.value] = pop
                        val col by animateCssColorAsState(
                            if (m.value <= current) c.controlGlyph.copy(alpha = c.controlGlyph.alpha * .6f) else mixOklab(c.foreground, Color.Transparent, .32f),
                            if (reduced) tween(0) else ArcMotion.tween(ArcMotion.Duration.fast),
                        )
                        Triple(m.value, col, pop)
                    }
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(ArcControlHeight.md)
                        .onSizeChanged { railW = (it.width - 2 * half).coerceAtLeast(1f) }
                        .then(if (disabled) Modifier else Modifier.pointerInput(min, max, stepV, markList) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                fun atOf(x: Float) = (x - half) / railW * 100f
                                val at = atOf(down.position.x)
                                val from = shown()
                                val thumbX = half + from / 100f * railW + over.value
                                val hit = half + 12.dp.toPx()
                                val grabbed = abs(down.position.x - thumbX) <= hit && abs(down.position.y - size.height / 2f) <= hit
                                lag.jump(0f); pos.jump(from)
                                overTracker.resetTracking()
                                val state = ElasticDrag(if (grabbed) at - from else 0f, down.type == PointerType.Touch)
                                drag[0] = state
                                dragging = true
                                linger = false
                                focus.requestFocus()
                                if (reduced) press.jump(1f) else press.animateTo(scope, 1f, EThumbSpring.spec())
                                // A grabbed thumb stays put under the finger; a pressed track pulls the thumb over on a spring.
                                follow(state, if (grabbed) from + state.grab else at, down.uptimeMillis, true)
                                var upTime = down.uptimeMillis
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                    upTime = ch.uptimeMillis
                                    if (!ch.pressed) break
                                    if (ch.positionChange() != Offset.Zero) { ch.consume(); follow(state, atOf(ch.position.x), ch.uptimeMillis) }
                                }
                                end(upTime)
                            }
                        })
                        .drawBehind {
                            trailed.poke(shown())
                            val l = half; val w = railW
                            val h = ETrack.toPx(); val top = size.height / 2 - h / 2
                            val o = over.value
                            // Stretch: the band grows away from its anchored end and thins as it does; a press thickens it a little.
                            val sx = 1 + abs(o) / w
                            val sy = (1 + press.value * .45f) * (1 - abs(o) / E_STRETCH * .32f)
                            val r = CornerRadius(h / 2)
                            scale(sx, sy, pivot = Offset(if (o < 0) l + w else l, size.height / 2)) {
                                drawRoundRect(c.controlTrack, Offset(l, top), androidx.compose.ui.geometry.Size(w, h), r)
                                val fillW = shown().coerceIn(0f, 100f) / 100f * w
                                if (fillW > 0f) clipPath(Path().apply { addRoundRect(RoundRect(l, top, l + fillW, top + h, CornerRadius(min(fillW, h) / 2))) }) {
                                    drawRoundRect(c.controlFill, Offset(l, top), androidx.compose.ui.geometry.Size(w, h), r)
                                }
                            }
                            val tr = 2.dp.toPx()
                            tickColors.forEach { (v, col, s) -> drawCircle(col, tr * s.value, Offset(l + pct(v) / 100f * w, size.height / 2)) }
                        },
                ) {
                    // The bubble rides the trailed position, centred on the thumb until it would pass the component's edge.
                    val state = remember { MutableTransitionState(bubble) }
                    state.targetState = bubble
                    Box(Modifier.layout { m, cs ->
                        val p = m.measure(Constraints())
                        layout(cs.maxWidth, cs.maxHeight) {
                            val at = (if (reduced) shown() else trailed.value.floatValue) / 100f * railW
                            val x = (at - p.width / 2f).coerceIn(-half, max(-half, railW + half - p.width)) + half + over.value
                            p.placeWithLayer(0, (cs.maxHeight / 2f - half - 10.dp.toPx() - p.height).roundToInt()) { translationX = x }
                        }
                    }.graphicsLayer {
                        val v = trailed.velocity.floatValue
                        rotationZ = if (reduced) 0f else (-v / 100f * railW * .009f).coerceIn(-11f, 11f)
                        transformOrigin = TransformOrigin(.5f, 1.3f)
                    }) {
                        Shown(state) {
                            val m = if (reduced) presence(
                                MotionFrame(alpha = 0f), MotionFrame(alpha = 0f),
                                MotionSpecs.all(tween(150)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)),
                            ) else presence(
                                MotionFrame(alpha = 0f, scale = .7f, y = 6.dp, blur = ArcMotion.Blur.subtle.dp),
                                MotionFrame(alpha = 0f, scale = .85f, y = 4.dp, blur = ArcMotion.Blur.subtle.dp),
                                MotionSpecs(ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.enter), EThumbSpring.spec(), ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.enter)),
                                MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant, ArcMotion.Ease.standard)),
                                origin = TransformOrigin(.5f, 1.3f),
                            )
                            Box(
                                m.defaultMinSize(minHeight = 28.dp)
                                    .boxShadow(ArcTheme.shadows.raised, ArcRadius.pill)
                                    .background(c.foreground, ArcRadius.pill)
                                    .padding(horizontal = ArcSpace.s3),
                                contentAlignment = Alignment.Center,
                            ) { ArcText(text, style = body.copy(fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"), color = c.background, maxLines = 1) }
                        }
                    }
                    val thumbPx = with(density) { EThumb.roundToPx() }
                    Box(
                        Modifier
                            .layout { m, cs ->
                                val p = m.measure(Constraints.fixed(thumbPx, thumbPx))
                                layout(cs.maxWidth, cs.maxHeight) {
                                    p.placeWithLayer(0, ((cs.maxHeight - p.height) / 2f).roundToInt()) { translationX = shown() / 100f * railW + over.value }
                                }
                            }
                            .graphicsLayer { scaleX = thumbScale.value; scaleY = thumbScale.value }
                            .boxShadow(ArcTheme.shadows.controlThumb, CircleShape)
                            .background(c.controlThumb, CircleShape)
                            .focusRequester(focus)
                            .onFocusChanged { if (!it.isFocused) keyed = false }
                            .focusable(!disabled)
                            .onKeyEvent { e ->
                                if (e.type != KeyEventType.KeyDown || disabled) return@onKeyEvent false
                                val now = latest[0]
                                val large = largeStep ?: max(stepV, snap(min + span / 10f) - min)
                                val move = when (e.key) {
                                    Key.DirectionRight, Key.DirectionUp -> stepV; Key.DirectionLeft, Key.DirectionDown -> -stepV
                                    Key.PageUp -> large; Key.PageDown -> -large; else -> null
                                }
                                val wanted = when (e.key) {
                                    Key.MoveHome -> min; Key.MoveEnd -> max
                                    else -> move?.let { now + if (e.isShiftPressed && e.key != Key.PageUp && e.key != Key.PageDown) sign(it) * large else it } ?: return@onKeyEvent false
                                }
                                keyed = true
                                val next = snap(wanted)
                                // At a limit the track still stretches toward the press and snaps back, so the key visibly lands on something.
                                if (next == now) {
                                    val toward = sign(wanted - now)
                                    if (toward != 0f && !reduced) over.animateTo(scope, 0f, SnapBack.spec(.05f), initialVelocity = toward * E_BUMP_PX)
                                    return@onKeyEvent true
                                }
                                emit(next)
                                if (markList.any { it.value == next }) pulse(next, false)
                                onCommitNow?.invoke(next)
                                true
                            }
                            .semantics {
                                contentDescription = label
                                stateDescription = text
                                progressBarRangeInfo = ProgressBarRangeInfo(current, min..max)
                            },
                    )
                }
                val labelled = markList.filter { it.label != null }
                if (labelled.isNotEmpty()) ElasticMarkLabels(labelled, min, max, current, ::pct, disabled) { v ->
                    if (v != latest[0]) { emit(v); pulse(v, false); onCommitNow?.invoke(v) }
                }
            }
            if (endIcon != null) Box(Modifier.height(ArcControlHeight.md).padding(start = ArcSpace.s3).graphicsLayer { translationX = max(0f, over.value) }, contentAlignment = Alignment.Center) {
                androidx.compose.runtime.CompositionLocalProvider(arc.compose.theme.LocalArcContentColor provides c.textMuted) { endIcon() }
            }
        }
    }
}

@Composable
private fun ElasticMarkLabels(labelled: List<ArcElasticSliderMark>, min: Float, max: Float, current: Float, pct: (Float) -> Float, disabled: Boolean, onPick: (Float) -> Unit) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val style = ArcTheme.fonts.body(ArcTextSize.xs).copy(fontFeatureSettings = "tnum")
    val half = with(LocalDensity.current) { (EThumb / 2).toPx() }
    Layout(
        content = {
            labelled.forEach { m ->
                key(m.value) {
                    val src = remember { MutableInteractionSource() }
                    val hovered by src.collectIsHoveredAsState()
                    val color by animateCssColorAsState(if (m.value == current || hovered) c.foreground else c.textMuted, if (reduced) tween(0) else ArcMotion.tween(ArcMotion.Duration.fast))
                    ArcText(
                        m.label!!,
                        Modifier.hoverable(src).pointerInput(disabled) { if (!disabled) detectTapNoFocus { onPick(m.value) } },
                        style = style, color = color, maxLines = 1,
                    )
                }
            }
        },
        modifier = Modifier.fillMaxWidth().height(20.dp),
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

private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.detectTapNoFocus(onTap: () -> Unit) {
    detectTapGestures(onTap = { onTap() })
}

@Composable
private fun Shown(state: MutableTransitionState<Boolean>, content: @Composable androidx.compose.animation.AnimatedVisibilityScope.() -> Unit) =
    AnimatedVisibility(state, enter = EnterTransition.None, exit = ExitTransition.None, content = content)

/** Motion's useSpring(source, { stiffness: 420, damping: 30, mass: .7 }): integrated per frame, keeping velocity as the source moves. */
private class TrailSpring(initial: Float) {
    val value = androidx.compose.runtime.mutableFloatStateOf(initial)
    val velocity = androidx.compose.runtime.mutableFloatStateOf(0f)
    private val wake = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)
    private var running = false

    /** Called from the draw pass, which re-runs whenever the thumb moves: wakes the loop when the tag is behind. */
    fun poke(target: Float) { if (!running && abs(target - value.floatValue) > .001f) wake.trySend(Unit) }

    suspend fun run(source: () -> Float, reduced: Boolean) {
        val k = 420f; val d = 30f; val m = .7f
        while (true) {
            wake.receive()
            running = true
            if (reduced) { value.floatValue = source(); velocity.floatValue = 0f; running = false; continue }
            var last = androidx.compose.runtime.withFrameNanos { it }
            var pending = source()
            while (true) {
                val now = androidx.compose.runtime.withFrameNanos { it }
                var dt = ((now - last) / 1e9f).coerceIn(0f, .064f)
                last = now
                // Motion restarts the follow animation on the frame after the source changes, so it chases last frame's target.
                val to = pending; pending = source()
                var x = value.floatValue; var v = velocity.floatValue
                while (dt > 0f) {
                    val h = min(dt, .001f)
                    v += (-k * (x - to) - d * v) / m * h
                    x += v * h
                    dt -= h
                }
                if (abs(x - to) < .01f && abs(v) < .1f && to == pending) { value.floatValue = to; velocity.floatValue = 0f; running = false; break }
                value.floatValue = x; velocity.floatValue = v
            }
        }
    }
}
