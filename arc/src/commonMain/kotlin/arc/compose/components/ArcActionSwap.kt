package arc.compose.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import arc.compose.color.animateCssColorAsState
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.ArcSpring
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.delayed
import arc.compose.motion.frameDelay
import arc.compose.motion.presence
import arc.compose.theme.ArcControlHeight
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class ArcActionSwapTone { Neutral, Accent, Success, Warning, Quiet }
enum class ArcActionSwapSize(val height: Dp, val pad: Dp) { Sm(ArcControlHeight.sm, ArcSpace.s4), Md(ArcControlHeight.md, ArcSpace.s5), Lg(ArcControlHeight.lg, ArcSpace.s6) }

@Immutable
data class ArcActionSwapState(
    val id: String,
    val label: String,
    val icon: ArcIcon? = null,
    val tone: ArcActionSwapTone = ArcActionSwapTone.Neutral,
    /** Shown while `onAction` runs on the way into this state. Without it the pill folds into a round spinner. */
    val pendingLabel: String? = null,
    /** Milliseconds to hold this state before moving on by itself, for brief confirmations such as "Sent". */
    val holdFor: Int? = null,
)

private const val FAILURE_HOLD = 1800L
private const val MIN_WORKING = 450L
private val SuccessSpring = ArcSpring.visual(.45f)

private sealed class SwapPhase {
    data object Idle : SwapPhase()
    data class Working(val target: ArcActionSwapState) : SwapPhase()
    data object Failed : SwapPhase()
}

private enum class ViewTone { Neutral, Accent, Success, Warning, Quiet, Danger }
private sealed class SwapIcon { data class Glyph(val icon: ArcIcon) : SwapIcon(); data object Spinner : SwapIcon() }

/**
 * Port of registry/components/action-swap: a compact action that morphs through a small set of related states (idle,
 * working, done, and back). Width, padding, tone, icon and letters move together on one spring: kept letters stay, new ones
 * rise in from a soft blur. With [onAction] the press runs it first; without a pending label the pill folds into a spinner.
 */
@Composable
fun ArcActionSwap(
    states: List<ArcActionSwapState>,
    modifier: Modifier = Modifier,
    value: String? = null,
    onValueChange: (String, ArcActionSwapState) -> Unit = { _, _ -> },
    onAction: (suspend (next: ArcActionSwapState, current: ArcActionSwapState) -> Unit)? = null,
    failureLabel: String = "Try again",
    size: ArcActionSwapSize = ArcActionSwapSize.Md,
    disabled: Boolean = false,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var internal by remember { mutableStateOf(states.firstOrNull()?.id ?: "") }
    var phase by remember { mutableStateOf<SwapPhase>(SwapPhase.Idle) }
    val run = remember { intArrayOf(0) }
    val activeId = value ?: internal
    val activeIndex = max(0, states.indexOfFirst { it.id == activeId })
    val active = states.getOrNull(activeIndex) ?: return
    val next = states[(activeIndex + 1) % states.size]
    val inactive = disabled || states.size < 2
    val working = phase is SwapPhase.Working
    val folded = (phase as? SwapPhase.Working)?.target?.pendingLabel == null && working

    fun commit(n: ArcActionSwapState) { phase = SwapPhase.Idle; if (value == null) internal = n.id; onValueChange(n.id, n) }
    fun advance() {
        if (inactive || working) return
        val n = next; val cur = active; val id = ++run[0]
        val action = onAction ?: run { commit(n); return }
        phase = SwapPhase.Working(n)
        scope.launch {
            var ok = true
            val started = ArcSwapClock.now()
            try { action(n, cur) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Throwable) { ok = false }
            frameDelay(max(0L, MIN_WORKING - (ArcSwapClock.now() - started)))
            if (run[0] != id) return@launch
            if (ok) commit(n) else phase = SwapPhase.Failed
        }
    }
    val holdFor = if (phase is SwapPhase.Idle) active.holdFor else null
    LaunchedEffect(holdFor, active.id) { if (holdFor != null) { frameDelay(holdFor.toLong()); commit(states[(states.indexOfFirst { it.id == active.id } + 1) % states.size]) } }
    LaunchedEffect(phase) { if (phase is SwapPhase.Failed) { frameDelay(FAILURE_HOLD); phase = SwapPhase.Idle } }

    // One value drives the fold: the padding eases from the pill's to the circle's on the same spring as the label width.
    val fold by animateFloatAsState(if (folded) 1f else 0f, if (reduced) snap() else ArcMotion.Spring.morph.spec())

    data class View(val key: String, val label: String, val icon: SwapIcon?, val tone: ViewTone)
    val view = when (val p = phase) {
        is SwapPhase.Working -> View("working", p.target.pendingLabel ?: "", SwapIcon.Spinner, ViewTone.valueOf(active.tone.name))
        SwapPhase.Failed -> View("failed", failureLabel, SwapIcon.Glyph(ArcIcon.CircleAlert), ViewTone.Danger)
        SwapPhase.Idle -> View("state:${active.id}", active.label, active.icon?.let { SwapIcon.Glyph(it) }, ViewTone.valueOf(active.tone.name))
    }

    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val hot = hovered && !inactive
    val (bgT, borderT, fgT) = when (view.tone) {
        ViewTone.Neutral -> if (hot && !working) Triple(c.textSecondary, c.textSecondary, c.background) else Triple(c.foreground, c.foreground, c.background)
        ViewTone.Accent -> if (hot && !working) Triple(c.accentStrong, c.accentStrong, c.accentForeground) else Triple(c.accent, c.accent, c.accentForeground)
        ViewTone.Quiet -> if (hot && !working) Triple(c.surfaceMuted, c.borderStrong, c.foreground) else Triple(c.surface, c.border, c.foreground)
        ViewTone.Success -> Triple(mixOklab(c.success, c.surface, .10f), mixOklab(c.success, c.border, if (hot) .42f else .25f), c.foreground)
        ViewTone.Warning -> Triple(mixOklab(c.warning, c.surface, .12f), mixOklab(c.warning, c.border, if (hot) .48f else .30f), c.foreground)
        ViewTone.Danger -> Triple(mixOklab(c.danger, c.surface, .10f), mixOklab(c.danger, c.border, if (hot) .42f else .25f), c.foreground)
    }
    val colorSpec = if (reduced) tween<Float>(0) else ArcMotion.tween(ArcMotion.Duration.standard)
    val bg by animateCssColorAsState(bgT, colorSpec)
    val border by animateCssColorAsState(borderT, colorSpec)
    val fg by animateCssColorAsState(fgT, colorSpec)
    val opacity by animateFloatAsState(if (inactive) .6f else 1f, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))

    val press = remember { Animatable(1f) }
    val widthPx = remember { intArrayOf(0) }
    LaunchedEffect(source, reduced, inactive, working) {
        source.interactions.collect {
            if (reduced || inactive || working) return@collect
            when (it) {
                is PressInteraction.Press -> launch { press.animateTo(if (widthPx[0] / density.density > 220) .985f else .97f, ArcMotion.tween(ArcMotion.Duration.instant, ArcMotion.Ease.standard)) }
                is PressInteraction.Release, is PressInteraction.Cancel -> launch { press.animateTo(1f, ArcMotion.Spring.snappy.spec()) }
            }
        }
    }
    val iconW by animateFloatAsState(if (view.icon != null) 16f else 0f, if (reduced) snap() else ArcMotion.Spring.smooth.spec(.01f))

    Box(
        modifier
            .layout { m, cs -> val p = m.measure(cs); widthPx[0] = p.width; layout(p.width, p.height) { p.place(0, 0) } }
            .graphicsLayer { scaleX = press.value; scaleY = press.value; alpha = opacity }
            .semantics { contentDescription = view.label.ifEmpty { active.label } }
            .hoverable(source, !inactive)
            .clickable(source, indication = null, enabled = !inactive, role = Role.Button) { advance() }
            .drawWithContent {
                val box = this.size
                val r = box.height / 2; val sw = 1.dp.toPx()
                drawRoundRect(bg, cornerRadius = CornerRadius(r))
                drawRoundRect(border, Offset(sw / 2, sw / 2), Size(box.width - sw, box.height - sw), CornerRadius(r - sw / 2), style = Stroke(sw))
                drawContent()
            }
            .clip(ArcRadius.pill)
            .defaultMinSize(minWidth = size.height, minHeight = size.height)
            .layout { m, cs ->
                // Padding eases from the pill's to the circle's around an 18dp glyph as the pill folds.
                val pad = (size.pad + ((size.height - 18.dp) / 2 - size.pad) * fold + 1.dp).roundToPx()
                val p = m.measure(cs.copy(minWidth = 0, minHeight = 0, maxWidth = if (cs.hasBoundedWidth) max(0, cs.maxWidth - 2 * pad) else cs.maxWidth))
                val w = max(cs.minWidth, p.width + 2 * pad)
                val h = max(cs.minHeight, p.height)
                layout(w, h) { p.place((w - p.width) / 2, (h - p.height) / 2) }
            },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.layout { m, _ ->
                    val p = m.measure(Constraints())
                    layout(iconW.dp.roundToPx(), 16.dp.roundToPx()) { p.place((iconW.dp.roundToPx() - p.width) / 2, (16.dp.roundToPx() - p.height) / 2) }
                },
                contentAlignment = Alignment.Center,
            ) {
                SwapIconPhase(view.key, view.icon, view.tone, fg, reduced)
            }
            MorphText(view.label, view.icon != null && view.label.isNotEmpty(), fg, reduced)
        }
    }
}

private object ArcSwapClock {
    private val origin = kotlin.time.TimeSource.Monotonic.markNow()
    fun now() = origin.elapsedNow().inWholeMilliseconds
}

/** Icons trade places through a blur; success lands with a little more give while its stroke wipes in from the leading edge. */
@Composable
private fun SwapIconPhase(key: String, icon: SwapIcon?, tone: ViewTone, fg: Color, reduced: Boolean) {
    val c = ArcTheme.colors
    val shown = remember { mutableStateOf(listOf<Triple<String, SwapIcon, ViewTone>>()) }
    val list = shown.value.toMutableList()
    if (icon != null && list.none { it.first == key }) { list.add(Triple(key, icon, tone)); shown.value = list }
    val first = remember { booleanArrayOf(true) }
    Box(contentAlignment = Alignment.Center) {
        for ((k, ic, t) in shown.value) key(k) {
            val present = k == key && icon != null
            val st = remember { MutableTransitionState(first[0]) }
            st.targetState = present
            if (!present && st.isIdle && !st.currentState) LaunchedEffect(Unit) { shown.value = shown.value.filter { it.first != k } }
            AnimatedVisibility(st, enter = EnterTransition.None, exit = ExitTransition.None) {
                val draw = t == ViewTone.Success && !reduced
                val tween = ArcMotion.tween<Float>(ArcMotion.Duration.standard, ArcMotion.Ease.enter)
                val leave = ArcMotion.tween<Float>(ArcMotion.Duration.fast, ArcMotion.Ease.standard)
                val m = when {
                    reduced -> presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)))
                    draw -> presence(MotionFrame(alpha = 0f, scale = .5f, blur = ArcMotion.Blur.soft.dp), MotionFrame(alpha = 0f, scale = .5f, blur = ArcMotion.Blur.soft.dp), MotionSpecs(tween, SuccessSpring.spec(), tween), MotionSpecs.all(leave))
                    else -> presence(MotionFrame(alpha = 0f, scale = .5f, blur = ArcMotion.Blur.soft.dp), MotionFrame(alpha = 0f, scale = .5f, blur = ArcMotion.Blur.soft.dp), MotionSpecs(tween, ArcMotion.Spring.snappy.spec(), tween), MotionSpecs.all(leave))
                }
                val wipe = remember { Animatable(if (!draw || st.currentState) 1f else 0f) }
                if (draw) LaunchedEffect(Unit) { wipe.animateTo(1f, tween(360, 20, ArcMotion.Ease.standard)) }
                val color = when (t) { ViewTone.Success -> c.success; ViewTone.Warning -> c.warning; ViewTone.Danger -> c.danger; else -> fg }
                Box(
                    m.drawWithContent { clipRect(right = size.width * wipe.value) { this@drawWithContent.drawContent() } },
                    contentAlignment = Alignment.Center,
                ) {
                    when (ic) {
                        is SwapIcon.Glyph -> ArcIconView(ic.icon, size = 16.dp, color = color, strokeWidth = 1.75f)
                        SwapIcon.Spinner -> SwapSpinner(fg, reduced)
                    }
                }
            }
        }
    }
    first[0] = false
}

/** A quiet ring: a faint full track with one bright arc turning around it. */
@Composable
private fun SwapSpinner(color: Color, reduced: Boolean) {
    val rotation = if (reduced) 0f else rememberInfiniteTransition("swap-spin").animateFloat(0f, 360f, infiniteRepeatable(tween(750, easing = LinearEasing), RepeatMode.Restart), "turn").value
    Canvas(Modifier.size(14.dp).graphicsLayer { rotationZ = rotation }) {
        val sw = 1.5.dp.toPx()
        val tl = Offset(sw / 2, sw / 2); val sz = Size(size.width - sw, size.height - sw)
        drawArc(mixOklab(color, Color.Transparent, .24f), 0f, 360f, false, tl, sz, style = Stroke(sw))
        // border-top on a circle: the arc spans the top quarter, from 225° to 315°.
        drawArc(color, 225f, 90f, false, tl, sz, style = Stroke(sw))
    }
}

private data class SwapGlyph(val id: String, val char: String, val order: Int, val lead: Int)

/** Shared leading and trailing characters keep their identity, so only the changed run of text is replaced. */
private class GlyphTrack(text: String) {
    var text = text; var seq = 0
    var glyphs = text.mapIndexed { i, ch -> SwapGlyph("0:$i", ch.toString(), i, 0) }
    fun update(next: String) {
        if (next == text) return
        val prev = text
        var start = 0; var end = 0
        while (start < prev.length && start < next.length && prev[start] == next[start]) start++
        while (end < prev.length - start && end < next.length - start && prev[prev.length - 1 - end] == next[next.length - 1 - end]) end++
        if (start < 2) start = 0
        if (end < 2) end = 0
        seq++
        // Letters that grow out of a folded pill wait a beat, so they arrive as the shape opens.
        val lead = if (prev.isEmpty()) 100 else 0
        val mid = next.substring(start, next.length - end).mapIndexed { i, ch -> SwapGlyph("$seq:$i", ch.toString(), i, lead) }
        glyphs = glyphs.take(start) + mid + glyphs.takeLast(end)
        text = next
    }
}

/**
 * Morphs one label into the next: kept letters glide to their new places, new ones rise in from a soft blur, leaving ones
 * lift away where they stood, and the width follows on a spring. The gap to the icon closes with the label when the pill folds.
 */
@Composable
private fun MorphText(text: String, gap: Boolean, color: Color, reduced: Boolean) {
    val track = remember { GlyphTrack(text) }
    track.update(text)
    val glyphs = track.glyphs
    val ids = glyphs.map { it.id }
    val order = remember { mutableStateOf(ids) }
    val merged = order.value.filter { it !in ids }.let { gone ->
        val r = ids.toMutableList(); order.value.forEachIndexed { i, k -> if (k in gone) r.add(min(i, r.size), k) }; r
    }
    order.value = merged
    val byId = remember { mutableMapOf<String, SwapGlyph>() }
    glyphs.forEach { byId[it.id] = it }
    val layoutKey = "${if (gap) 1 else 0}$text"
    val scope = rememberCoroutineScope()
    val xs = remember { mutableMapOf<String, Animatable<Float, *>>() }
    val width = remember { Animatable(-1f) }
    val lastKey = remember { arrayOf(layoutKey) }
    val armed = lastKey[0] != layoutKey
    lastKey[0] = layoutKey
    val first = remember { booleanArrayOf(true) }
    val style = ArcTheme.fonts.control(ArcTextSize.sm, FontWeight.Medium)
    // Fractional advances, like inline-block spans: rounding each glyph to whole pixels would widen the word.
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val advances = remember(style) { mutableMapOf<String, Float>() }
    fun advance(ch: String) = advances.getOrPut(ch) { measurer.measure(ch, style, maxLines = 1, softWrap = false).getLineRight(0) }

    Layout(
        content = {
            for (id in merged) key(id) {
                val present = id in ids
                val st = remember { MutableTransitionState(first[0]) }
                st.targetState = present
                if (!present && st.isIdle && !st.currentState) LaunchedEffect(Unit) { order.value = order.value - id; byId.remove(id); xs.remove(id) }
                val g = byId[id]
                if (g != null) AnimatedVisibility(st, Modifier.layoutId(id), enter = EnterTransition.None, exit = ExitTransition.None) {
                    val m = if (reduced) presence(
                        MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)),
                    ) else presence(
                        MotionFrame(alpha = 0f, y = 4.dp, blur = ArcMotion.Blur.soft.dp), MotionFrame(alpha = 0f, y = (-3).dp, blur = ArcMotion.Blur.soft.dp),
                        MotionSpecs.all(delayed(g.lead + min(g.order * ArcMotion.Stagger.char, 120), ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter))),
                        MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.standard)),
                    )
                    ArcText(g.char, m, style = style, color = color, maxLines = 1)
                }
            }
        },
    ) { ms, _ ->
        val placeables = ms.associate { (it.layoutId as String) to it.measure(Constraints()) }
        val lead = if (gap) ArcSpace.s2.roundToPx() else 0
        var x = lead.toFloat()
        val targets = mutableMapOf<String, Float>()
        for (id in ids) { if (placeables[id] == null) continue; targets[id] = x; x += advance(byId[id]?.char ?: "") }
        val rowW = if (ids.isEmpty() && !gap) 0f else x
        val h = placeables.values.maxOfOrNull { it.height } ?: 0
        targets.forEach { (id, t) ->
            val a = xs.getOrPut(id) { Animatable(t) }
            if (a.targetValue != t) scope.launch { if (armed && !reduced && !first[0]) a.animateTo(t, ArcMotion.Spring.morph.spec(.5f)) else a.snapTo(t) }
        }
        when {
            width.value < 0f || reduced || first[0] -> scope.launch { width.snapTo(rowW) }
            width.targetValue != rowW -> scope.launch { if (armed || width.isRunning) width.animateTo(rowW, ArcMotion.Spring.morph.spec(.5f)) else width.snapTo(rowW) }
        }
        first[0] = false
        val shownW = kotlin.math.ceil(max(0f, if (width.value < 0f) rowW else width.value)).toInt()
        layout(shownW, h) {
            placeables.forEach { (id, p) -> p.place((xs[id]?.value ?: targets[id] ?: 0f).roundToInt(), 0) }
        }
    }
}
