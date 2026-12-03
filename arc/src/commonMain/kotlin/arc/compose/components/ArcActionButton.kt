package arc.compose.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import arc.compose.motion.ArcMotion
import arc.compose.motion.ArcSpring
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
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
import arc.compose.theme.boxShadow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class ArcActionState { Idle, Pending, Success }

private val ActionCheckPath = PathParser().parsePathString("M4 12l5 5L20 6").toPath()
private val WidthSpring = ArcSpring.visual(.24f)

/**
 * Port of registry/components/action-button: a primary button that runs an async action and reports it in place.
 * The label crossfades (Saving, Saved) while the width follows without overshoot; the arrow leaves in the direction
 * of the action, a spinner holds while pending and a tick draws itself on success, then the button resets.
 */
@Composable
fun ArcActionButton(
    label: String,
    onAction: suspend () -> Unit,
    modifier: Modifier = Modifier,
    successLabel: String = "Saved",
    pendingLabel: String = "Saving",
    resetAfterMs: Int = 2400,
    disabled: Boolean = false,
    onActionError: (Throwable) -> Unit = {},
) {
    var state by remember { mutableStateOf(ArcActionState.Idle) }
    var run by remember { mutableStateOf(0) }
    LaunchedEffect(run) {
        if (run == 0) return@LaunchedEffect
        state = ArcActionState.Pending
        try {
            onAction()
            state = ArcActionState.Success
            if (resetAfterMs > 0) { frameDelay(resetAfterMs.toLong()); state = ArcActionState.Idle }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            state = ArcActionState.Idle
            onActionError(e)
        }
    }
    ArcActionButtonView(state, label, { if (state != ArcActionState.Pending) run++ }, modifier, successLabel, pendingLabel, disabled)
}

/** The stateless face of [ArcActionButton], for callers that own the state. */
@Composable
fun ArcActionButtonView(
    state: ArcActionState,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    successLabel: String = "Saved",
    pendingLabel: String = "Saving",
    disabled: Boolean = false,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val pending = state == ArcActionState.Pending
    val text = when (state) { ArcActionState.Pending -> pendingLabel; ArcActionState.Success -> successLabel; else -> label }
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val shadow by animateFloatAsState(if (hovered && !disabled) 1f else 0f, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    val opacity by animateFloatAsState(if (disabled && !pending) .7f else 1f, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    val press = remember { Animatable(1f) }
    val widthPx = remember { intArrayOf(0) }
    LaunchedEffect(source, reduced, disabled, pending) {
        source.interactions.collect {
            if (reduced || disabled || pending) return@collect
            when (it) {
                is androidx.compose.foundation.interaction.PressInteraction.Press ->
                    launch { press.animateTo(if (widthPx[0] / density.density > 220) .985f else .97f, ArcMotion.tween(ArcMotion.Duration.instant, ArcMotion.Ease.standard)) }
                is androidx.compose.foundation.interaction.PressInteraction.Release, is androidx.compose.foundation.interaction.PressInteraction.Cancel ->
                    launch { press.animateTo(1f, ArcMotion.Spring.snappy.spec()) }
            }
        }
    }
    val shape = RoundedCornerShape(ArcRadius.control)
    val style = ArcTheme.fonts.control(ArcTextSize.sm, FontWeight.Medium)

    // The label frame springs to the new text's width with no overshoot, clipping only while it moves.
    val measurer = rememberTextMeasurer()
    val textW = measurer.measure(text, style, maxLines = 1, softWrap = false).size.width.toFloat()
    val labelW = remember { Animatable(textW) }
    val lastText = remember { arrayOf(text) }
    LaunchedEffect(text, textW) {
        val morph = lastText[0] != text && !reduced
        lastText[0] = text
        if (morph) labelW.animateTo(textW, WidthSpring.spec(.5f)) else labelW.snapTo(textW)
    }

    Box(
        modifier
            .layout { m, cs -> val p = m.measure(cs); widthPx[0] = p.width; layout(p.width, p.height) { p.place(0, 0) } }
            .graphicsLayer { scaleX = press.value; scaleY = press.value; alpha = opacity }
            .boxShadow(ArcTheme.shadows.resting.scaled(shadow), shape)
            .background(c.foreground, shape)
            .border(1.dp, c.foreground, shape)
            .hoverable(source, !disabled)
            .clickable(source, indication = null, enabled = !disabled, role = Role.Button) { onClick() }
            .semantics {
                contentDescription = label
                stateDescription = when (state) { ArcActionState.Pending -> pendingLabel; ArcActionState.Success -> successLabel; else -> "" }
            }
            .defaultMinSize(minHeight = ArcControlHeight.md)
            .padding(horizontal = ArcSpace.s5 + 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ArcSpace.s2)) {
            Box(
                Modifier
                    .layout { m, _ ->
                        val p = m.measure(Constraints())
                        layout(labelW.value.roundToInt(), p.height) { p.place(0, 0) }
                    }
                    .drawWithContent {
                        if (!labelW.isRunning) drawContent()
                        else {
                            val em = style.fontSize.toPx()
                            clipRect(-.3f * em, -.6f * em, size.width, size.height + .6f * em) { this@drawWithContent.drawContent() }
                        }
                    },
            ) {
                // One crossfade: the old text fades out fast while the new one fades in, both from the start edge.
                AnimatedContent(
                    text,
                    transitionSpec = { EnterTransition.None togetherWith ExitTransition.None using null },
                    contentAlignment = Alignment.CenterStart,
                ) { t ->
                    val m = if (reduced) presence(
                        MotionFrame.Rest, MotionFrame(alpha = 0f), MotionSpecs.Instant, MotionSpecs.Instant,
                    ) else presence(
                        MotionFrame(alpha = 0f, y = 2.dp), MotionFrame(alpha = 0f),
                        MotionSpecs.all(tween(160, easing = ArcMotion.Ease.enter)), MotionSpecs.all(tween(100, easing = ArcMotion.Ease.standard)),
                    )
                    ArcText(t, m, style = style, color = c.background, maxLines = 1)
                }
            }
            Box(Modifier.size(17.dp), contentAlignment = Alignment.Center) {
                AnimatedContent(
                    state,
                    transitionSpec = { EnterTransition.None togetherWith ExitTransition.None using null },
                    contentAlignment = Alignment.Center,
                ) { s ->
                    val arrow = s == ArcActionState.Idle
                    val iconSpecs = MotionSpecs(ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.enter), ArcMotion.Spring.snappy.spec(), ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.enter))
                    val out = MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.standard))
                    val m = when {
                        reduced -> presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)))
                        // The arrow leaves in the direction of the action and returns from behind once the button resets.
                        arrow -> presence(MotionFrame(alpha = 0f, x = (-6).dp, blur = ArcMotion.Blur.subtle.dp), MotionFrame(alpha = 0f, x = 8.dp, blur = ArcMotion.Blur.subtle.dp), iconSpecs, out)
                        else -> presence(MotionFrame(alpha = 0f, scale = .6f, blur = ArcMotion.Blur.subtle.dp), MotionFrame(alpha = 0f, scale = .6f, blur = ArcMotion.Blur.subtle.dp), iconSpecs, out)
                    }
                    Box(m.size(17.dp), contentAlignment = Alignment.Center) {
                        when (s) {
                            ArcActionState.Pending -> ActionSpinner(c.background, reduced)
                            ArcActionState.Success -> ActionCheck(c.background, reduced)
                            else -> ArcIconView(ArcIcon.ArrowRight, size = 17.dp, color = c.background)
                        }
                    }
                }
            }
        }
    }
}

/** A 16dp ring with one side open, turning every 700ms. */
@Composable
private fun ActionSpinner(color: Color, reduced: Boolean) {
    val rotation = if (reduced) 0f else {
        val t = rememberInfiniteTransition("spinner")
        t.animateFloat(0f, 360f, infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Restart), "turn").value
    }
    Canvas(Modifier.size(ArcSpace.s4).graphicsLayer { rotationZ = rotation }) {
        val stroke = 1.5.dp.toPx()
        drawArc(color, startAngle = 45f, sweepAngle = 270f, useCenter = false,
            topLeft = Offset(stroke / 2, stroke / 2),
            size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke), style = Stroke(stroke))
    }
}

/** The success tick draws itself from its short stroke, the way a hand would write it. */
@Composable
private fun ActionCheck(color: Color, reduced: Boolean) {
    val draw = remember { Animatable(if (reduced) 1f else 0f) }
    val alpha = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        launch { draw.animateTo(1f, tween(ArcMotion.Duration.standard, 50, ArcMotion.Ease.enter)) }
        launch { alpha.animateTo(1f, tween(50, 50, androidx.compose.animation.core.CubicBezierEasing(.25f, .1f, .25f, 1f))) }
    }
    val measure = remember { PathMeasure().apply { setPath(ActionCheckPath, false) } }
    Canvas(Modifier.size(17.dp)) {
        val part = Path(); measure.getSegment(0f, measure.length * draw.value, part, true)
        scale(size.width / 24f, size.width / 24f, pivot = Offset.Zero) {
            drawPath(part, color, alpha = alpha.value, style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
