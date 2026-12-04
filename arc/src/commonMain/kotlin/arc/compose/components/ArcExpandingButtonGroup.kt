package arc.compose.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import arc.compose.color.animateCssColorAsState
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.LocalArcReducedMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.SpringValue
import arc.compose.motion.motionFrame
import arc.compose.overlay.DismissOnOutsidePress
import arc.compose.overlay.LocalOverlayHost
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max

enum class ArcExpandingButtonGroupTone { Neutral, Danger }

/** Geometry per size. The icon keeps the same left inset collapsed and expanded, so it never moves while the label is revealed. */
enum class ArcExpandingButtonGroupSize(val height: Dp, val icon: Dp, val start: Dp, val gap: Dp, val end: Dp, val text: TextUnit) {
    Sm(28.dp, 14.dp, 7.dp, 5.dp, 11.dp, ArcTextSize.xs),
    Md(36.dp, 16.dp, 10.dp, 7.dp, 14.dp, ArcTextSize.sm),
}

/**
 * One action. [onSelect] runs it: return false to skip the confirmation; while it suspends, the button is busy.
 * [doneLabel] is the past-tense word shown in place afterwards, with the icon drawn as a check.
 */
@Immutable
data class ArcExpandingButtonGroupItem(
    val id: String,
    val label: String,
    val icon: ArcIcon,
    val onSelect: (suspend () -> Boolean?)? = null,
    val doneLabel: String? = null,
    val tone: ArcExpandingButtonGroupTone = ArcExpandingButtonGroupTone.Neutral,
    val disabled: Boolean = false,
)

/** Pixels the pointer must travel into a neighbouring action before the expansion moves to it. */
private const val HYSTERESIS = 4f

private val CheckPath = PathParser().parsePathString("M4 12.5l5 5L20 6.5").toPath()

/** One word or icon in its cell: the incoming one rises in, the outgoing one leaves upward. */
private class SwapEntry(val key: String, val instant: Boolean) {
    val p = Animatable(if (instant) 1f else 0f)
    var leaving by mutableStateOf(false)
}

@Composable
private fun rememberSwap(key: String): List<SwapEntry> {
    val list = remember { mutableStateListOf(SwapEntry(key, instant = true)) }
    if (list.lastOrNull { !it.leaving }?.key != key) {
        list.filter { !it.leaving }.forEach { it.leaving = true }
        list += SwapEntry(key, instant = false)
    }
    return list
}

/**
 * A compact pill of icon buttons for actions. One action always shows its label; the one you point at takes over the
 * label while its neighbours slide aside, and an action can confirm in place: the icon draws a check and the label
 * becomes a past-tense word. On touch, the first tap reveals the label and a second tap runs the action.
 */
@Composable
fun ArcExpandingButtonGroup(
    items: List<ArcExpandingButtonGroupItem>,
    label: String,
    modifier: Modifier = Modifier,
    size: ArcExpandingButtonGroupSize = ArcExpandingButtonGroupSize.Md,
    defaultExpanded: String? = null,
    onAction: ((String) -> Unit)? = null,
    confirmDurationMs: Long = 1400,
) {
    val c = ArcTheme.colors
    val scope = rememberCoroutineScope()

    var intent by remember { mutableStateOf<String?>(null) }
    var done by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    val pointerOver = remember { arrayOfNulls<String>(1) }
    val touchOpen = remember { arrayOfNulls<String>(1) }
    val timer = remember { arrayOfNulls<Job>(1) }

    fun has(id: String?) = id != null && items.any { it.id == id }
    val firstEnabled = items.firstOrNull { !it.disabled }?.id ?: items.firstOrNull()?.id
    val restId = if (has(defaultExpanded)) defaultExpanded else firstEnabled
    val expandedId = if (has(intent)) intent else restId

    fun confirm(item: ArcExpandingButtonGroupItem) {
        timer[0]?.cancel()
        done = item.id
        timer[0] = scope.launch {
            delay(confirmDurationMs)
            done = null
            // Collapse unless the pointer is still on it.
            if (pointerOver[0] != item.id) {
                if (touchOpen[0] == item.id) touchOpen[0] = null
                if (intent == item.id) intent = pointerOver[0]
            }
        }
    }

    fun activate(item: ArcExpandingButtonGroupItem) {
        if (item.disabled || busy == item.id || done == item.id) return
        intent = item.id
        onAction?.invoke(item.id)
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            val result = try {
                val select = item.onSelect
                if (select == null) null
                else {
                    var finished = false
                    var value: Boolean? = null
                    val job = launch(start = CoroutineStart.UNDISPATCHED) { value = select(); finished = true }
                    if (!finished) { busy = item.id; job.join() }
                    value
                }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Throwable) { false }
            if (busy == item.id) busy = null
            if (result == false || item.doneLabel == null) return@launch
            confirm(item)
        }
    }

    // A tap outside closes a label opened by a first tap.
    val rootCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    if (intent != null && touchOpen[0] == intent) {
        val host = LocalOverlayHost.current
        DismissOnOutsidePress({ listOfNotNull(host?.boundsOf(rootCoords[0])) }) { touchOpen[0] = null; intent = done }
    }

    val bounds = remember { HashMap<String, Pair<Float, Float>>() }
    val lastPointer = remember { arrayOfNulls<Offset>(1) }

    Row(
        modifier
            .onPlaced { rootCoords[0] = it }
            .semantics { contentDescription = label }
            .border(1.dp, c.border, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .background(c.surface)
            // Hover follows real pointer movement only: a button that slides under a resting pointer must not take over.
            .pointerInput(items) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        val change = e.changes.firstOrNull() ?: continue
                        if (change.type != PointerType.Mouse) continue
                        if (e.type == PointerEventType.Exit) {
                            lastPointer[0] = null
                            pointerOver[0] = null
                            intent = done
                            continue
                        }
                        if (e.type != PointerEventType.Move && e.type != PointerEventType.Enter) continue
                        val at = change.position
                        val prev = lastPointer[0]
                        if (prev != null && abs(prev.x - at.x) < 1f && abs(prev.y - at.y) < 1f) continue
                        lastPointer[0] = at
                        val hit = bounds.entries.firstOrNull { (_, b) -> at.x >= b.first && at.x < b.second } ?: continue
                        val id = hit.key
                        if (id == pointerOver[0]) continue
                        if (pointerOver[0] != null && (at.x < hit.value.first + HYSTERESIS || at.x > hit.value.second - HYSTERESIS)) continue
                        pointerOver[0] = id
                        intent = id
                    }
                }
            }
            .padding(1.dp + 3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { item ->
            key(item.id) {
                ExpandingItem(
                    item, size,
                    expanded = expandedId == item.id,
                    done = done == item.id,
                    busy = busy == item.id,
                    onBounds = { l, r -> bounds[item.id] = l to r },
                    onTap = { touch, wasExpandedAtDown ->
                        // Touch has no hover: the first tap opens the label, the second runs it.
                        if (touch && !wasExpandedAtDown) { touchOpen[0] = item.id; intent = item.id }
                        else { if (touch) touchOpen[0] = item.id; activate(item) }
                    },
                    expandedNow = { expandedId == item.id },
                )
            }
        }
    }
}

@Composable
private fun ExpandingItem(
    item: ArcExpandingButtonGroupItem,
    size: ArcExpandingButtonGroupSize,
    expanded: Boolean,
    done: Boolean,
    busy: Boolean,
    onBounds: (Float, Float) -> Unit,
    onTap: (touch: Boolean, wasExpandedAtDown: Boolean) -> Unit,
    expandedNow: () -> Boolean,
) {
    val c = ArcTheme.colors
    val reduced = LocalArcReducedMotion.current
    val scope = rememberCoroutineScope()
    val showDone = done && item.doneLabel != null
    val danger = item.tone == ArcExpandingButtonGroupTone.Danger
    val mixAmount = if (c.isDark) .14f else .10f

    val ink = when {
        item.disabled && expanded -> c.textSecondary
        item.disabled -> c.textMuted
        danger && expanded -> c.danger
        expanded -> c.foreground
        else -> c.textSecondary
    }
    val bgTarget = when {
        item.disabled && expanded -> c.surfaceMuted
        danger && expanded -> mixOklab(c.danger, c.surface, mixAmount)
        showDone && !danger -> mixOklab(c.success, c.surface, mixAmount)
        expanded -> c.surfaceMuted
        else -> Color.Transparent
    }
    val inkColor by animateCssColorAsState(ink, if (reduced) tween(ArcMotion.Duration.instant) else ArcMotion.tween(ArcMotion.Duration.fast))
    val bg by animateCssColorAsState(bgTarget, if (reduced) tween(ArcMotion.Duration.instant) else ArcMotion.tween(ArcMotion.Duration.standard))
    val iconInk by animateCssColorAsState(if (showDone && !danger) c.success else ink, if (reduced) tween(ArcMotion.Duration.instant) else ArcMotion.tween(ArcMotion.Duration.fast))

    // The icon answers a press; the box never scales, its width is the animation.
    val iconPress = remember { Animatable(1f) }
    val press = remember { MutableInteractionSource() }
    LaunchedEffect(press, reduced, item.disabled) {
        press.interactions.collect {
            if (reduced || item.disabled) return@collect
            when (it) {
                is PressInteraction.Press -> launch { iconPress.animateTo(.86f, tween(90, easing = ArcMotion.Ease.standard)) }
                else -> launch { iconPress.animateTo(1f, tween(320, easing = ArcMotion.Ease.spring)) }
            }
        }
    }
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(busy, reduced) {
        if (busy && !reduced) pulse.animateTo(1f, infiniteRepeatable(keyframes { durationMillis = 1100; .45f at 550 using ArcMotion.Ease.inOut; 1f at 1100 using ArcMotion.Ease.inOut }, RepeatMode.Restart))
        else pulse.snapTo(1f)
    }

    // The label slides out from behind the icon as the width opens, and tucks back a little faster than it came.
    val shown = remember { Animatable(if (expanded) 1f else 0f) }
    LaunchedEffect(expanded) {
        if (expanded) shown.animateTo(1f, if (reduced) tween(ArcMotion.Duration.instant) else tween(ArcMotion.Duration.standard, 40, ArcMotion.Ease.enter))
        else shown.animateTo(0f, if (reduced) tween(ArcMotion.Duration.instant) else tween(ArcMotion.Duration.instant, easing = ArcMotion.Ease.standard))
    }

    val word = if (showDone) item.doneLabel!! else item.label
    val words = rememberSwap(word)
    val glyphs = rememberSwap(if (showDone) "done" else "icon")
    val font = ArcTheme.fonts.body(size.text, FontWeight.Medium).copy(lineHeight = 1.em)
    val emPx = with(androidx.compose.ui.platform.LocalDensity.current) { size.text.toPx() }

    val width = remember { SpringValue(-1f) }
    val lastTarget = remember { floatArrayOf(Float.NaN) }
    val latestTap by rememberUpdatedState(onTap)
    val latestExpanded by rememberUpdatedState(expandedNow)

    Layout(
        content = {
            // The icon cell
            Box(
                Modifier.size(size.icon).graphicsLayer { scaleX = iconPress.value; scaleY = iconPress.value; alpha = pulse.value * if (busy && reduced) .6f else 1f },
                contentAlignment = Alignment.Center,
            ) {
                glyphs.forEach { g ->
                    key(g) {
                        LaunchedEffect(g) {
                            if (g.instant) return@LaunchedEffect
                            g.p.animateTo(1f, if (reduced) tween(ArcMotion.Duration.instant) else tween(ArcMotion.Duration.fast, easing = ArcMotion.Ease.enter))
                        }
                        val scale = remember { Animatable(if (g.instant || reduced) 1f else .55f) }
                        LaunchedEffect(g) { if (!g.instant && !reduced) scale.animateTo(1f, ArcMotion.Spring.snappy.spec()) }
                        LaunchedEffect(g.leaving) {
                            if (!g.leaving) return@LaunchedEffect
                            val out = if (reduced) tween<Float>(ArcMotion.Duration.instant) else tween(ArcMotion.Duration.fast, easing = ArcMotion.Ease.standard)
                            if (!reduced) launch { scale.animateTo(.55f, out) }
                            g.p.animateTo(0f, out)
                            glyphs.let { (it as MutableList<SwapEntry>).remove(g) }
                        }
                        Box(
                            Modifier.size(size.icon).motionFrame({ MotionFrame(alpha = g.p.value, scale = scale.value, blur = if (reduced) 0.dp else (ArcMotion.Blur.subtle * (1f - g.p.value)).dp) }),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (g.key == "done") DrawnCheck(iconInk, reduced, size.icon)
                            else ArcIconView(item.icon, size = size.icon, color = iconInk, strokeWidth = 1.75f)
                        }
                    }
                }
            }
            // The label cell, as wide as the longer of the two words.
            Box(
                Modifier.motionFrame({
                    val s = shown.value
                    MotionFrame(alpha = s, x = if (reduced) 0.dp else (-6f * (1f - s)).dp, blur = if (reduced) 0.dp else (ArcMotion.Blur.subtle * (1f - s)).dp)
                }),
                contentAlignment = Alignment.CenterStart,
            ) {
                ArcText(item.label, Modifier.graphicsLayer { alpha = 0f }, font, maxLines = 1)
                if (item.doneLabel != null) ArcText(item.doneLabel, Modifier.graphicsLayer { alpha = 0f }, font, maxLines = 1)
                words.forEach { w ->
                    key(w) {
                        val y = remember { Animatable(if (w.instant || reduced) 0f else .5f * emPx) }
                        LaunchedEffect(w) {
                            if (w.instant) return@LaunchedEffect
                            if (!reduced) launch { y.animateTo(0f, tween(ArcMotion.Duration.standard, easing = ArcMotion.Ease.enter)) }
                            w.p.animateTo(1f, if (reduced) tween(ArcMotion.Duration.instant) else tween(ArcMotion.Duration.standard, easing = ArcMotion.Ease.enter))
                        }
                        LaunchedEffect(w.leaving) {
                            if (!w.leaving) return@LaunchedEffect
                            val out = if (reduced) tween<Float>(ArcMotion.Duration.instant) else tween(ArcMotion.Duration.fast, easing = ArcMotion.Ease.standard)
                            if (!reduced) launch { y.animateTo(-.4f * emPx, out) }
                            w.p.animateTo(0f, out)
                            (words as MutableList<SwapEntry>).remove(w)
                        }
                        val blurIn = if (w.leaving) ArcMotion.Blur.subtle else ArcMotion.Blur.soft
                        ArcText(
                            w.key,
                            Modifier.motionFrame({ MotionFrame(alpha = w.p.value, y = with(this) { (y.value / emPx * size.text.value).dp }, blur = if (reduced) 0.dp else (blurIn * (1f - w.p.value)).dp) }),
                            font, color = inkColor, maxLines = 1,
                        )
                    }
                }
            }
        },
        modifier = Modifier
            .onPlaced { val x = it.positionInParent().x; onBounds(x, x + it.size.width) }
            .clip(RoundedCornerShape(50))
            .background(bg)
            .graphicsLayer { alpha = if (item.disabled) .5f else 1f }
            .semantics { role = Role.Button; contentDescription = item.label }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val touch = down.type != PointerType.Mouse
                    val was = latestExpanded()
                    val p = PressInteraction.Press(down.position)
                    press.tryEmit(p)
                    val up = waitForUpOrCancellation()
                    if (up != null) { press.tryEmit(PressInteraction.Release(p)); latestTap(touch, was) }
                    else press.tryEmit(PressInteraction.Cancel(p))
                }
            },
    ) { measurables, _ ->
        val h = size.height.roundToPx()
        val icon = measurables[0].measure(Constraints.fixed(size.icon.roundToPx(), size.icon.roundToPx()))
        val text = measurables[1].measure(Constraints())
        val target = if (expanded) (size.start + size.icon + size.gap + size.end).toPx() + text.width else h.toFloat()
        if (width.value < 0f || reduced) width.jump(target)
        else if (target != lastTarget[0]) width.animateTo(scope, target, ArcMotion.Spring.morph.spec())
        lastTarget[0] = target
        val w = max(h, kotlin.math.round(width.value).toInt())
        layout(w, h) {
            val x0 = size.start.roundToPx()
            icon.place(x0, (h - icon.height) / 2)
            text.place(x0 + icon.width + size.gap.roundToPx(), (h - text.height) / 2)
        }
    }
}


/** The confirmation tick draws itself from its short stroke. */
@Composable
private fun DrawnCheck(color: Color, reduced: Boolean, size: Dp) {
    val draw = remember { Animatable(if (reduced) 1f else 0f) }
    val alpha = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (reduced) return@LaunchedEffect
        launch { draw.animateTo(1f, tween(ArcMotion.Duration.standard, 60, ArcMotion.Ease.enter)) }
        launch { alpha.animateTo(1f, tween(50, 60, CubicBezierEasing(0f, 0f, .58f, 1f))) }
    }
    val measure = remember { PathMeasure().apply { setPath(CheckPath, false) } }
    Canvas(Modifier.size(size)) {
        val part = Path(); measure.getSegment(0f, measure.length * draw.value, part, true)
        scale(this.size.width / 24f, this.size.width / 24f, pivot = Offset.Zero) {
            drawPath(part, color, alpha = alpha.value, style = Stroke(1.75f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
