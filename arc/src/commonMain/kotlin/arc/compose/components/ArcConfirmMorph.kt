package arc.compose.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import arc.compose.color.animateCssColorAsState
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.ArcSpring
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.delayed
import arc.compose.motion.motionFrame
import arc.compose.motion.presence
import arc.compose.overlay.DismissOnOutsidePress
import arc.compose.overlay.LocalOverlayHost
import arc.compose.theme.ArcControlHeight
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.time.TimeSource

/** Where the control is in its life: resting, asking, working, finished, or failed. */
enum class ArcConfirmMorphState { Idle, Confirming, Pending, Done, Error }

/** How the question is answered: a press, a press held until the fill completes, or a press followed by a countdown. */
enum class ArcConfirmMode { Press, Hold, Countdown }

/** `Danger` colours the confirm button for destructive answers; `Neutral` uses the accent for reversible ones. */
enum class ArcConfirmTone { Danger, Neutral }

private enum class FaceKey { Idle, Confirming, Counting, Pending, Done, Error }

/** A press this soon after the question appears is the tail of the press that opened it, not an answer. */
private const val ARM_MS = 280

private class FaceEntry(val key: FaceKey, val instant: Boolean, val seq: Int) {
    val gone = Animatable(0f)
    val shown = Animatable(if (instant) 1f else 0f)
    var leaving by mutableStateOf(false)
}

private class WidthSpring {
    var target = 0f
    var auto = true
    var token = 0
    var velocity = 0f
    var job: Job? = null
}

/**
 * Port of registry/components/confirm-morph: a button for destructive or important actions that asks in place. Pressing
 * it morphs the same pill into an inline question with Cancel and Confirm, then a spinner, then a result with Undo. The
 * width springs to each face (with a little life growing, settling shrinking) while the faces crossfade at their natural
 * width against the leading edge, so text never squashes. Escape-free on touch: an outside press or the timeout returns it
 * to rest, and a pointer resting on the control holds the timeout.
 *
 * [onConfirm] and [onUndo] that suspend show the pending face until they return; a thrown exception shows the error face.
 */
@Composable
fun ArcConfirmMorph(
    label: String,
    modifier: Modifier = Modifier,
    icon: ArcIcon? = null,
    prompt: String? = null,
    confirmLabel: String = "Delete",
    cancelLabel: String = "Cancel",
    pendingLabel: String = "Deleting",
    doneLabel: String = "Deleted",
    errorLabel: String = "Couldn’t finish",
    retryLabel: String = "Retry",
    undoLabel: String = "Undo",
    undoingLabel: String = "Restoring",
    tone: ArcConfirmTone = ArcConfirmTone.Danger,
    confirmMode: ArcConfirmMode = ArcConfirmMode.Press,
    holdDurationMs: Int = 1000,
    countdown: Int = 3,
    countdownLabel: String? = null,
    onConfirm: (suspend () -> Unit)? = null,
    onUndo: (suspend () -> Unit)? = null,
    onCancel: () -> Unit = {},
    state: ArcConfirmMorphState? = null,
    defaultState: ArcConfirmMorphState = ArcConfirmMorphState.Idle,
    onStateChange: (ArcConfirmMorphState) -> Unit = {},
    confirmTimeoutMs: Int = 6000,
    resultTimeoutMs: Int = 5000,
    cancelOnOutsidePress: Boolean = true,
    disabled: Boolean = false,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val scope = rememberCoroutineScope()

    var inner by remember { mutableStateOf(defaultState) }
    val current = state ?: inner
    var working by remember { mutableStateOf(false) } // true while the result came from Undo
    var counting by remember { mutableStateOf(false) }
    val faceKey = when (current) {
        ArcConfirmMorphState.Idle -> FaceKey.Idle
        ArcConfirmMorphState.Confirming -> if (counting) FaceKey.Counting else FaceKey.Confirming
        ArcConfirmMorphState.Pending -> FaceKey.Pending
        ArcConfirmMorphState.Done -> FaceKey.Done
        ArcConfirmMorphState.Error -> FaceKey.Error
    }
    val live = remember { arrayOf(current) }
    live[0] = current
    val latestChange by rememberUpdatedState(onStateChange)
    val run = remember { intArrayOf(0) }
    val askedAt = remember { arrayOfNulls<TimeSource.Monotonic.ValueTimeMark>(1) }

    fun go(next: ArcConfirmMorphState) {
        if (next != ArcConfirmMorphState.Confirming) counting = false
        if (next == live[0]) return
        if (next == ArcConfirmMorphState.Confirming) askedAt[0] = TimeSource.Monotonic.markNow()
        if (state == null) inner = next
        live[0] = next
        latestChange(next)
    }
    // A controlled parent can move the state on its own; the countdown never survives that.
    LaunchedEffect(current) { if (current != ArcConfirmMorphState.Confirming) counting = false }
    fun toIdle() { run[0]++; go(ArcConfirmMorphState.Idle) }

    val latestConfirm by rememberUpdatedState(onConfirm)
    val latestUndo by rememberUpdatedState(onUndo)
    fun perform(undo: Boolean) {
        val handler = if (undo) latestUndo else latestConfirm
        val token = ++run[0]
        working = undo
        counting = false
        var finished = false
        // Runs until the handler first suspends; one that never suspends lands straight on the result, as a sync handler does.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            val ok = try { handler?.invoke(); true } catch (e: CancellationException) { throw e } catch (_: Throwable) { false }
            finished = true
            if (token != run[0]) return@launch
            when {
                !ok -> go(ArcConfirmMorphState.Error)
                undo -> go(ArcConfirmMorphState.Idle)
                else -> go(ArcConfirmMorphState.Done)
            }
        }
        if (!finished) go(ArcConfirmMorphState.Pending)
    }
    fun cancel() { onCancel(); toIdle() }

    // The timeout runs as an invisible clock; a pointer resting on the control holds it.
    val rootSource = remember { MutableInteractionSource() }
    val rootHovered by rootSource.collectIsHoveredAsState()
    val hoverState = rememberUpdatedState(rootHovered)
    val timeout = when {
        current == ArcConfirmMorphState.Confirming && !counting -> confirmTimeoutMs
        current == ArcConfirmMorphState.Done || current == ArcConfirmMorphState.Error -> resultTimeoutMs
        else -> 0
    }
    LaunchedEffect(current, timeout) {
        if (timeout <= 0) return@LaunchedEffect
        var elapsed = 0L; var last = -1L
        while (elapsed < timeout) withFrameMillis { t -> if (last >= 0 && !hoverState.value) elapsed += t - last; last = t }
        if (live[0] == ArcConfirmMorphState.Confirming) cancel() else toIdle()
    }

    // Countdown: a short grace period after the answer, drawn as a draining ring and ticking seconds.
    val remaining = remember { Animatable(1f) }
    LaunchedEffect(counting) {
        if (!counting) return@LaunchedEffect
        remaining.snapTo(1f)
        remaining.animateTo(0f, tween(countdown * 1000, easing = LinearEasing))
        perform(false)
    }
    val seconds = maxOf(1, ceil(remaining.value * countdown).toInt())

    // Hold: a solid copy of the button revealed from the left while pressed; it drains back if let go early.
    val hold = remember { Animatable(0f) }
    val holding = remember { arrayOfNulls<Job>(1) }
    fun startHold() {
        if (holding[0] != null) return
        val ms = (holdDurationMs * (1f - hold.value)).roundToInt()
        holding[0] = scope.launch {
            hold.animateTo(1f, tween(ms, easing = LinearEasing))
            holding[0] = null
            perform(false)
        }
    }
    fun releaseHold() {
        val job = holding[0] ?: return
        holding[0] = null
        job.cancel()
        if (hold.value < 1f) scope.launch { hold.animateTo(0f, if (reduced) snap() else ArcSpring.visual(.3f).spec()) }
    }
    LaunchedEffect(current) { if (current != ArcConfirmMorphState.Confirming) { holding[0]?.cancel(); holding[0] = null; hold.snapTo(0f) } }

    fun answer() {
        val at = askedAt[0]
        if (at != null && at.elapsedNow().inWholeMilliseconds < ARM_MS) return
        if (confirmMode == ArcConfirmMode.Countdown) { counting = true; return }
        perform(false)
    }

    // An outside press answers the question with no.
    var rootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val host = LocalOverlayHost.current
    if (current == ArcConfirmMorphState.Confirming && cancelOnOutsidePress) {
        DismissOnOutsidePress({ listOfNotNull(host?.boundsOf(rootCoords)) }) { cancel() }
    }

    // Faces: the current one, plus any still fading out of place.
    val faces = remember { mutableStateListOf(FaceEntry(faceKey, instant = true, seq = 0)) }
    val seq = remember { intArrayOf(0) }
    if (faces.lastOrNull { !it.leaving }?.key != faceKey) {
        faces.filter { !it.leaving }.forEach { it.leaving = true }
        faces.add(FaceEntry(faceKey, instant = false, seq = ++seq[0]))
    }

    val body = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium).copy(lineHeight = 20.sp)
    val tabular = body.copy(fontFeatureSettings = "tnum")
    val pill = RoundedCornerShape(50)
    val height = ArcControlHeight.sm
    val idleDisabled = disabled && current == ArcConfirmMorphState.Idle
    val borderColor by animateCssColorAsState(if (idleDisabled) c.borderSubtle else c.border, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.standard))

    val ws = remember { WidthSpring() }
    val wv = remember { mutableFloatStateOf(0f) }
    val grow: AnimationSpec<Float> = ArcMotion.Spring.morph.spec()
    val shrink: AnimationSpec<Float> = ArcMotion.Spring.smooth.spec()

    @Composable fun FaceContent(entry: FaceEntry) {
        val instant = entry.instant || reduced
        val counter = intArrayOf(0)
        @Composable fun Part(mod: Modifier = Modifier, content: @Composable () -> Unit) {
            val i = counter[0]++
            val appear = remember { Animatable(if (instant) 1f else 0f) }
            LaunchedEffect(Unit) { if (appear.value < 1f) appear.animateTo(1f, delayed(50 + i * ArcMotion.Stagger.item, tween(260, easing = ArcMotion.Ease.enter))) }
            Box(mod.fillMaxHeight().motionFrame({ MotionFrame(alpha = appear.value, blur = (ArcMotion.Blur.soft * (1f - appear.value)).dp) }), contentAlignment = Alignment.Center) { content() }
        }
        val leaving = entry.leaving
        fun guard(action: () -> Unit): () -> Unit = { if (!entry.leaving) action() }
        Row(
            Modifier.height(height).padding(horizontal = if (entry.key == FaceKey.Idle) 0.dp else 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            when (entry.key) {
                FaceKey.Idle -> Part {
                    Trigger(label, icon, disabled || leaving, body, guard { go(ArcConfirmMorphState.Confirming) })
                }
                FaceKey.Confirming -> {
                    Part(Modifier.widthIn(max = 256.dp).padding(start = 12.dp, end = 8.dp)) {
                        ArcText(prompt ?: "$label?", style = tabular, color = c.foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Part { PillButton(cancelLabel, PillKind.Secondary, tone, false, body, guard { cancel() }) }
                    Part {
                        if (confirmMode == ArcConfirmMode.Hold) HoldButton(confirmLabel, tone, body, hold, { if (!entry.leaving) startHold() }, { releaseHold() })
                        else PillButton(confirmLabel, PillKind.Confirm, tone, false, body, guard { answer() })
                    }
                }
                FaceKey.Counting -> {
                    Part(Modifier.padding(start = 12.dp, end = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Ring(remaining.value, if (tone == ArcConfirmTone.Neutral) c.accent else c.danger)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.5.dp)) {
                                ArcText(countdownLabel ?: "$pendingLabel in", style = tabular, color = c.textSecondary, maxLines = 1)
                                Seconds(seconds, tabular, c.foreground, reduced)
                            }
                        }
                    }
                    Part { PillButton(cancelLabel, PillKind.Secondary, tone, false, body, guard { cancel() }) }
                }
                FaceKey.Pending -> Part(Modifier.padding(start = 12.dp, end = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Spinner(c.textSecondary, reduced)
                        ArcText(if (working) undoingLabel else pendingLabel, style = tabular, color = c.textSecondary, maxLines = 1)
                    }
                }
                FaceKey.Done -> {
                    Part(Modifier.padding(start = 12.dp, end = if (onUndo != null) 10.dp else 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DoneCheck(instant)
                            ArcText(doneLabel, style = tabular, color = c.foreground, maxLines = 1)
                        }
                    }
                    if (onUndo != null) Part { PillButton(undoLabel, PillKind.Secondary, tone, true, body, guard { perform(true) }) }
                }
                FaceKey.Error -> {
                    Part(Modifier.padding(start = 12.dp, end = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ArcIconView(ArcIcon.CircleAlert, size = 16.dp, color = c.danger, strokeWidth = 1.75f)
                            ArcText(errorLabel, style = tabular, color = c.foreground, maxLines = 1)
                        }
                    }
                    Part { PillButton(retryLabel, PillKind.Secondary, tone, true, body, guard { perform(working) }) }
                }
            }
        }
    }

    Layout(
        content = {
            faces.forEach { entry ->
                key(entry.seq) {
                    LaunchedEffect(entry.leaving) {
                        if (entry.leaving) {
                            entry.gone.animateTo(1f, if (reduced) tween(100) else ArcMotion.tween(ArcMotion.Duration.instant))
                            faces.remove(entry)
                        } else if (reduced && entry.shown.value < 1f) entry.shown.animateTo(1f, tween(140))
                    }
                    Box(Modifier.motionFrame({
                        val g = entry.gone.value
                        MotionFrame(alpha = (if (reduced) entry.shown.value.let { if (entry.instant) 1f else it } else 1f) * (1f - g), blur = if (reduced) 0.dp else (ArcMotion.Blur.subtle * g).dp)
                    })) { FaceContent(entry) }
                }
            }
        },
        modifier = modifier
            .onGloballyPositioned { rootCoords = it }
            .hoverable(rootSource)
            .then(if (!idleDisabled) Modifier.boxShadow(ArcTheme.shadows.resting, pill) else Modifier)
            .border(1.dp, borderColor, pill)
            .background(c.surfaceRaised, pill)
            .clip(pill),
    ) { measurables, constraints ->
        val h = height.roundToPx()
        val ps = measurables.map { it.measure(Constraints(minHeight = h, maxHeight = h)) }
        val currentIndex = faces.indexOfLast { !it.leaving }.coerceAtLeast(0)
        val natural = ps.getOrNull(currentIndex)?.width?.toFloat() ?: 0f
        if (abs(natural - ws.target) >= .25f) {
            val from = ws.target
            ws.target = natural
            if (from == 0f || reduced) { ws.token++; ws.job?.cancel(); ws.auto = true; ws.velocity = 0f }
            else {
                if (ws.auto) { wv.floatValue = from; ws.velocity = 0f; ws.auto = false }
                val start = wv.floatValue
                ws.job?.cancel()
                val token = ++ws.token
                val spec = if (natural > start) grow else shrink
                ws.job = scope.launch {
                    animate(start, natural, ws.velocity, spec) { v, vel -> wv.floatValue = v; ws.velocity = vel }
                    if (ws.token == token) { ws.auto = true; ws.velocity = 0f }
                }
            }
        }
        val w = (if (ws.auto) natural else wv.floatValue).roundToInt().coerceAtMost(constraints.maxWidth)
        layout(w, h) { ps.forEach { it.place(0, 0) } }
    }
}

private enum class PillKind { Secondary, Confirm }

@Composable
private fun Trigger(label: String, icon: ArcIcon?, disabled: Boolean, style: androidx.compose.ui.text.TextStyle, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val bg by animateCssColorAsState(
        when { disabled -> Color.Transparent; pressed -> mixOklab(c.foreground, Color.Transparent, .09f); hovered -> mixOklab(c.foreground, Color.Transparent, .05f); else -> Color.Transparent },
        if (reduced || pressed) snap() else ArcMotion.tween(ArcMotion.Duration.fast),
    )
    val ink = if (disabled) c.textMuted else c.foreground
    Row(
        Modifier.fillMaxHeight().background(bg, RoundedCornerShape(50))
            .hoverable(source, !disabled)
            .clickable(source, indication = null, enabled = !disabled, role = Role.Button, onClick = onClick)
            .padding(start = 14.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (icon != null) ArcIconView(icon, Modifier.graphicsLayer { alpha = if (disabled) .7f else 1f }, size = 16.dp, color = if (disabled) ink else c.textSecondary, strokeWidth = 1.75f)
        ArcText(label, style = style, color = ink, maxLines = 1)
    }
}

@Composable
private fun PillButton(text: String, kind: PillKind, tone: ArcConfirmTone, strong: Boolean, style: androidx.compose.ui.text.TextStyle, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val neutral = tone == ArcConfirmTone.Neutral
    val (bgTarget, inkTarget) = when (kind) {
        PillKind.Secondary -> when {
            pressed -> mixOklab(c.foreground, Color.Transparent, .11f) to c.foreground
            hovered -> mixOklab(c.foreground, Color.Transparent, .07f) to c.foreground
            else -> Color.Transparent to (if (strong) c.foreground else c.textSecondary)
        }
        PillKind.Confirm -> if (neutral) (if (pressed || hovered) c.accentStrong else c.accent) to c.accentForeground
        else mixOklab(c.danger, Color.Transparent, if (pressed) .22f else if (hovered) .18f else .13f) to c.danger
    }
    val spec: AnimationSpec<Float> = if (reduced || pressed) snap() else ArcMotion.tween(ArcMotion.Duration.fast)
    val bg by animateCssColorAsState(bgTarget, spec)
    val ink by animateCssColorAsState(inkTarget, spec)
    Box(
        Modifier.height(ArcControlHeight.sm - 8.dp).background(bg, RoundedCornerShape(50))
            .hoverable(source).clickable(source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) { ArcText(text, style = style, color = ink, maxLines = 1) }
}

/** The hold-mode confirm: a solid copy of the button, label and all, revealed from the left; the label inverts as the edge passes. */
@Composable
private fun HoldButton(text: String, tone: ArcConfirmTone, style: androidx.compose.ui.text.TextStyle, hold: Animatable<Float, *>, onDown: () -> Unit, onUp: () -> Unit) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    var pressed by remember { mutableStateOf(false) }
    val neutral = tone == ArcConfirmTone.Neutral
    val bgTarget = if (neutral) (if (pressed || hovered) c.accentStrong else c.accent) else mixOklab(c.danger, Color.Transparent, if (pressed) .22f else if (hovered) .18f else .13f)
    val bg by animateCssColorAsState(bgTarget, if (reduced || pressed) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    val ink = if (neutral) c.accentForeground else c.danger
    val fill = if (neutral) c.accentStrong else c.danger
    val fillInk = if (neutral) c.accentForeground else c.background
    val shape = RoundedCornerShape(50)
    Box(
        Modifier.height(ArcControlHeight.sm - 8.dp).clip(shape).background(bg, shape)
            .hoverable(source)
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(); pressed = true; onDown(); waitForUpOrCancellation(); pressed = false; onUp() } }
            .semantics { contentDescription = "$text, press and hold"; },
        contentAlignment = Alignment.Center,
    ) {
        ArcText(text, Modifier.padding(horizontal = 12.dp), style = style, color = ink, maxLines = 1)
        // clip-path: inset(0 (1-v)*100% 0 0 round 999px)
        Box(
            Modifier.matchParentSize().drawWithContent {
                val v = hold.value
                if (v <= 0f) return@drawWithContent
                val w = this.size.width * v
                val r = minOf(this.size.height, w) / 2f
                val path = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, w, this@drawWithContent.size.height, CornerRadius(r))) }
                clipPath(path) { drawRect(fill); this@drawWithContent.drawContent() }
            },
            contentAlignment = Alignment.Center,
        ) { ArcText(text, Modifier.padding(horizontal = 12.dp), style = style, color = fillInk, maxLines = 1) }
    }
}

/** Seconds that swap in place: the old digit fades up and out, the new one rises in. */
@Composable
private fun Seconds(value: Int, style: androidx.compose.ui.text.TextStyle, color: Color, reduced: Boolean) {
    PopSwap(value, alignment = Alignment.Center) { v ->
        val spec = MotionSpecs.all(ArcMotion.tween(220, ArcMotion.Ease.enter))
        ArcText(
            v.toString(),
            presence(
                MotionFrame(alpha = 0f, y = if (reduced) 0.dp else 6.dp, blur = if (reduced) 0.dp else ArcMotion.Blur.subtle.dp),
                MotionFrame(alpha = 0f, y = if (reduced) 0.dp else (-6).dp, blur = if (reduced) 0.dp else ArcMotion.Blur.subtle.dp),
                spec, spec,
            ),
            style = style, color = color, maxLines = 1,
        )
    }
}

/** A ring that drains with the countdown. */
@Composable
private fun Ring(progress: Float, color: Color) {
    val track = ArcTheme.colors.border
    Canvas(Modifier.size(16.dp)) {
        val u = this.size.width / 16f
        val stroke = 1.75f * u
        val r = 6.25f * u
        drawCircle(track, r, center, style = Stroke(stroke))
        if (progress > 0f) drawArc(color, -90f, 360f * progress, false, Offset(center.x - r, center.y - r), Size(2 * r, 2 * r), style = Stroke(stroke, cap = StrokeCap.Round))
    }
}

@Composable
private fun Spinner(color: Color, reduced: Boolean) {
    val t = rememberInfiniteTransition()
    val turn by t.animateFloat(0f, 360f, infiniteRepeatable(tween(if (reduced) 1600 else 700, easing = LinearEasing), RepeatMode.Restart))
    ArcIconView(ArcIcon.LoaderCircle, Modifier.graphicsLayer { rotationZ = turn }, size = 16.dp, color = color, strokeWidth = 1.75f)
}

/** A success disc that pops in with a tick drawing across it. */
@Composable
private fun DoneCheck(instant: Boolean) {
    val c = ArcTheme.colors
    val disc = remember { Animatable(if (instant) 1f else .5f) }
    val discAlpha = remember { Animatable(if (instant) 1f else 0f) }
    val tick = remember { Animatable(if (instant) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (instant) return@LaunchedEffect
        launch { disc.animateTo(1f, ArcMotion.Spring.snappy.spec()) }
        launch { discAlpha.animateTo(1f, tween(120)) }
        launch { tick.animateTo(1f, delayed(140, tween(300, easing = ArcMotion.Ease.enter))) }
    }
    val tickPath = remember { Path().apply { moveTo(5.6f, 9.3f); lineTo(7.8f, 11.4f); lineTo(12.4f, 6.7f) } }
    val measure = remember { PathMeasure().apply { setPath(tickPath, false) } }
    Canvas(Modifier.size(18.dp)) {
        val u = this.size.width / 18f
        scale(disc.value, disc.value, Offset(9f * u, 9f * u)) { drawCircle(c.success, 8f * u, Offset(9f * u, 9f * u), alpha = discAlpha.value) }
        if (tick.value > 0f) {
            val seg = Path()
            measure.getSegment(0f, measure.length * tick.value, seg, true)
            scale(u, u, Offset.Zero) { drawPath(seg, c.background, style = Stroke(1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
        }
    }
}
