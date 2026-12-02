package arc.compose.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.PressSpec
import arc.compose.motion.delayed
import arc.compose.motion.presence
import arc.compose.motion.rememberPressScale
import arc.compose.motion.textSwap
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

@Immutable
data class ArcStep(val id: String, val label: String, val description: String? = null, val error: String? = null)

enum class ArcStepperOrientation { Horizontal, Vertical }
private enum class StepStatus { Complete, Current, Upcoming, Error }
private enum class GlyphKind { Number, Check, Error }

private val MarkerSize = 28.dp
private val Halo = 4.dp
private val CheckPath = PathParser().parsePathString("M5.5 12.5l4.25 4.25L18.5 8").toPath()
private val AlertPath = PathParser().parsePathString("M12 6.75v6.5").toPath()

/**
 * Port of registry/components/stepper. Connectors fill on a spring from the step just finished, one after another when
 * progress jumps; the number gives way to a check that draws itself, and the ring grows out from behind the next disc
 * once the fill arrives. Horizontal steppers narrower than 30rem keep only the markers and name the current step below.
 */
@Composable
fun ArcStepper(
    steps: List<ArcStep>,
    current: Int,
    modifier: Modifier = Modifier,
    orientation: ArcStepperOrientation = ArcStepperOrientation.Horizontal,
    onStepSelect: ((Int) -> Unit)? = null,
    detailsCurrentOnly: Boolean = false,
    compact: Boolean = false,
    completeLabel: String = "All steps complete",
) {
    val reduced = ArcTheme.reducedMotion
    val count = steps.size
    val active = current.coerceIn(0, count)
    // Where progress came from, so a jump across several steps fills or drains its connectors in turn.
    val travel = remember { intArrayOf(active, active) }
    if (travel[0] != active) { travel[1] = travel[0]; travel[0] = active }
    val from = travel[1]
    val gap = ArcMotion.Stagger.line
    fun delayAt(i: Int): Int = when {
        reduced -> 0
        active > from -> if (i >= from && i < active) (i - from) * gap else 0
        else -> if (i >= active && i < from) (from - 1 - i) * gap else 0
    }
    val ringDelay = if (reduced) 0 else max(0, abs(active - from) - 1) * gap + 120
    val vertical = orientation == ArcStepperOrientation.Vertical

    @Composable
    fun Item(i: Int, showText: Boolean, isLast: Boolean) {
        val step = steps[i]
        val isCurrent = i == active
        val status = when { step.error != null -> StepStatus.Error; i < active -> StepStatus.Complete; isCurrent -> StepStatus.Current; else -> StepStatus.Upcoming }
        val kind = when { step.error != null -> GlyphKind.Error; i < active -> GlyphKind.Check; else -> GlyphKind.Number }
        val clickable = onStepSelect != null && i < active
        val detail = step.error ?: (if (!detailsCurrentOnly || isCurrent) step.description else null)
        StepItem(
            step, i, status, kind, isCurrent, clickable, detail, vertical, showText, isLast, compact,
            filled = i < active, fillDelay = delayAt(i), glyphDelay = delayAt(i), ringDelay = ringDelay, reduced = reduced,
        ) { onStepSelect?.invoke(i) }
    }

    if (vertical) {
        Column(modifier) { for (i in steps.indices) key(steps[i].id) { Item(i, !compact, i == count - 1) } }
    } else {
        BoxWithConstraints(modifier.fillMaxWidth()) {
            val folded = compact || maxWidth <= 480.dp
            Column {
                // grid-template-columns: repeat(n − 1, minmax(0, 1fr)) auto
                Layout(content = { for (i in steps.indices) key(steps[i].id) { Item(i, !folded, i == count - 1) } }) { ms, cs ->
                    val lastP = ms.last().measure(Constraints(maxWidth = cs.maxWidth))
                    val each = if (ms.size > 1) max(0, (cs.maxWidth - lastP.width) / (ms.size - 1)) else 0
                    val ps = ms.dropLast(1).map { it.measure(Constraints.fixedWidth(each)) } + lastP
                    val h = ps.maxOf { it.height }
                    layout(cs.maxWidth, h) { var x = 0; ps.forEach { it.place(x, 0); x += it.width } }
                }
                if (folded) Column(Modifier.padding(top = ArcSpace.s3)) {
                    val now = steps.getOrNull(active)
                    val c = ArcTheme.colors
                    SwapText(now?.label ?: completeLabel, ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium).copy(lineHeight = 20.sp), c.foreground, reduced)
                    SwapText(now?.error ?: now?.description, detailStyle(), if (now?.error != null) c.danger else c.textMuted, reduced, top = 2.dp)
                }
            }
        }
    }
}

@Composable
private fun detailStyle() = ArcTheme.fonts.body(ArcTextSize.xs)

@Composable
private fun StepItem(
    step: ArcStep, index: Int, status: StepStatus, kind: GlyphKind, isCurrent: Boolean, clickable: Boolean, detail: String?,
    vertical: Boolean, showText: Boolean, isLast: Boolean, compact: Boolean,
    filled: Boolean, fillDelay: Int, glyphDelay: Int, ringDelay: Int, reduced: Boolean, onClick: () -> Unit,
) {
    val c = ArcTheme.colors
    val density = LocalDensity.current
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val hover = hovered && clickable
    val fill = remember { Animatable(if (filled) 1f else 0f) }
    LaunchedEffect(filled, reduced) {
        val t = if (filled) 1f else 0f
        if (reduced) fill.snapTo(t) else fill.animateTo(t, delayed(fillDelay, ArcMotion.Spring.smooth.spec(.001f)))
    }
    val connector = if (isLast) Modifier else Modifier.drawBehind {
        val m = MarkerSize.toPx(); val halo = Halo.toPx(); val s1 = ArcSpace.s1.toPx(); val two = 2.dp.toPx()
        val (x, y, w, h) = if (vertical) listOf(m / 2 - two / 2, m + halo + two, two, size.height - (m + halo + two) - (halo + two))
        else listOf(m + halo + s1, m / 2 - two / 2, size.width - (m + halo + s1) - (halo + s1), two)
        if (w <= 0f || h <= 0f) return@drawBehind
        val r = androidx.compose.ui.geometry.CornerRadius(two / 2)
        drawRoundRect(c.border, Offset(x, y), androidx.compose.ui.geometry.Size(w, h), r)
        val f = fill.value.coerceAtLeast(0f)
        if (f > 0f) {
            // The fill scales inside the clipped track, so its ends stay square against it once it overruns.
            clipPath(Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(x, y, x + w, y + h, r)) }) {
                if (vertical) drawRoundRect(c.accent, Offset(x, y), androidx.compose.ui.geometry.Size(w, h * f), r)
                else drawRoundRect(c.accent, Offset(x, y), androidx.compose.ui.geometry.Size(w * f, h), r)
            }
        }
    }
    val itemPad = when {
        isLast -> Modifier
        vertical -> Modifier.padding(bottom = if (compact) ArcSpace.s6 else ArcSpace.s5)
        else -> Modifier.padding(end = ArcSpace.s4)
    }
    val press by rememberPressScale(source, PressSpec.css(.92f), enabled = clickable)
    val head = Modifier
        .hoverable(source, enabled = clickable)
        .clickable(source, indication = null, enabled = clickable, role = Role.Button, onClick = onClick)
    val std = if (reduced) snap<Color>() else ArcMotion.tween(ArcMotion.Duration.standard)
    val labelColor by animateColorAsState(
        when { hover -> c.foreground; status == StepStatus.Complete -> c.textSecondary; status == StepStatus.Current || status == StepStatus.Error -> c.foreground; else -> c.textMuted }, std,
    )
    val marker = @Composable { Marker(index + 1, kind, status, isCurrent, hover, press, glyphDelay, ringDelay, reduced) }
    val text = @Composable {
        Column(if (vertical) Modifier.padding(top = 4.dp) else Modifier) {
            ArcText(step.label, style = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium).copy(lineHeight = 20.sp), color = labelColor)
            SwapText(detail, detailStyle(), if (step.error != null) c.danger else c.textMuted, reduced, top = 2.dp)
        }
    }
    Box(connector.then(itemPad)) {
        if (vertical) Row(head) {
            marker()
            if (showText) Box(Modifier.padding(start = ArcSpace.s3)) { text() }
        } else Column(head) {
            marker()
            if (showText) Box(Modifier.padding(top = ArcSpace.s3)) { text() }
        }
    }
}

@Composable
private fun Marker(number: Int, kind: GlyphKind, status: StepStatus, current: Boolean, hover: Boolean, press: Float, glyphDelay: Int, ringDelay: Int, reduced: Boolean) {
    val c = ArcTheme.colors
    val std = if (reduced) snap<Color>() else ArcMotion.tween(ArcMotion.Duration.standard)
    val error = status == StepStatus.Error
    val bg by animateColorAsState(when (status) {
        StepStatus.Complete -> if (hover) c.accentStrong else c.accent
        StepStatus.Error -> mixOklab(c.danger, c.surface, if (hover) .18f else .10f)
        else -> c.surface
    }, std)
    val ring by animateColorAsState(when (status) {
        StepStatus.Complete -> if (hover) c.accentStrong else c.accent
        StepStatus.Current -> c.accent
        StepStatus.Error -> c.danger
        StepStatus.Upcoming -> c.borderStrong
    }, std)
    val ringW by animateDpAsState(if (status == StepStatus.Current || error) 1.5.dp else 1.dp, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.standard))
    val fg by animateColorAsState(when (status) {
        StepStatus.Complete -> c.accentForeground
        StepStatus.Current -> c.foreground
        StepStatus.Error -> c.danger
        StepStatus.Upcoming -> c.textMuted
    }, std)
    val haloColor by animateColorAsState(if (error) c.danger.copy(alpha = .16f) else c.accentSubtle, std)
    Box(Modifier.size(MarkerSize), contentAlignment = Alignment.Center) {
        val state = remember { MutableTransitionState(current) }
        state.targetState = current
        AnimatedVisibility(state, enter = EnterTransition.None, exit = ExitTransition.None) {
            val m = presence(
                MotionFrame(alpha = 0f, scale = .6f), MotionFrame(alpha = 0f, scale = .6f),
                if (reduced) MotionSpecs.Instant else MotionSpecs(delayed(ringDelay, ArcMotion.tween(ArcMotion.Duration.fast)), delayed(ringDelay, ArcMotion.Spring.snappy.spec())),
                if (reduced) MotionSpecs.Instant else MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast)),
            )
            Box(m.requiredSize(MarkerSize + Halo * 2).background(haloColor, CircleShape))
        }
        Box(
            Modifier
                .graphicsLayer { scaleX = press; scaleY = press }
                .size(MarkerSize)
                .background(bg, CircleShape)
                .border(ringW, ring, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            PopSwap(kind, alignment = Alignment.Center) { k -> Glyph(k, number, fg, glyphDelay, reduced) }
        }
    }
}

@Composable
private fun androidx.compose.animation.AnimatedVisibilityScope.Glyph(kind: GlyphKind, number: Int, color: Color, delay: Int, reduced: Boolean) {
    val from = MotionFrame(alpha = 0f, scale = .5f, blur = ArcMotion.Blur.subtle.dp)
    val m = presence(
        from, from,
        if (reduced) MotionSpecs.Instant else MotionSpecs(delayed(delay, ArcMotion.tween(ArcMotion.Duration.fast)), delayed(delay, ArcMotion.Spring.snappy.spec()), delayed(delay, ArcMotion.tween(ArcMotion.Duration.fast))),
        if (reduced) MotionSpecs.Instant else MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast)),
    )
    when (kind) {
        GlyphKind.Number -> ArcText(
            "$number", m,
            style = ArcTheme.fonts.body(ArcTextSize.xs, FontWeight.Medium).copy(lineHeight = 1.em, fontFeatureSettings = "tnum"), color = color,
        )
        else -> {
            val draw = remember { Animatable(if (reduced) 1f else 0f) }
            val dot = remember { Animatable(if (reduced) 1f else 0f) }
            LaunchedEffect(Unit) {
                launch { draw.animateTo(1f, delayed(delay + 40, ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter))) }
                launch { dot.animateTo(1f, delayed(delay + 160, ArcMotion.Spring.snappy.spec())) }
            }
            val path = if (kind == GlyphKind.Check) CheckPath else AlertPath
            val measure = remember(kind) { PathMeasure().apply { setPath(path, false) } }
            Canvas(m.size(14.dp)) {
                val s = size.width / 24f
                scale(s, s, pivot = Offset.Zero) {
                    val part = Path(); measure.getSegment(0f, measure.length * draw.value, part, true)
                    drawPath(part, color, style = Stroke(2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    if (kind == GlyphKind.Error) drawCircle(color, 1.4f * dot.value, Offset(12f, 17.4f))
                }
            }
        }
    }
}

/** Text that rises in with a small blur when it changes; its slot springs to the new height so steps below ease down. */
@Composable
private fun SwapText(text: String?, style: androidx.compose.ui.text.TextStyle, color: Color, reduced: Boolean, top: Dp = 0.dp) {
    val density = LocalDensity.current
    val em = with(density) { style.fontSize.toDp() }
    val h = remember { Animatable(-1f) }
    val scope = rememberCoroutineScope()
    val armed = remember { arrayOf<String?>(text) }
    val changed = armed[0] != text
    Box(Modifier.layout { m, cs ->
        val p = m.measure(cs)
        val target = p.height.toFloat()
        if (h.value < 0f || reduced) scope.launch { h.snapTo(target) }
        else if (h.targetValue != target) {
            if (changed || h.isRunning) scope.launch { h.animateTo(target, ArcMotion.Spring.smooth.spec(.5f)) } else scope.launch { h.snapTo(target) }
        }
        armed[0] = text
        val shown = if (h.value < 0f) p.height else h.value.roundToInt()
        layout(p.width, shown) { p.place(0, 0) }
    }) {
        PopSwap(text) { t ->
            if (t != null) ArcText(t, textSwap(em, reduced).padding(top = top), style = style, color = color)
        }
    }
}
