package arc.compose.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.PressSpec
import arc.compose.motion.delayed
import arc.compose.motion.motionFrame
import arc.compose.motion.presence
import arc.compose.motion.rememberPressScale
import arc.compose.theme.ArcControlHeight
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Immutable
data class ArcChipOption(val value: String, val label: String)

private const val MORE = "\u0000more"
/** The width the check takes from the label: a 14px glyph and the space after it. */
private val Slot = 18.dp
private val CheckPath = PathParser().parsePathString("M4 12.5 9.5 18 20 6.5").toPath()

/**
 * Port of registry/components/chip-group. Selecting morphs the chip: a check grows in, the label slides over, and the
 * chip's edge follows on a spring while its neighbours glide to their new places, even across lines. Long sets fold
 * behind a "+N more" chip that opens with a height morph.
 */
@Composable
fun ArcChipGroup(
    options: List<ArcChipOption>,
    value: List<String>,
    onValueChange: (List<String>) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    multiple: Boolean = true,
    maxVisible: Int = Int.MAX_VALUE,
) {
    val reduced = ArcTheme.reducedMotion
    var expanded by remember { mutableStateOf(false) }
    // Chips selected when the overflow folds stay in view, so a selection is never hidden.
    var pinned by remember { mutableStateOf(value) }
    val foldable = options.size > maxVisible
    val visible = if (!foldable || expanded) options else options.filterIndexed { i, o -> i < maxVisible || o.value in pinned || o.value in value }
    val hidden = options.size - visible.size
    val showMore = foldable && (expanded || hidden > 0)

    fun toggle(next: String) {
        val on = next in value
        if (!multiple) onValueChange(if (on) emptyList() else listOf(next))
        else onValueChange(options.filter { if (it.value == next) !on else it.value in value }.map { it.value })
    }

    // Every key ever shown keeps a slot while it leaves, so folded chips can fade out where they were.
    val keys = visible.map { it.value } + if (showMore) listOf(MORE) else emptyList()
    val order = remember { mutableStateListOf<String>().apply { addAll(keys) } }
    keys.forEach { if (it !in order) order.add(minOf(keys.indexOf(it), order.size), it) }
    val byKey = options.associateBy { it.value }
    val scope = rememberCoroutineScope()
    val positions = remember { mutableMapOf<String, Animatable<IntOffset, *>>() }
    val first = remember { booleanArrayOf(true) }
    val morphKey = "$expanded|${value.joinToString(",")}"

    HeightFrame(morphKey, reduced, modifier.semantics { contentDescription = label }) {
        Layout(
            content = {
                for (k in order.toList()) key(k) {
                    val present = k in keys
                    val state = remember { MutableTransitionState(first[0]) }
                    state.targetState = present
                    if (!present && state.isIdle && !state.currentState) LaunchedEffect(Unit) { order.remove(k) }
                    val index = visible.indexOfFirst { it.value == k }
                    val delay = if (expanded) min(max(0, index - maxVisible) * ArcMotion.Stagger.item, 300) else 0
                    AnimatedVisibility(state, Modifier.layoutId(k), enter = EnterTransition.None, exit = ExitTransition.None) {
                        val m = if (reduced) presence(
                            MotionFrame(alpha = 0f), MotionFrame(alpha = 0f),
                            MotionSpecs.all(tween(150, easing = ArcMotion.Ease.standard)), MotionSpecs.all(tween(150, easing = ArcMotion.Ease.standard)),
                        ) else presence(
                            MotionFrame(alpha = 0f, scale = .9f), MotionFrame(alpha = 0f, scale = .9f),
                            MotionSpecs(delayed(delay, ArcMotion.tween(ArcMotion.Duration.fast)), delayed(delay, ArcMotion.Spring.snappy.spec())),
                            MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)),
                        )
                        if (k == MORE) MoreChip(hidden, expanded, reduced, m) { if (expanded) pinned = value; expanded = !expanded }
                        else byKey[k]?.let { o -> Chip(o, o.value in value, reduced, m) { toggle(o.value) } }
                    }
                }
            },
        ) { ms, cs ->
            val gap = ArcSpace.s2.roundToPx()
            val maxW = cs.maxWidth
            val placeables = ms.map { it to it.measure(Constraints(maxWidth = maxW)) }
            val targets = mutableMapOf<String, IntOffset>()
            var x = 0; var y = 0; var rowH = 0
            // Leaving chips are out of flow (popLayout): they keep their last place.
            placeables.forEach { (m, p) ->
                val k = m.layoutId as String
                if (k !in keys) return@forEach
                if (x > 0 && x + p.width > maxW) { x = 0; y += rowH + gap; rowH = 0 }
                targets[k] = IntOffset(x, y)
                x += p.width + gap; rowH = max(rowH, p.height)
            }
            val height = y + rowH
            val width = if (cs.hasBoundedWidth) maxW else placeables.maxOfOrNull { it.second.width } ?: 0
            targets.forEach { (k, t) ->
                val a = positions.getOrPut(k) { Animatable(t, IntOffset.VectorConverter) }
                if (a.targetValue != t) {
                    if (first[0] || reduced) scope.launch { a.snapTo(t) } else scope.launch { a.animateTo(t, ArcMotion.Spring.morph.spec(IntOffset(1, 1))) }
                }
            }
            first[0] = false
            layout(width, height) {
                placeables.forEach { (m, p) ->
                    val k = m.layoutId as String
                    val a = positions[k]
                    val pos = a?.value ?: targets[k] ?: IntOffset.Zero
                    // Chips sit above the overflow chip, which travels under the ones it reveals.
                    p.place(pos, zIndex = if (k == MORE) 0f else 1f)
                }
            }
        }
    }
}

/** Springs from the old height to the new one after [morphKey] changes, clipping only while it moves. */
@Composable
private fun HeightFrame(morphKey: String, reduced: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    val h = remember { Animatable(-1f) }
    val scope = rememberCoroutineScope()
    val armedKey = remember { arrayOf(morphKey) }
    var armed by remember { mutableStateOf(false) }
    if (armedKey[0] != morphKey) { armedKey[0] = morphKey; armed = true }
    LaunchedEffect(morphKey) { kotlinx.coroutines.delay(0); withFrames(10) ; armed = false }
    Box(
        modifier
            .drawWithContent { if (h.isRunning) clipRect { this@drawWithContent.drawContent() } else drawContent() }
            .layout { m, cs ->
                val p = m.measure(cs)
                val target = p.height.toFloat()
                when {
                    h.value < 0f || reduced -> scope.launch { h.snapTo(target) }
                    h.targetValue != target && (armed || h.isRunning) && abs(h.value - target) >= .5f -> scope.launch { h.animateTo(target, ArcMotion.Spring.smooth.spec(.5f)) }
                    h.targetValue != target -> scope.launch { h.snapTo(target) }
                }
                val shown = if (h.value < 0f) p.height else h.value.roundToInt()
                layout(p.width, shown) { p.place(0, 0) }
            },
    ) { content() }
}

/** About 160ms on the frame clock: a resize that follows a change this soon is part of it. */
private suspend fun withFrames(n: Int) { repeat(n) { androidx.compose.runtime.withFrameMillis { } } }

/**
 * How far the visible edge trails the layout edge. When [key] changes and the width with it, it jumps by the change
 * and springs back to zero on the morph spring, keeping its speed when retargeted. Passive resizes only re-baseline it.
 */
private class WidthLag(val scope: CoroutineScope) {
    /** Written synchronously during measure, so the jump lands in the same frame as the new layout. */
    var value by androidx.compose.runtime.mutableFloatStateOf(0f)
    private var velocity = 0f
    private var job: kotlinx.coroutines.Job? = null
    private var width = -1
    private var key: String? = null
    fun measure(newKey: String, w: Int, reduced: Boolean) {
        val prev = width
        val changedKey = key != null && key != newKey
        width = w; key = newKey
        if (prev < 0 || prev == w || !changedKey) return
        job?.cancel()
        if (reduced) { value = 0f; velocity = 0f; return }
        val from = value + prev - w
        val v0 = velocity
        value = from
        job = scope.launch {
            androidx.compose.animation.core.animate(from, 0f, v0, ArcMotion.Spring.morph.spec(.01f)) { x, vel -> value = x; velocity = vel }
            velocity = 0f
        }
    }
}

@Composable
private fun Chip(option: ArcChipOption, selected: Boolean, reduced: Boolean, motion: Modifier, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val density = LocalDensity.current
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val scope = rememberCoroutineScope()
    val lag = remember { WidthLag(scope) }
    val press by rememberPressScale(source, PressSpec.css(.97f, ArcMotion.Duration.instant))
    val fast = if (reduced) snap<Color>() else ArcMotion.tween(ArcMotion.Duration.fast)
    val fg by animateColorAsState(if (selected || hovered) c.foreground else c.textSecondary, fast)
    val border by animateColorAsState(
        when {
            selected && hovered -> mixOklab(c.accent, c.border, .60f); selected -> mixOklab(c.accent, c.border, .42f)
            hovered -> c.borderStrong; else -> c.border
        }, fast,
    )
    val bg by animateColorAsState(if (selected) mixOklab(c.accent, c.surface, if (hovered) .16f else .11f) else c.surface, fast)
    val slotPx = with(density) { Slot.toPx() }
    val labelStyle = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium).copy(lineHeight = 20.sp)
    Box(
        motion
            .hoverable(source)
            .clickable(source, indication = null, role = Role.Checkbox, onClick = onClick)
            .semantics { this.selected = selected },
    ) {
        Box(
            Modifier
                .graphicsLayer { scaleX = press; scaleY = press }
                .layout { m, cs ->
                    val p = m.measure(cs)
                    lag.measure(selected.toString(), p.width, reduced)
                    layout(p.width, p.height) { p.place(0, 0) }
                }
                .drawWithContent {
                    // The surface trails the layout box: its right edge sits `lag` px further out, then springs home.
                    val w = size.width + lag.value
                    val shape = ArcRadius.pill.createOutline(androidx.compose.ui.geometry.Size(w, size.height), layoutDirection, this)
                    val o = (shape as androidx.compose.ui.graphics.Outline.Rounded).roundRect
                    drawRoundRect(bg, cornerRadius = o.topLeftCornerRadius, size = androidx.compose.ui.geometry.Size(w, size.height))
                    val sw = 1.dp.toPx()
                    drawRoundRect(border, Offset(sw / 2, sw / 2), androidx.compose.ui.geometry.Size(w - sw, size.height - sw), androidx.compose.ui.geometry.CornerRadius(size.height / 2 - sw / 2), style = Stroke(sw))
                    drawContent()
                }
                .height(ArcControlHeight.sm)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            val grown = { ((if (selected) slotPx else 0f) + lag.value) / slotPx }
            CheckGlyph(grown, c.accentStrong)
            androidx.compose.foundation.layout.Row {
                Box(Modifier.size(if (selected) Slot else 0.dp, 1.dp))
                ArcText(option.label, Modifier.drawWithContent { translate(lag.value, 0f) { this@drawWithContent.drawContent() } }, style = labelStyle, color = fg, maxLines = 1)
            }
        }
    }
}

/** Grows from its left edge in exactly the gap the label opens as it slides over, writing its stroke as it grows. */
@Composable
private fun CheckGlyph(grown: () -> Float, color: Color) {
    val measure = remember { PathMeasure().apply { setPath(CheckPath, false) } }
    Canvas(
        Modifier
            .offset(x = (-2).dp)
            .size(14.dp)
            .motionFrame({
                val g = max(0f, grown())
                MotionFrame(blur = if (g >= 1f) 0.dp else ((1f - g) * ArcMotion.Blur.subtle).dp)
            }),
    ) {
        // Opacity, scale and stroke are read at draw time, after the layout pass that sets the lag.
        val raw = max(0f, grown())
        val g = raw.coerceIn(.001f, 1f)
        val alpha = min(1f, raw * 1.4f)
        val k = min(raw, 1.1f)
        val part = Path(); measure.getSegment(0f, measure.length * g, part, true)
        if (alpha > 0f && k > 0f) scale(k, k, pivot = Offset(0f, size.height / 2)) { scale(size.width / 24f, size.width / 24f, pivot = Offset.Zero) { drawPath(part, color, alpha = alpha, style = Stroke(2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)) } }
    }
}

@Composable
private fun MoreChip(hidden: Int, expanded: Boolean, reduced: Boolean, motion: Modifier, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val density = LocalDensity.current
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val scope = rememberCoroutineScope()
    val lag = remember { WidthLag(scope) }
    val press by rememberPressScale(source, PressSpec.css(.97f, ArcMotion.Duration.instant))
    val text = if (expanded) "Show less" else "+$hidden more"
    val fg by animateColorAsState(if (hovered) c.foreground else c.textMuted, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    val style = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium).copy(lineHeight = 20.sp, fontFeatureSettings = "tnum")
    val em = with(density) { style.fontSize.toDp() }
    Box(motion.hoverable(source).clickable(source, indication = null, role = Role.Button, onClick = onClick)) {
        Box(
            Modifier
                .graphicsLayer { scaleX = press; scaleY = press }
                .layout { m, cs ->
                    val p = m.measure(cs)
                    lag.measure(text, p.width, reduced)
                    layout(p.width, p.height) { p.place(0, 0) }
                }
                .drawWithContent {
                    val w = size.width + lag.value
                    val r = androidx.compose.ui.geometry.CornerRadius(size.height / 2)
                    drawRoundRect(c.surfaceMuted, size = androidx.compose.ui.geometry.Size(w, size.height), cornerRadius = r)
                    val sw = 1.dp.toPx()
                    drawRoundRect(if (hovered) c.borderStrong else c.border, Offset(sw / 2, sw / 2), androidx.compose.ui.geometry.Size(w - sw, size.height - sw), androidx.compose.ui.geometry.CornerRadius(size.height / 2 - sw / 2), style = Stroke(sw))
                    drawContent()
                }
                .height(ArcControlHeight.sm)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            // The text stays centred on the visible surface while its edge catches up.
            PopSwap(text, alignment = Alignment.Center) { t ->
                val held = remember { floatArrayOf(0f) }
                val present = transition.targetState == androidx.compose.animation.EnterExitState.Visible
                if (present) held[0] = lag.value / 2
                val m = if (reduced) presence(
                    MotionFrame(alpha = 0f), MotionFrame(alpha = 0f),
                    MotionSpecs.all(tween(150, easing = ArcMotion.Ease.standard)), MotionSpecs.all(tween(150, easing = ArcMotion.Ease.standard)),
                ) else presence(
                    MotionFrame(alpha = 0f, y = em * .3f, blur = ArcMotion.Blur.soft.dp),
                    MotionFrame(alpha = 0f, y = em * -.3f, blur = ArcMotion.Blur.subtle.dp),
                    MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)),
                    MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast)),
                )
                ArcText(t, Modifier.drawWithContent { translate(if (present) lag.value / 2 else held[0], 0f) { this@drawWithContent.drawContent() } }.then(m), style = style, color = fg, maxLines = 1)
            }
        }
    }
}
