package arc.compose.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import arc.compose.color.mixOklab
import arc.compose.components.fields.ArcFieldMessage
import arc.compose.components.fields.WordExit
import arc.compose.motion.ArcMotion
import arc.compose.motion.ArcSpring
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.gradientMask
import arc.compose.motion.motionFrame
import arc.compose.motion.presence
import arc.compose.theme.ArcControlHeight
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.math.sign

enum class ArcNumberFieldSize(val height: Dp, val step: Dp, val inset: Dp, val text: TextUnit, val width: Dp) {
    Sm(ArcControlHeight.sm, 28.dp, 3.dp, ArcTextSize.sm, 164.dp),
    Md(ArcControlHeight.md, 34.dp, 3.dp, ArcTextSize.base, 196.dp),
    Lg(ArcControlHeight.lg, 40.dp, 4.dp, ArcTextSize.lg, 228.dp),
}

private const val SCRUB_PX = 6f
private const val HOLD_DELAY = 400L
private const val HOLD_FASTEST = 40.0
private const val LIMIT_PUSH = 240L
private const val LIMIT_HINT_MS = 1500L
private const val UNDER_WARN_MS = 700L
private const val PUSH_WINDOW = 700L
private const val PUSH_GAIN = .22f
private const val PUSH_CAP = 4
private const val BUMP_VELOCITY = 130f

private fun nowMs() = NumberClock.origin.elapsedNow().inWholeMilliseconds
private object NumberClock { val origin = kotlin.time.TimeSource.Monotonic.markNow() }

private fun decimalsOf(v: Double): Int {
    if (v == floor(v)) return 0
    val s = v.toString()
    return if ('E' in s || 'e' in s) 6 else s.substringAfter('.', "").length
}

/** en-US with a fixed number of fraction digits and optional grouping, like Intl.NumberFormat. */
fun formatNumberEnUs(v: Double, decimals: Int, grouping: Boolean = true): String {
    val neg = v < 0
    val scale = 10.0.pow(decimals)
    val total = (abs(v) * scale).roundToLong()
    val int = (total / scale.toLong()).toString()
    val frac = if (decimals > 0) (total % scale.toLong()).toString().padStart(decimals, '0') else ""
    val grouped = if (!grouping) int else int.reversed().chunked(3).joinToString(",").reversed()
    return (if (neg && total != 0L) "-" else "") + grouped + if (decimals > 0) ".$frac" else ""
}

private val EaseOutCss = androidx.compose.animation.core.CubicBezierEasing(0f, 0f, .58f, 1f)

private fun rubber(distance: Float, limit: Float = 10f) = sign(distance) * (1 - 1 / (abs(distance) * .55f / limit + 1)) * limit

/**
 * Port of registry/components/number-field. A bounded number with odometer digits: buttons and arrow keys repeat and speed up
 * while held, PageUp and PageDown take large steps, Home and End jump to the limits, and [scrub] lets the label be dragged.
 * Typing edits a plain draft that applies live while valid. A press past a limit strains the value toward it and springs home.
 */
@Composable
fun ArcNumberField(
    label: String,
    value: Double,
    onValueChange: (Double) -> Unit,
    modifier: Modifier = Modifier,
    min: Double = 0.0,
    max: Double = 9007199254740991.0,
    step: Double = 1.0,
    largeStep: Double? = null,
    description: String? = null,
    disabled: Boolean = false,
    prefix: ((Double) -> String)? = null,
    suffix: ((Double) -> String)? = null,
    scrub: Boolean = false,
    fractionDigits: Int? = null,
    grouping: Boolean = true,
    size: ArcNumberFieldSize = ArcNumberFieldSize.Md,
    limitHint: Boolean = true,
    limitText: ((edge: Int, limit: Double) -> String)? = null,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val stepV = if (step > 0) step else 1.0
    val base = if (min.isFinite()) min else 0.0
    val decimals = fractionDigits ?: max(decimalsOf(stepV), decimalsOf(base))
    fun fmt(v: Double) = formatNumberEnUs(v, decimals, grouping)
    fun round(v: Double) = (v * 10.0.pow(decimals)).let { kotlin.math.round(it) / 10.0.pow(decimals) }.let { if (it == 0.0) 0.0 else it }
    fun clamp(v: Double) = v.coerceIn(min, max)
    fun snapGrid(v: Double) = round(base + kotlin.math.round((v - base) / stepV) * stepV)
    fun stepFrom(from: Double, steps: Int): Double {
        val index = (from - base) / stepV
        return round(base + ((if (steps > 0) floor(index + 1e-7) else ceil(index - 1e-7)) + steps) * stepV)
    }
    fun spoken(v: Double) = ((prefix?.invoke(v) ?: "") + fmt(v) + (suffix?.invoke(v) ?: "")).trim()
    fun parse(text: String): Double? {
        val n = text.replace(",", "").replace(Regex("[^\\d.-]"), "")
        if (!n.any { it.isDigit() }) return null
        return n.toDoubleOrNull()
    }

    val latest = remember { doubleArrayOf(value) }
    latest[0] = value
    var editing by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf(TextFieldValue("")) }
    val editStart = remember { doubleArrayOf(value) }
    var pressed by remember { mutableIntStateOf(0) }
    var scrubbing by remember { mutableStateOf(false) }
    var pushed by remember { mutableIntStateOf(0) }
    var underWarn by remember { mutableStateOf(false) }
    var strainEdge by remember { mutableIntStateOf(0) }
    val effort = remember { longArrayOf(0, 0, 0) } // edge, count, at
    val bumpY = remember { Animatable(0f) }
    val scrubX = remember { Animatable(0f) }
    val shiftX = remember { Animatable(0f) }
    val shake = remember { listOf(Animatable(0f), Animatable(0f)) } // minus, plus
    val jobs = remember { arrayOfNulls<Job>(4) } // hold, pushed, under, strain

    val typed = if (editing) parse(draft.text) else null
    val shown = typed ?: value
    val trail = remember { doubleArrayOf(shown, 1.0) }
    if (trail[0] != shown) { trail[1] = if (shown > trail[0]) 1.0 else -1.0; trail[0] = shown }
    val direction = trail[1].toInt()

    fun strain(edge: Int, source: String) {
        val now = nowMs()
        effort[1] = if (effort[0] == edge.toLong() && now - effort[2] < PUSH_WINDOW) effort[1] + 1 else 1
        effort[0] = edge.toLong(); effort[2] = now
        strainEdge = edge
        jobs[3]?.cancel(); jobs[3] = scope.launch { delay(420); strainEdge = 0 }
        if (!reduced) {
            val k = ArcMotion.Spring.morph
            val v = -edge * BUMP_VELOCITY * (1 + min(effort[1].toInt() - 1, PUSH_CAP) * PUSH_GAIN)
            scope.launch { bumpY.animateTo(0f, k.spec(), initialVelocity = with(density) { v.dp.toPx() }) }
            if (source == "button" || source == "key") {
                val a = shake[if (edge > 0) 1 else 0]
                scope.launch {
                    a.snapTo(0f)
                    a.animateTo(0f, keyframes {
                        durationMillis = 320
                        0f at 0 using EaseOutCss; -2.5f at 64 using EaseOutCss; 2.5f at 128 using EaseOutCss
                        -1.5f at 192 using EaseOutCss; 1f at 256 using EaseOutCss
                    })
                }
            }
        }
        if (limitHint) {
            pushed = edge
            jobs[1]?.cancel(); jobs[1] = scope.launch { delay(LIMIT_HINT_MS); pushed = 0 }
        }
    }

    fun commitValue(next: Double, source: String): Boolean {
        if (!next.isFinite()) return false
        val clamped = clamp(next)
        val limit = sign(next - clamped).toInt()
        if (limit != 0 && source != "scrub") strain(limit, source)
        if (clamped == latest[0]) return false
        latest[0] = clamped
        onValueChange(clamped)
        return true
    }
    fun nudge(toward: Int, steps: Int, source: String) = commitValue(stepFrom(latest[0], toward * steps), source)

    fun clearUnder() { jobs[2]?.cancel(); underWarn = false }
    fun commitDraft() {
        if (!editing) return
        editing = false
        clearUnder()
        parse(draft.text)?.let { commitValue(snapGrid(it), "type") }
    }
    fun stopHold() { jobs[0]?.cancel(); jobs[0] = null; pressed = 0 }
    fun startHold(toward: Int, amount: Double, source: String) {
        stopHold()
        commitDraft()
        val steps = max(1, kotlin.math.round(amount / stepV).toInt())
        if (source == "button") pressed = toward
        val first = nudge(toward, steps, source)
        jobs[0] = scope.launch {
            delay(if (first) HOLD_DELAY else LIMIT_PUSH + 120)
            var count = 0
            while (true) {
                val moved = nudge(toward, steps, source)
                delay(if (moved) max(HOLD_FASTEST, 150 * .86.pow(++count)).toLong() else LIMIT_PUSH)
            }
        }
    }

    val inputSource = remember { MutableInteractionSource() }
    val focused by inputSource.collectIsFocusedAsState()
    val focus = remember { FocusRequester() }
    val controlSource = remember { MutableInteractionSource() }
    val controlHovered by controlSource.collectIsHoveredAsState()
    val labelSource = remember { MutableInteractionSource() }
    val labelHovered by labelSource.collectIsHoveredAsState()

    val outside = when {
        typed == null -> 0
        typed > max -> 1
        typed < min && underWarn -> -1
        else -> 0
    }
    val noteEdge = if (limitHint) (if (outside != 0) outside else pushed) else 0
    val noteLimit = if (noteEdge > 0) max else min
    val noteText = when {
        noteEdge == 0 -> ""
        limitText != null -> limitText(noteEdge, noteLimit)
        else -> "${if (noteEdge > 0) "Max" else "Min"} ${spoken(noteLimit)}"
    }
    val limitColor = mixOklab(c.warning, c.foreground, if (c.isDark) .88f else .72f)

    val fast = if (reduced) snap<Color>() else ArcMotion.tween(ArcMotion.Duration.fast)
    val borderTarget = when {
        outside != 0 && focused -> mixOklab(c.warning, c.border, .80f)
        outside != 0 -> mixOklab(c.warning, c.border, .55f)
        scrubbing || focused -> c.foreground
        !disabled && (controlHovered || (scrub && labelHovered)) -> c.borderStrong
        else -> c.border
    }
    val border by animateColorAsState(borderTarget, fast)
    val bg by animateColorAsState(
        when { outside != 0 -> mixOklab(c.warning, c.surface, .05f); disabled -> c.surfaceMuted; else -> c.surface },
        if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.standard),
    )
    val alpha by animateFloatAsState(if (disabled) .5f else 1f, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))

    val textStyle = ArcTheme.fonts.body(size.text, FontWeight.Medium).copy(fontFeatureSettings = "tnum")
    val em = with(density) { size.text.toDp() }
    val groupLeft = remember { floatArrayOf(Float.NaN) }

    Column(modifier) {
        // The label row matches the control's width, so the limit note sits over the stepper it answers.
        Row(Modifier.widthIn(max = size.width).width(size.width).padding(bottom = ArcSpace.s2), verticalAlignment = Alignment.Bottom) {
            val labelStyle = ArcTheme.fonts.body(if (size == ArcNumberFieldSize.Sm) ArcTextSize.xs else ArcTextSize.sm, FontWeight.Medium)
            val drag = remember { floatArrayOf(0f, 0f, 0f) } // x, from, active
            ArcText(
                label,
                Modifier.weight(1f, fill = false)
                    .hoverable(labelSource, enabled = scrub && !disabled)
                    .then(if (!scrub || disabled) Modifier else Modifier.pointerInput(min, max, stepV) {
                        awaitPointerEventScope {
                            while (true) {
                                val down = awaitPointerEvent()
                                if (down.type != PointerEventType.Press) continue
                                commitDraft()
                                drag[0] = down.changes.first().position.x; drag[1] = latest[0].toFloat(); drag[2] = 0f
                                val from = latest[0]
                                while (true) {
                                    val e = awaitPointerEvent()
                                    val ch = e.changes.first()
                                    if (e.type == PointerEventType.Release || !ch.pressed) break
                                    val dx = (ch.position.x - drag[0]) / density.density
                                    if (drag[2] == 0f) { if (abs(dx) < 3) continue; drag[2] = 1f; scrubbing = true }
                                    ch.consume()
                                    val travel = dx / SCRUB_PX
                                    val steps = travel.toInt()
                                    commitValue(if (steps != 0) stepFrom(from, steps) else from, "scrub")
                                    val raw = from + travel * stepV
                                    val over = if (raw > max) (raw - max) / stepV * SCRUB_PX else if (raw < min) (raw - min) / stepV * SCRUB_PX else 0.0
                                    val px = if (reduced) 0f else with(density) { rubber(over.toFloat()).dp.toPx() }
                                    scope.launch { scrubX.snapTo(px) }
                                }
                                if (drag[2] != 0f) {
                                    scrubbing = false
                                    scope.launch { if (reduced) scrubX.snapTo(0f) else scrubX.animateTo(0f, ArcMotion.Spring.snappy.spec()) }
                                } else focus.requestFocus()
                            }
                        }
                    }),
                style = labelStyle, color = c.foreground,
            )
            Box(Modifier.weight(1f))
            LimitNote(noteEdge, noteText, limitColor, reduced)
        }

        Row(
            Modifier
                .widthIn(max = size.width).width(size.width)
                .heightIn(min = size.height)
                .alpha(alpha)
                .hoverable(controlSource, enabled = !disabled)
                .background(bg, RoundedCornerShape(ArcRadius.control))
                .border(1.dp, border, RoundedCornerShape(ArcRadius.control))
                .padding(size.inset + 1.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepButton(-1, label, size, disabled, shown <= min, pressed == -1, strainEdge == -1, limitColor, shake[0], reduced,
                onPress = { startHold(-1, stepV, "button") }, onRelease = { stopHold() })
            Box(Modifier.width(2.dp))
            Box(
                Modifier.weight(1f).heightIn(min = size.step)
                    .pointerInput(disabled) {
                        awaitPointerEventScope {
                            while (true) {
                                val e = awaitPointerEvent()
                                if (e.type == PointerEventType.Release && !disabled && !editing) {
                                    focus.requestFocus()
                                    val t = fmt(latest[0]); draft = TextFieldValue(t, TextRange(0, t.length))
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    Modifier
                        .onGloballyPositioned {
                            // The group glides back to centre when typing changes its width, instead of hopping half a character per key.
                            val left = it.positionInRoot().x - scrubX.value - shiftX.value
                            val prev = groupLeft[0]
                            groupLeft[0] = left
                            if (!prev.isNaN() && editing && abs(prev - left) >= .5f) {
                                val d = prev - left
                                scope.launch {
                                    shiftX.snapTo(shiftX.value + d)
                                    if (reduced) shiftX.snapTo(0f) else shiftX.animateTo(0f, ArcMotion.Spring.morph.spec())
                                }
                            }
                        }
                        .graphicsLayer { translationX = scrubX.value + shiftX.value; translationY = bumpY.value },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val affixStyle = textStyle.copy(fontWeight = FontWeight.Normal)
                    AffixText(prefix?.invoke(shown) ?: "", direction, affixStyle, c.textSecondary, em, reduced)
                    Box(contentAlignment = Alignment.CenterStart) {
                        val digitColor = if (reduced && strainEdge != 0) limitColor else c.foreground
                        if (editing) ArcText(draft.text, style = textStyle, color = c.foreground, maxLines = 1)
                        else OdometerDigits(fmt(shown), direction, textStyle, digitColor, em, reduced, instant = false)
                        CompositionLocalProvider(LocalTextSelectionColors provides TextSelectionColors(c.foreground, c.foreground.copy(alpha = .16f))) {
                            BasicTextField(
                                value = if (editing) draft else draft.copy(text = fmt(value)).let { if (focused) it else TextFieldValue(fmt(value)) },
                                onValueChange = { tf ->
                                    val allowed = Regex("[^0-9,${if (decimals > 0) "." else ""}${if (min < 0) "\\-" else ""}]")
                                    val next = tf.text.replace(allowed, "")
                                    if (!editing) {
                                        if (next == fmt(value)) { draft = tf.copy(text = next); return@BasicTextField }
                                        editStart[0] = value
                                    }
                                    draft = TextFieldValue(next, TextRange(min(tf.selection.start, next.length), min(tf.selection.end, next.length)))
                                    editing = true
                                    val parsed = parse(next)
                                    if (parsed != null && parsed >= min && parsed <= max && snapGrid(parsed) == parsed) commitValue(parsed, "type")
                                    clearUnder()
                                    if (parsed != null && parsed < min) jobs[2] = scope.launch { delay(UNDER_WARN_MS); underWarn = true }
                                },
                                modifier = Modifier
                                    .matchParentSize()
                                    .layout { m, cs ->
                                        val extra = em.roundToPx()
                                        val p = m.measure(cs.copy(minWidth = cs.minWidth + extra, maxWidth = cs.maxWidth + extra))
                                        layout(cs.minWidth, cs.minHeight) { p.place(0, 0) }
                                    }
                                    .focusRequester(focus)
                                    .onFocusChanged { if (!it.isFocused) { stopHold(); commitDraft() } }
                                    .semantics { contentDescription = "$label ${spoken(value)}" }
                                    .onPreviewKeyEvent { e ->
                                        val large = largeStep ?: (stepV * 10)
                                        val move = when (e.key) {
                                            Key.DirectionUp -> 1 to (if (e.isShiftPressed) large else stepV)
                                            Key.DirectionDown -> -1 to (if (e.isShiftPressed) large else stepV)
                                            Key.PageUp -> 1 to large
                                            Key.PageDown -> -1 to large
                                            else -> null
                                        }
                                        if (move != null) {
                                            if (e.type == KeyEventType.KeyDown) { if (jobs[0] == null) startHold(move.first, move.second, "key") } else stopHold()
                                            return@onPreviewKeyEvent true
                                        }
                                        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                        when {
                                            !editing && e.key == Key.MoveHome && min.isFinite() -> { commitValue(min, "key"); true }
                                            !editing && e.key == Key.MoveEnd && max < 9007199254740991.0 -> { commitValue(max, "key"); true }
                                            e.key == Key.Enter -> {
                                                if (editing) commitDraft() else { val t = fmt(value); draft = TextFieldValue(t, TextRange(0, t.length)) }
                                                true
                                            }
                                            e.key == Key.Escape && editing -> { editing = false; clearUnder(); commitValue(editStart[0], "type"); true }
                                            else -> false
                                        }
                                    },
                                enabled = !disabled,
                                textStyle = textStyle.copy(color = Color.Transparent),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = if (decimals > 0) KeyboardType.Decimal else KeyboardType.Number),
                                interactionSource = inputSource,
                                cursorBrush = SolidColor(c.foreground),
                            )
                        }
                    }
                    AffixText(suffix?.invoke(shown) ?: "", direction, affixStyle, c.textSecondary, em, reduced)
                }
            }
            Box(Modifier.width(2.dp))
            StepButton(1, label, size, disabled, shown >= max, pressed == 1, strainEdge == 1, limitColor, shake[1], reduced,
                onPress = { startHold(1, stepV, "button") }, onRelease = { stopHold() })
        }
        ArcFieldMessage(description, c.textMuted, WordExit(140, ArcMotion.Ease.standard), modifier = Modifier.widthIn(max = size.width))
    }
}

/** The limit note rises in from the side it guards (up for a maximum, down for a minimum) and fades out in place. */
@Composable
private fun LimitNote(edge: Int, text: String, color: Color, reduced: Boolean) {
    val state = remember { MutableTransitionState(edge != 0) }
    state.targetState = edge != 0
    val held = remember { mutableStateOf(text to edge) }
    if (edge != 0) held.value = text to edge
    val style = ArcTheme.fonts.body(ArcTextSize.xs, FontWeight.Medium).copy(fontFeatureSettings = "tnum")
    val em = with(LocalDensity.current) { style.fontSize.toDp() }
    AnimatedVisibility(state, enter = EnterTransition.None, exit = ExitTransition.None) {
        val (t, e) = held.value
        val m = if (reduced) presence(
            MotionFrame(alpha = 0f), MotionFrame(alpha = 0f),
            MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant, ArcMotion.Ease.standard)),
        ) else presence(
            MotionFrame(alpha = 0f, y = em * (e * .45f), blur = ArcMotion.Blur.subtle.dp), MotionFrame(alpha = 0f),
            MotionSpecs(ArcMotion.tween(ArcMotion.Duration.fast), ArcMotion.Spring.snappy.spec(), ArcMotion.tween(ArcMotion.Duration.fast)),
            MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.standard)),
        )
        ArcText(t, m, style = style, color = color, maxLines = 1)
    }
}

@Composable
private fun StepButton(
    toward: Int, label: String, size: ArcNumberFieldSize, disabled: Boolean, limit: Boolean, pressed: Boolean, straining: Boolean,
    limitColor: Color, shake: Animatable<Float, *>, reduced: Boolean, onPress: () -> Unit, onRelease: () -> Unit,
) {
    val c = ArcTheme.colors
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val live = !disabled && !limit
    val down = pressed && live
    val bg by animateColorAsState(
        when { down -> mixOklab(c.foreground, c.surface, .10f); hovered && live -> c.surfaceMuted; else -> c.surfaceMuted.copy(alpha = 0f) },
        when { reduced -> tween(ArcMotion.Duration.instant); down -> tween(60, easing = androidx.compose.animation.core.LinearEasing); else -> ArcMotion.tween(ArcMotion.Duration.fast) },
    )
    val fg by animateColorAsState(
        when { limit && straining && !disabled -> limitColor; (down || hovered) && live -> c.foreground; else -> c.textSecondary },
        if (straining || down) tween(60, easing = androidx.compose.animation.core.LinearEasing) else ArcMotion.tween(ArcMotion.Duration.fast),
    )
    val opacity by animateFloatAsState(
        when { disabled -> .35f; limit && straining -> .6f; limit -> .32f; else -> 1f },
        if (straining) tween(60, easing = androidx.compose.animation.core.LinearEasing) else if (reduced) tween(ArcMotion.Duration.instant) else ArcMotion.tween(ArcMotion.Duration.standard),
    )
    val iconScale by animateFloatAsState(
        if (down && !reduced) .82f else 1f,
        if (down) ArcMotion.tween(90) else tween(ArcMotion.Duration.spring, easing = ArcMotion.Ease.spring),
    )
    val radius = ArcRadius.control - size.inset - 1.dp
    Box(
        Modifier
            .size(size.step)
            .alpha(opacity)
            .hoverable(source, enabled = !disabled)
            .background(bg, RoundedCornerShape(radius))
            .semantics { contentDescription = "${if (toward > 0) "Increase" else "Decrease"} $label" }
            .then(if (disabled) Modifier else Modifier.pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent()
                        when (e.type) {
                            PointerEventType.Press -> onPress()
                            PointerEventType.Release, PointerEventType.Exit -> onRelease()
                        }
                    }
                }
            }),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.graphicsLayer { translationX = shake.value * density; scaleX = iconScale; scaleY = iconScale }) {
            ArcIconView(if (toward > 0) ArcIcon.Plus else ArcIcon.Minus, size = 16.dp, color = fg, strokeWidth = 1.75f)
        }
    }
}

/** Prefix and suffix characters are keyed by position, so "seat" → "seats" only opens the new "s" and the rest holds still. */
@Composable
private fun AffixText(text: String, direction: Int, style: TextStyle, color: Color, em: Dp, reduced: Boolean) {
    val keys = text.mapIndexed { i, ch -> "$i:$ch" }
    SlotRow(keys, direction, reduced, em) { k, m -> ArcText(k.substringAfter(':'), m, style = style, color = color, maxLines = 1) }
}

/**
 * Columns that open their width while they rise in the direction of change and close on a spring that never passes zero.
 * Scale and opacity ride the same spring as width, so a digit grows with its slot instead of landing on its neighbours.
 */
@Composable
private fun SlotRow(keys: List<String>, direction: Int, reduced: Boolean, em: Dp, content: @Composable (String, Modifier) -> Unit) {
    val known = remember { mutableStateOf(keys) }
    val order = known.value.filter { it !in keys }.let { gone ->
        val r = keys.toMutableList(); known.value.forEachIndexed { i, k -> if (k in gone) r.add(min(i, r.size), k) }; r
    }.also { known.value = it }
    val first = remember { booleanArrayOf(true) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        for (k in order) key(k) {
            val present = k in keys
            val st = remember { MutableTransitionState(first[0]) }
            st.targetState = present
            val morph = ArcMotion.Spring.morph
            AnimatedVisibility(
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
                    MotionSpecs(morph.spec(), morph.spec(), ArcMotion.tween(300, ArcMotion.Ease.standard)),
                    MotionSpecs(ArcMotion.tween(ArcMotion.Duration.instant), ArcMotion.Spring.smooth.spec(), ArcMotion.tween(ArcMotion.Duration.instant)),
                )
                content(k, m)
            }
        }
    }
    first[0] = false
}

/** Splits a formatted number into columns keyed by place value, so 9 → 10 keeps the ones column the ones column. */
private fun numberParts(text: String): List<Pair<String, Char>> {
    var place = text.substringBefore('.').count { it.isDigit() }
    var fraction = 0
    var afterDecimal = false
    return text.map { ch ->
        when {
            ch.isDigit() && !afterDecimal -> "i${--place}" to ch
            ch.isDigit() -> "f${fraction++}" to ch
            ch == '.' -> { afterDecimal = true; "d" to ch }
            ch == ',' -> "g$place" to ch
            ch == '-' -> "m" to ch
            else -> "x$ch" to ch
        }
    }
}

@Composable
private fun OdometerDigits(text: String, direction: Int, style: TextStyle, color: Color, em: Dp, reduced: Boolean, instant: Boolean) {
    val parts = numberParts(text)
    val byKey = remember { mutableMapOf<String, Char>() }
    parts.forEach { byKey[it.first] = it.second }
    SlotRow(parts.map { it.first }, direction, reduced || instant, em) { k, m ->
        val ch = byKey[k] ?: ' '
        if (ch.isDigit()) NumberWheel(ch - '0', direction, style, color, em, reduced || instant, m)
        else ArcText(ch.toString(), m, style = style, color = color, maxLines = 1)
    }
}

/** An odometer wheel. It turns the way the whole number moved, wraps 9 → 0, and retargets mid spin when steps arrive quickly. */
@Composable
private fun NumberWheel(digit: Int, direction: Int, style: TextStyle, color: Color, em: Dp, reduced: Boolean, modifier: Modifier) {
    val position = remember { Animatable(digit.toFloat()) }
    val state = remember { intArrayOf(digit, digit) }
    if (state[0] != digit) {
        var delta = if (direction > 0) (digit - state[0] + 10) % 10 else -((state[0] - digit + 10) % 10)
        // More than half a turn takes the short way, so a big clamp never spins.
        if (abs(delta) > 5) delta -= sign(delta.toFloat()).toInt() * 10
        state[1] += delta
        state[0] = digit
    }
    val target = state[1]
    LaunchedEffect(target) { if (reduced) position.snapTo(target.toFloat()) else position.animateTo(target.toFloat(), ArcMotion.Spring.snappy.spec(.002f)) }
    val feather = em * .2f
    val fpx = with(LocalDensity.current) { feather.toPx() }
    Box(
        modifier
            .layout { m, cs ->
                val p = m.measure(cs); val f = feather.roundToPx()
                layout(p.width, max(0, p.height - 2 * f)) { p.place(0, -f) }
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
