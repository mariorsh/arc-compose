package arc.compose.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import arc.compose.color.animateCssColorAsState
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.presence
import arc.compose.motion.textSwap
import arc.compose.theme.ArcControlHeight
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class ArcHoldTone { Accent, Danger, Neutral }

private val HoldCheck = PathParser().parsePathString("M4 12.5l5 5L20 6.5").toPath()

/**
 * Port of registry/components/hold-to-confirm. A button that commits only after it is held: a fill tracks the hold on a
 * linear timeline, letting go early rewinds it on a spring, and finishing morphs the label and icon into a done state.
 * Space and Enter can be held too. [confirmed] controls the done state when set; setting it back to false resets the button.
 */
@Composable
fun ArcHoldToConfirm(
    label: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    confirmedLabel: String = "Done",
    durationMs: Int = 1200,
    icon: ArcIcon = ArcIcon.Trash2,
    tone: ArcHoldTone = ArcHoldTone.Accent,
    confirmed: Boolean? = null,
    disabled: Boolean = false,
    onHoldChange: (Boolean) -> Unit = {},
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val ink = if (tone == ArcHoldTone.Danger) c.danger else c.foreground
    val fillColor = when (tone) { ArcHoldTone.Accent -> c.accent; ArcHoldTone.Danger -> c.danger; ArcHoldTone.Neutral -> c.foreground }
    val onFill = if (tone == ArcHoldTone.Accent) c.accentForeground else c.background
    val borderColor = if (tone == ArcHoldTone.Danger) mixOklab(c.danger, c.border, .32f) else c.borderStrong

    var ownDone by remember { mutableStateOf(false) }
    var completions by remember { mutableIntStateOf(0) }
    val done = confirmed ?: ownDone
    val progress = remember { Animatable(0f) }
    val scale = remember { Animatable(1f) }
    val source = remember { arrayOfNulls<String>(1) }
    val fillJob = remember { arrayOfNulls<Job>(1) }
    val widthPx = remember { intArrayOf(0) }
    val text = if (done) confirmedLabel else label

    fun pressTo(pressed: Boolean) {
        scope.launch {
            if (reduced) scale.snapTo(1f)
            else scale.animateTo(if (!pressed) 1f else if (widthPx[0] / density.density > 220) .985f else .97f, ArcMotion.Spring.snappy.spec())
        }
    }
    fun rewind() {
        fillJob[0]?.cancel()
        fillJob[0] = scope.launch { if (reduced) progress.snapTo(0f) else progress.animateTo(0f, ArcMotion.Spring.smooth.spec(), initialVelocity = 0f) }
    }
    fun stopHolding() { source[0] = null; onHoldChange(false); pressTo(false) }
    fun complete() {
        if (source[0] == null) return
        stopHolding()
        ownDone = true
        completions++
        onConfirm()
    }
    // Starts or resumes the fill from wherever it is, so a quick re-press after letting go carries on instead of starting over.
    fun begin(from: String) {
        if (done || disabled || source[0] != null) return
        source[0] = from
        onHoldChange(true)
        pressTo(true)
        fillJob[0]?.cancel()
        fillJob[0] = scope.launch {
            progress.animateTo(1f, tween(((1 - progress.value) * durationMs).roundToInt(), easing = LinearEasing))
            complete()
        }
    }
    fun release() { if (source[0] == null) return; stopHolding(); rewind() }

    // A reset rewinds the fill as the label morphs back; a confirmation the parent declined rewinds too.
    LaunchedEffect(done, completions) {
        if (source[0] != null) return@LaunchedEffect
        if (done && progress.value < 1f) { fillJob[0]?.cancel(); if (reduced) progress.snapTo(1f) else progress.animateTo(1f, ArcMotion.Spring.smooth.spec()) }
        if (!done && progress.value > 0f) rewind()
    }

    // The label frame springs to the width of new text, so the button morphs instead of snapping.
    val style = ArcTheme.fonts.control(ArcTextSize.sm, FontWeight.Medium)
    val measurer = rememberTextMeasurer()
    val textW = measurer.measure(text, style, maxLines = 1, softWrap = false).size.width
    val labelW = remember { Animatable(textW.toFloat()) }
    val lastText = remember { arrayOf(text) }
    LaunchedEffect(textW, text) {
        val morph = lastText[0] != text && !reduced
        lastText[0] = text
        if (morph) labelW.animateTo(textW.toFloat(), ArcMotion.Spring.morph.spec(.5f)) else labelW.snapTo(textW.toFloat())
    }

    val hoverSource = remember { MutableInteractionSource() }
    val hovered by hoverSource.collectIsHoveredAsState()
    val bg by animateCssColorAsState(
        if (hovered && !disabled && !done) mixOklab(fillColor, c.surface, .06f) else c.surface,
        if (reduced) tween(0) else ArcMotion.tween(ArcMotion.Duration.fast),
    )
    val shape = RoundedCornerShape(ArcRadius.control)
    val seconds = (durationMs / 100) / 10.0

    Box(
        modifier
            .layout { m, cs -> val p = m.measure(cs); widthPx[0] = p.width; layout(p.width, p.height) { p.place(0, 0) } }
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .alpha(if (disabled) .5f else 1f)
            .semantics {
                role = Role.Button
                contentDescription = if (done) text else "$text. Press and hold for ${if (seconds % 1.0 == 0.0) seconds.toInt() else seconds} seconds to confirm."
            }
            .hoverable(hoverSource, !disabled)
            .focusable(!disabled)
            .onKeyEvent { e ->
                if (e.key != Key.Spacebar && e.key != Key.Enter) return@onKeyEvent false
                if (e.type == KeyEventType.KeyDown) begin("key") else if (e.type == KeyEventType.KeyUp && source[0] == "key") release()
                true
            }
            .pointerInput(done, disabled) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent()
                        val p = e.changes.first().position
                        when (e.type) {
                            PointerEventType.Press -> begin("pointer")
                            PointerEventType.Release -> release()
                            PointerEventType.Move -> if (source[0] == "pointer") {
                                // Sliding well off the button cancels, the way a native press does.
                                val slack = 24.dp.toPx()
                                if (p.x < -slack || p.y < -slack || p.x > size.width + slack || p.y > size.height + slack) release()
                            }
                        }
                    }
                }
            }
            .drawWithContent {
                val sw = 1.dp.toPx()
                val r = ArcRadius.control.toPx()
                drawRoundRect(bg, cornerRadius = CornerRadius(r))
                drawRoundRect(borderColor, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), CornerRadius(r - sw / 2), style = Stroke(sw))
                drawContent()
            }
            .defaultMinSize(minHeight = ArcControlHeight.md),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.padding(horizontal = ArcSpace.s5 + 1.dp), contentAlignment = Alignment.Center) {
            HoldFace(icon, text, done, { labelW.value }, ink, reduced)
        }
        // The fill is a second, inverted copy of the face revealed by a clip, so the text flips colour exactly at the edge.
        Box(
            Modifier.matchParentSize().drawWithContent {
                val p = progress.value.coerceIn(0f, 1f)
                if (p <= 0f) return@drawWithContent
                clipRect(right = size.width * p) {
                    drawRoundRect(fillColor, cornerRadius = CornerRadius(ArcRadius.control.toPx()))
                    this@drawWithContent.drawContent()
                }
            },
            contentAlignment = Alignment.Center,
        ) {
            HoldFace(icon, text, done, { labelW.value }, onFill, reduced)
        }
    }
}

@Composable
private fun HoldFace(icon: ArcIcon, text: String, done: Boolean, labelWidth: () -> Float, color: Color, reduced: Boolean) {
    val style = ArcTheme.fonts.control(ArcTextSize.sm, FontWeight.Medium)
    val em = with(LocalDensity.current) { style.fontSize.toDp() }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ArcSpace.s2)) {
        Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
            PopSwap(done, alignment = Alignment.Center) { isDone ->
                val m = if (reduced) presence(
                    MotionFrame(alpha = 0f), MotionFrame(alpha = 0f),
                    MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)),
                ) else presence(
                    MotionFrame(alpha = 0f, scale = .6f, blur = ArcMotion.Blur.subtle.dp), MotionFrame(alpha = 0f, scale = .6f, blur = ArcMotion.Blur.subtle.dp),
                    MotionSpecs(ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.enter), ArcMotion.Spring.snappy.spec(), ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.enter)),
                    MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.standard)),
                )
                Box(m.size(18.dp), contentAlignment = Alignment.Center) {
                    if (isDone) DrawnCheck(color, reduced) else ArcIconView(icon, size = 18.dp, color = color, strokeWidth = 1.75f)
                }
            }
        }
        // Clips the outgoing label while the frame narrows, with room for the rise and the soft blur.
        Box(
            Modifier
                .layout { m, cs ->
                    val p = m.measure(Constraints())
                    val w = labelWidth().roundToInt()
                    layout(w, p.height) { p.place(0, 0) }
                }
                .drawWithContent {
                    val dx = 3.dp.toPx(); val dy = em.toPx() * .6f
                    clipRect(-dx, -dy, size.width + dx, size.height + dy) { this@drawWithContent.drawContent() }
                },
        ) {
            PopSwap(text) { t -> ArcText(t, textSwap(em, reduced), style = style, color = color, maxLines = 1) }
        }
    }
}

/** The tick draws itself from its short stroke, the way a hand would write it. */
@Composable
private fun DrawnCheck(color: Color, reduced: Boolean) {
    val draw = remember { Animatable(if (reduced) 1f else 0f) }
    val alpha = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        launch { draw.animateTo(1f, tween(320, 80, ArcMotion.Ease.enter)) }
        launch { alpha.animateTo(1f, tween(50, 80, androidx.compose.animation.core.CubicBezierEasing(.25f, .1f, .25f, 1f))) }
    }
    val measure = remember { PathMeasure().apply { setPath(HoldCheck, false) } }
    Canvas(Modifier.size(18.dp)) {
        val part = Path(); measure.getSegment(0f, measure.length * draw.value, part, true)
        scale(size.width / 24f, size.width / 24f, pivot = Offset.Zero) {
            drawPath(part, color, alpha = alpha.value, style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
