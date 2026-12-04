package arc.compose.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isAltPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import arc.compose.color.animateCssColorAsState
import arc.compose.motion.ArcMotion
import arc.compose.motion.ArcSpring
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.PressSpec
import arc.compose.motion.SpringValue
import arc.compose.motion.presence
import arc.compose.motion.rememberPressScale
import arc.compose.theme.ArcControlHeight
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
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
import kotlin.math.sign

/** What produced a scrub input value: a label drag, a typed entry, an arrow key, or a double click reset. */
enum class ArcScrubSource { Scrub, Type, Key, Reset }

/** [source] produced the change; [unit] is the unit in effect after it. */
data class ArcScrubDetails(val source: ArcScrubSource, val unit: String)

enum class ArcScrubInputSize(val height: Dp, val radius: Dp, val text: TextUnit) {
    Sm(30.dp, 9.dp, ArcTextSize.xs),
    Md(ArcControlHeight.sm, ArcRadius.control - 6.dp, ArcTextSize.sm),
}

/** Movement before a press on the label becomes a scrub, and the most pixels the field strains past a limit. */
private const val SLOP = 3f
private const val STRAIN = 12f
private const val OVERSHOOT_CAP = 90f
private const val DOUBLE_CLICK_MS = 500L
private val Settle = ArcSpring.visual(.34f)
private val Shake = ArcSpring.visual(.3f)

/** Decimal places of a number as JavaScript's String() would print it. */
private fun scrubDecimalsOf(v: Double): Int {
    if (v == floor(v)) return 0
    val s = v.toString()
    val e = s.indexOfFirst { it == 'E' || it == 'e' }
    if (e >= 0) {
        val exp = s.substring(e + 1).toInt()
        val mantissa = s.substring(0, e).substringAfter('.', "").trimEnd('0').length
        return max(0, mantissa - exp)
    }
    return s.substringAfter('.', "").length
}

/** JavaScript's Math.round (half up) to [places] decimals. */
private fun roundTo(v: Double, places: Int): Double { val f = 10.0.pow(places); return floor(v * f + .5) / f }

/** Like `String(roundTo(value, places))`, with -0 printed as 0. */
fun formatScrubValue(value: Double, places: Int): String {
    val r = roundTo(value, places)
    if (r == 0.0) return "0"
    if (r == floor(r) && abs(r) < 1e15) return r.toLong().toString()
    return r.toString()
}

/** A typed value and the unit it carried, if any. */
data class ArcScrubParsed(val value: Double, val unit: String?)

private val ScrubToken = Regex("\\d*\\.?\\d+(?:e[+-]?\\d+)?|[a-z%°]+|[-+*/()]|\\S", RegexOption.IGNORE_CASE)
private val ScrubWord = Regex("^[a-z%°]+$", RegexOption.IGNORE_CASE)
private val ScrubNumber = Regex("^\\d*\\.?\\d+")

/** Evaluates + - * / and parentheses over numbers that may carry a unit. Returns null for anything else, or for an unknown unit. */
fun evaluateScrubExpression(text: String, units: List<String>): ArcScrubParsed? {
    val source = text.trim().replace(",", ".").replace(Regex("[×x](?=\\s*[\\d(.])", RegexOption.IGNORE_CASE), "*").replace("÷", "/").replace("−", "-")
    if (source.isEmpty()) return null
    val tokens = ScrubToken.findAll(source).map { it.value }.toList()
    if (tokens.isEmpty()) return null
    var index = 0
    var unit: String? = null
    var bad = false
    val known = units.map { it.lowercase() }
    fun peek() = tokens.getOrNull(index)
    lateinit var sum: () -> Double
    fun primary(): Double {
        val token = tokens.getOrNull(index++)
        if (token == "(") { val inner = sum(); if (tokens.getOrNull(index++) != ")") bad = true; return inner }
        if (token == "-") return -primary()
        if (token == "+") return primary()
        if (token == null || !ScrubNumber.containsMatchIn(token)) { bad = true; return 0.0 }
        val number = token.toDoubleOrNull() ?: run { bad = true; 0.0 }
        val next = peek()
        if (next != null && ScrubWord.matches(next)) {
            index++
            val word = next.lowercase()
            val alias = if (word == "°") "deg" else if (word == "deg") "°" else word
            val found = if (word in known) known.indexOf(word) else known.indexOf(alias)
            if (found < 0) bad = true else unit = units[found]
        }
        return number
    }
    fun product(): Double {
        var left = primary()
        while (peek() == "*" || peek() == "/") { val op = tokens[index++]; val right = primary(); left = if (op == "*") left * right else left / right }
        return left
    }
    sum = {
        var left = product()
        while (peek() == "+" || peek() == "-") { val op = tokens[index++]; val right = product(); left = if (op == "+") left + right else left - right }
        left
    }
    val value = sum()
    if (bad || index != tokens.size || !value.isFinite()) return null
    return ArcScrubParsed(value, unit)
}

/** iOS style resistance: each extra pixel gives less, and the strain never exceeds [limit]. */
private fun rubber(distance: Float, limit: Float = STRAIN) = sign(distance) * (1f - 1f / (abs(distance) * .55f / limit + 1f)) * limit

private class ScrubDrag(var travel: Float, var raw: Double, val start: Double, var moved: Boolean)

/**
 * A compact number field for inspectors and property panels. Drag the label sideways to scrub the value, or click in and
 * type an exact value. Typed entries accept arithmetic such as `12*2` or `(100-24)/2`, and a unit from [units] such as
 * `50%`. Shift scrubs and steps ten times coarser, Alt ten times finer. At [min] and [max] the field strains past the
 * limit with rubber band resistance and springs back on release. Arrow keys step, Enter commits, Escape restores the last
 * value, and a double click on the label restores [resetValue].
 *
 * [label] is the visible text, or the accessible name when [icon] is given (a 14dp icon then stands in for it).
 * [onValueChange] fires for every change, including each step of a scrub; [onValueCommit] once a change settles.
 * [track] shows how far the value sits between [min] and [max] as a quiet fill, on by default when both limits are set.
 * With [wrap], values wrap from [max] to [min] instead of stopping, as rotation does. With more than one entry in [units],
 * the unit becomes a button that cycles them.
 */
@Composable
fun ArcScrubInput(
    label: String,
    modifier: Modifier = Modifier,
    icon: ArcIcon? = null,
    value: Double? = null,
    defaultValue: Double = 0.0,
    onValueChange: (Double, ArcScrubDetails) -> Unit = { _, _ -> },
    onValueCommit: (Double, ArcScrubDetails) -> Unit = { _, _ -> },
    min: Double = Double.NEGATIVE_INFINITY,
    max: Double = Double.POSITIVE_INFINITY,
    step: Double = 1.0,
    fineStep: Double? = null,
    coarseStep: Double? = null,
    precision: Int? = null,
    pixelsPerStep: Float = 2f,
    wrap: Boolean = false,
    unit: String? = null,
    defaultUnit: String? = null,
    units: List<String>? = null,
    onUnitChange: (String) -> Unit = {},
    resetValue: Double? = null,
    track: Boolean? = null,
    size: ArcScrubInputSize = ArcScrubInputSize.Md,
    disabled: Boolean = false,
) {
    val c = ArcTheme.colors
    val fonts = ArcTheme.fonts
    val reduced = ArcTheme.reducedMotion
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    val fine = fineStep ?: (step / 10)
    val coarse = coarseStep ?: (step * 10)
    val places = precision ?: max(scrubDecimalsOf(step), scrubDecimalsOf(fine))
    val canWrap = wrap && min.isFinite() && max.isFinite() && max > min
    val showTrack = (track ?: true) && min.isFinite() && max.isFinite() && max > min

    var inner by remember { mutableStateOf(defaultValue) }
    val current = value ?: inner
    var innerUnit by remember { mutableStateOf(defaultUnit ?: unit ?: units?.firstOrNull() ?: "") }
    val currentUnit = unit ?: innerUnit
    val unitList = units ?: if (currentUnit.isNotEmpty()) listOf(currentUnit) else emptyList()
    var draft by remember { mutableStateOf<String?>(null) }
    var scrubbing by remember { mutableStateOf(false) }
    var modifierMode by remember { mutableStateOf<String?>(null) }
    var invalid by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    /** :focus-within, which also covers the unit button. */
    var within by remember { mutableStateOf(false) }

    // The latest committed value and unit, read by handlers between recompositions.
    val latest = remember { arrayOf<Any>(current, currentUnit) }
    latest[0] = current; latest[1] = currentUnit
    val dragRef = remember { arrayOfNulls<ScrubDrag>(1) }
    val jobs = remember { arrayOfNulls<Job>(1) }
    val lastTap = remember { longArrayOf(Long.MIN_VALUE / 2) }

    /** Strain past a limit in dp: positive past max, negative past min. It drives the shell stretch and the value's lean. */
    val strain = remember { SpringValue(0f) }
    val fraction = if (showTrack) ((current - min) / (max - min)).coerceIn(0.0, 1.0).toFloat() else 0f
    val fill = remember { SpringValue(fraction) }
    // The fill follows a drag 1:1 and glides to typed or stepped values.
    LaunchedEffect(fraction) {
        if (fill.value == fraction && !fill.isAnimating) return@LaunchedEffect
        if (reduced || dragRef[0]?.moved == true) fill.jump(fraction)
        else fill.animateTo(scope, fraction, ArcMotion.Spring.smooth.spec())
    }

    fun emit(next: Double, source: ArcScrubSource, commit: Boolean, nextUnit: String = latest[1] as String) {
        if (next != latest[0] as Double) {
            latest[0] = next; latest[1] = nextUnit
            if (value == null) inner = next
            onValueChange(next, ArcScrubDetails(source, nextUnit))
        }
        if (commit) onValueCommit(next, ArcScrubDetails(source, nextUnit))
    }

    fun constrain(next: Double): Double {
        val rounded = roundTo(next, places)
        if (canWrap) { val span = max - min; return roundTo(((rounded - min) % span + span) % span + min, places) }
        return rounded.coerceIn(min, max)
    }

    /** A velocity kick on the strain: the field leans toward the push and springs home. */
    fun bump(direction: Int, kind: ArcSpring = Settle) {
        if (reduced) return
        strain.animateTo(scope, 0f, kind.spec(), initialVelocity = direction * 260f)
    }

    fun flagInvalid() {
        invalid = true
        jobs[0]?.cancel()
        jobs[0] = scope.launch { delay(900); invalid = false }
        bump(-1, Shake)
    }

    fun commitDraft(text: String? = draft): Boolean {
        draft = null
        if (text == null) return true
        val cur = latest[0] as Double
        if (text.trim() == formatScrubValue(cur, places)) return true
        val parsed = evaluateScrubExpression(text, unitList)
        if (parsed == null) { flagInvalid(); return false }
        var nextUnit = latest[1] as String
        if (parsed.unit != null && parsed.unit != nextUnit) {
            nextUnit = parsed.unit
            if (unit == null) innerUnit = nextUnit
            onUnitChange(nextUnit)
        }
        val next = constrain(parsed.value)
        if (!canWrap && (parsed.value > max || parsed.value < min)) bump(if (parsed.value > max) 1 else -1)
        emit(next, ArcScrubSource.Type, true, nextUnit)
        return true
    }

    fun stepBy(direction: Int, shift: Boolean, alt: Boolean) {
        val amount = if (shift) coarse else if (alt) fine else step
        val base = latest[0] as Double
        if (!canWrap && ((direction > 0 && base >= max) || (direction < 0 && base <= min))) { bump(direction); return }
        // Coarse steps land on the coarse grid, so 13 with Shift goes to 20, not 23.
        val snapped = if (shift) (if (direction > 0) floor(base / amount + 1e-9) + 1 else ceil(base / amount - 1e-9) - 1) * amount else base + direction * amount
        emit(constrain(snapped), ArcScrubSource.Key, true)
    }

    fun endScrub(cancel: Boolean) {
        val state = dragRef[0] ?: return
        dragRef[0] = null
        scrubbing = false
        modifierMode = null
        if (!state.moved) return
        if (cancel) emit(state.start, ArcScrubSource.Scrub, true)
        else onValueCommit(latest[0] as Double, ArcScrubDetails(ArcScrubSource.Scrub, latest[1] as String))
        if (reduced) strain.jump(0f) else strain.animateTo(scope, 0f, Settle.spec())
    }

    // ---- Text field state ----
    val shown = draft ?: formatScrubValue(current, places)
    var field by remember { mutableStateOf(TextFieldValue(shown)) }
    val selectAll = remember { booleanArrayOf(false) }
    if (field.text != shown) field = TextFieldValue(shown, if (selectAll[0] || focused) TextRange(0, shown.length) else TextRange(shown.length))
    val focus = remember { FocusRequester() }
    fun selectAllNow() { field = field.copy(selection = TextRange(0, field.text.length)) }

    // ---- States ----
    val rootSrc = remember { MutableInteractionSource() }
    val handleSrc = remember { MutableInteractionSource() }
    val rootHover by rootSrc.collectIsHoveredAsState()
    val handleHover by handleSrc.collectIsHoveredAsState()
    val hoverOk = rootHover && !disabled
    val borderTarget = when {
        hoverOk && within -> c.borderStrong
        hoverOk -> c.border
        invalid -> c.danger
        scrubbing || within -> c.borderStrong
        else -> c.borderStrong.copy(alpha = 0f)
    }
    val fast = tween<Float>(ArcMotion.Duration.fast, easing = ArcMotion.Ease.standard)
    val borderColor by animateCssColorAsState(borderTarget, fast)
    val shellBg by animateCssColorAsState(if (within) c.surface else c.surfaceMuted, fast)
    val handleColor by animateCssColorAsState(if (handleHover || scrubbing) c.foreground else c.textMuted, fast)
    val fillColor = c.foreground.copy(alpha = if (scrubbing) .1f else .06f)
    val radius = size.radius
    val bodyStyle = fonts.body(size.text)

    Box(
        modifier.then(Modifier.fillMaxWidth()).height(size.height)
            .then(if (disabled) Modifier.alpha(.5f) else Modifier)
            .hoverable(rootSrc)
            .onFocusChanged { within = it.hasFocus },
    ) {
        // The shell is a separate layer behind the row so it can strain past a limit without stretching the text.
        Box(
            Modifier.matchParentSize()
                .graphicsLayer {
                    val s = strain.value.dp.toPx()
                    scaleX = 1f + abs(s) / max(1f, this.size.width)
                    transformOrigin = TransformOrigin(if (strain.value >= 0f) 0f else 1f, .5f)
                }
                .drawBehind {
                    val r = radius.toPx()
                    val bw = 1.dp.toPx()
                    drawRoundRect(shellBg, cornerRadius = CornerRadius(r))
                    if (showTrack) {
                        // overflow: hidden clips the fill to the padding box, inside the border.
                        val clip = Path().apply { addRoundRect(RoundRect(bw, bw, this@drawBehind.size.width - bw, this@drawBehind.size.height - bw, CornerRadius(max(0f, r - bw)))) }
                        clipPath(clip) { drawRect(fillColor, Offset(bw, bw), Size((this.size.width - 2 * bw) * fill.value, this.size.height - 2 * bw)) }
                    }
                    if (borderColor.alpha > 0f) drawRoundRect(borderColor, Offset(bw / 2, bw / 2), Size(this.size.width - bw, this.size.height - bw), CornerRadius(r - bw / 2), style = Stroke(bw))
                },
        )
        Row(Modifier.fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
            // The label is the grab area.
            Box(
                Modifier.fillMaxHeight().widthIn(min = 30.dp).padding(start = 10.dp, end = 4.dp)
                    .hoverable(handleSrc)
                    .semantics { contentDescription = label }
                    .pointerInput(disabled, places, step, fine, coarse, min, max, canWrap, pixelsPerStep, reduced) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (disabled || dragRef[0] != null) return@awaitEachGesture
                            if (down.type == PointerType.Mouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
                            down.consume()
                            if (draft != null) commitDraft()
                            val start = latest[0] as Double
                            val state = ScrubDrag(0f, start, start, false)
                            dragRef[0] = state
                            var lastX = down.position.x
                            var released = false
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) { released = true; ch.consume(); break }
                                val dx = (ch.position.x - lastX) / density
                                lastX = ch.position.x
                                ch.consume()
                                if (dx == 0f) continue
                                state.travel += dx
                                if (!state.moved) {
                                    if (abs(state.travel) < SLOP) continue
                                    state.moved = true
                                    if (focused) focusManager.clearFocus()
                                    scrubbing = true
                                }
                                val shift = ev.keyboardModifiers.isShiftPressed
                                val alt = ev.keyboardModifiers.isAltPressed
                                val amount = if (shift) coarse else if (alt) fine else step
                                val mode = if (shift) "coarse" else if (alt) "fine" else null
                                if (mode != modifierMode) modifierMode = mode
                                state.raw += (dx / pixelsPerStep) * amount
                                if (!canWrap) {
                                    val perPx = amount / pixelsPerStep
                                    val over = if (state.raw > max) (state.raw - max) / perPx else if (state.raw < min) (state.raw - min) / perPx else 0.0
                                    // Cap the stored overshoot so reversing starts moving the value again after a short relax.
                                    if (abs(over) > OVERSHOOT_CAP) state.raw = (if (over > 0) max else min) + sign(over) * OVERSHOOT_CAP * perPx
                                    strain.jump(if (reduced) 0f else rubber(over.toFloat().coerceIn(-OVERSHOOT_CAP, OVERSHOOT_CAP)))
                                }
                                val snapped = floor(state.raw / amount + .5) * amount
                                val next = constrain(snapped)
                                if (next != latest[0] as Double) emit(next, ArcScrubSource.Scrub, false)
                            }
                            val moved = state.moved
                            endScrub(false)
                            if (released && !moved && !disabled) {
                                // A click without a drag focuses the field and selects it; a second one soon after resets.
                                val now = down.uptimeMillis
                                if (now - lastTap[0] < DOUBLE_CLICK_MS && resetValue != null) {
                                    lastTap[0] = Long.MIN_VALUE / 2
                                    emit(constrain(resetValue), ArcScrubSource.Reset, true)
                                } else lastTap[0] = now
                                selectAll[0] = true
                                focus.requestFocus()
                                selectAllNow()
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (icon != null) ArcIconView(icon, size = 14.dp, color = handleColor)
                else ArcText(label, style = bodyStyle.copy(fontWeight = FontWeight.Medium), color = handleColor, maxLines = 1)
            }
            Row(
                Modifier.weight(1f).fillMaxHeight().graphicsLayer { translationX = (strain.value * .5f).dp.toPx() }.padding(end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                CompositionLocalProvider(LocalTextSelectionColors provides TextSelectionColors(c.foreground, c.foreground.copy(alpha = .16f))) {
                    BasicTextField(
                        value = field,
                        onValueChange = { tf ->
                            if (tf.text != field.text) draft = tf.text
                            selectAll[0] = false
                            field = tf
                        },
                        enabled = !disabled,
                        singleLine = true,
                        textStyle = bodyStyle.copy(color = c.foreground, fontFeatureSettings = "tnum"),
                        cursorBrush = SolidColor(c.foreground),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done, autoCorrectEnabled = false),
                        keyboardActions = KeyboardActions(onDone = { commitDraft(); selectAll[0] = true; selectAllNow() }),
                        modifier = Modifier.weight(1f).padding(start = 4.dp)
                            .focusRequester(focus)
                            .onFocusChanged {
                                if (it.isFocused == focused) return@onFocusChanged
                                focused = it.isFocused
                                if (it.isFocused) selectAllNow() else { selectAll[0] = false; commitDraft() }
                            }
                            .semantics { contentDescription = "$label ${formatScrubValue(current, places)}${if (currentUnit.isNotEmpty()) " $currentUnit" else ""}" }
                            .onPreviewKeyEvent { e ->
                                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                when (e.key) {
                                    Key.DirectionUp, Key.DirectionDown -> {
                                        if (draft != null && !commitDraft()) return@onPreviewKeyEvent true
                                        stepBy(if (e.key == Key.DirectionUp) 1 else -1, e.isShiftPressed, e.isAltPressed)
                                        selectAll[0] = true; selectAllNow()
                                        true
                                    }
                                    Key.Enter, Key.NumPadEnter -> { commitDraft(); selectAll[0] = true; selectAllNow(); true }
                                    Key.Escape -> if (draft != null) { draft = null; selectAll[0] = true; true } else false
                                    else -> false
                                }
                            },
                    )
                }
                if (currentUnit.isNotEmpty()) {
                    if (unitList.size > 1) UnitCycle(currentUnit, disabled, reduced) {
                        val next = unitList[(unitList.indexOf(currentUnit) + 1) % unitList.size]
                        if (unit == null) innerUnit = next
                        onUnitChange(next)
                        latest[1] = next
                    }
                    else Box(Modifier.widthIn(min = 18.dp).height(22.dp).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                        ArcText(currentUnit, style = fonts.body(ArcTextSize.xs), color = c.textMuted, maxLines = 1)
                    }
                }
            }
        }
        // The multiplier tag above the field while Shift or Alt changes the scrub step.
        val multiplier = when (modifierMode) {
            "coarse" -> "×${formatScrubValue(coarse / step, 2)}"
            "fine" -> "×${formatScrubValue(fine / step, 3)}"
            else -> null
        }
        val lastMultiplier = remember { arrayOf("") }
        if (multiplier != null) lastMultiplier[0] = multiplier
        AnimatedVisibility(
            multiplier != null, Modifier.layout { m, cs ->
                val p = m.measure(cs.copy(minWidth = 0, minHeight = 0))
                layout(0, 0) { p.place(6.dp.roundToPx(), -p.height - 6.dp.roundToPx()) }
            },
            enter = EnterTransition.None, exit = ExitTransition.None,
        ) {
            val m = presence(
                if (reduced) MotionFrame(alpha = 0f) else MotionFrame(alpha = 0f, y = 4.dp, scale = .96f), MotionFrame(alpha = 0f),
                MotionSpecs.all(if (reduced) tween(ArcMotion.Duration.instant) else ArcMotion.Spring.snappy.spec()),
                MotionSpecs.all(tween(ArcMotion.Duration.instant, easing = ArcMotion.Ease.motionEaseInOut)),
            )
            Box(m.background(c.foreground, ArcRadius.pill).padding(horizontal = 7.dp, vertical = 2.dp).heightIn(min = 16.dp), contentAlignment = Alignment.Center) {
                ArcText(lastMultiplier[0], style = fonts.body(ArcTextSize.xs).copy(lineHeight = ArcTextSize.xs * (16f / 12f), fontFeatureSettings = "tnum"), color = c.background, maxLines = 1)
            }
        }
    }
}

/** The unit as a button that cycles [units]; the new unit rises in while the old one leaves upward. */
@Composable
private fun UnitCycle(unit: String, disabled: Boolean, reduced: Boolean, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val fast = tween<Float>(ArcMotion.Duration.fast, easing = ArcMotion.Ease.standard)
    val on = hovered && !disabled
    val bg by animateCssColorAsState(if (on) c.foreground.copy(alpha = .07f) else c.foreground.copy(alpha = 0f), fast)
    val fg by animateCssColorAsState(if (on) c.foreground else c.textMuted, fast)
    val scale by rememberPressScale(src, PressSpec(.94f, fast, fast), enabled = !disabled)
    // A browser focuses a button on mousedown, which gives the field its focus-within look.
    val focus = remember { FocusRequester() }
    LaunchedEffect(src) { src.interactions.collect { if (it is androidx.compose.foundation.interaction.PressInteraction.Press) runCatching { focus.requestFocus() } } }
    Box(
        Modifier.graphicsLayer { scaleX = scale; scaleY = scale }
            .widthIn(min = 18.dp).height(22.dp)
            .background(bg, RoundedCornerShape(6.dp))
            .hoverable(src, !disabled)
            .focusRequester(focus)
            .focusable(!disabled, src)
            .clickable(src, null, enabled = !disabled, onClick = onClick)
            .semantics { contentDescription = "Unit: $unit. Change unit" }
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        PopSwap(unit, alignment = Alignment.Center) { u ->
            val m = presence(
                if (reduced) MotionFrame(alpha = 0f) else MotionFrame(alpha = 0f, y = 6.dp, blur = 2.dp),
                if (reduced) MotionFrame(alpha = 0f) else MotionFrame(alpha = 0f, y = (-6).dp, blur = 2.dp),
                MotionSpecs.all(if (reduced) tween(ArcMotion.Duration.instant) else ArcMotion.Spring.snappy.spec()),
                MotionSpecs.all(tween(ArcMotion.Duration.instant, easing = ArcMotion.Ease.motionEaseInOut)),
            )
            ArcText(u, m, style = ArcTheme.fonts.control(ArcTextSize.xs, FontWeight.Normal), color = fg, maxLines = 1)
        }
    }
}
