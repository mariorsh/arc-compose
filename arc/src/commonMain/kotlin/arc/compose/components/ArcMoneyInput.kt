package arc.compose.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import arc.compose.color.animateCssColorAsState
import arc.compose.components.fields.ArcFieldMessage
import arc.compose.components.fields.WordExit
import arc.compose.motion.ArcMotion
import arc.compose.motion.ArcSpring
import arc.compose.motion.MotionFrame
import arc.compose.motion.PressSpec
import arc.compose.motion.SpringValue
import arc.compose.motion.gradientMask
import arc.compose.motion.motionFrame
import arc.compose.motion.rememberPressScale
import arc.compose.overlay.DismissOnOutsidePress
import arc.compose.overlay.LocalOverlayHost
import arc.compose.overlay.Portal
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The amount handed back with each change: the currency, the amount in major units, and the full currency string. */
data class ArcMoneyDetails(val currency: String, val major: Double?, val formatted: String)

private class CurrencyInfo(val code: String, val symbol: String, val prefix: Boolean, val digits: Int, val name: String) {
    private val sep = if (symbol.any { it.isLetter() }) " " else ""
    private fun wrap(n: String) = if (prefix) "$symbol$sep$n" else "$n$sep$symbol"
    fun full(minor: Long): String = wrap(displayOf(fromMinor(minor, digits)))
    fun whole(major: Long): String = wrap(groupInteger(major.toString()))
}

/** What Intl gives en-US with `currencyDisplay: "narrowSymbol"` for the default list. Other codes fall back to the code itself. */
private val knownCurrencies = mapOf(
    "USD" to CurrencyInfo("USD", "$", true, 2, "US Dollar"),
    "EUR" to CurrencyInfo("EUR", "€", true, 2, "Euro"),
    "GBP" to CurrencyInfo("GBP", "£", true, 2, "British Pound"),
    "JPY" to CurrencyInfo("JPY", "¥", true, 0, "Japanese Yen"),
    "CAD" to CurrencyInfo("CAD", "$", true, 2, "Canadian Dollar"),
    "AUD" to CurrencyInfo("AUD", "$", true, 2, "Australian Dollar"),
    "CHF" to CurrencyInfo("CHF", "CHF", true, 2, "Swiss Franc"),
    "INR" to CurrencyInfo("INR", "₹", true, 2, "Indian Rupee"),
    "MXN" to CurrencyInfo("MXN", "$", true, 2, "Mexican Peso"),
    "CNY" to CurrencyInfo("CNY", "¥", true, 2, "Chinese Yuan"),
    "KRW" to CurrencyInfo("KRW", "₩", true, 0, "South Korean Won"),
    "BRL" to CurrencyInfo("BRL", "R$", true, 2, "Brazilian Real"),
)
private fun currencyInfo(code: String) = knownCurrencies[code] ?: CurrencyInfo(code, code, true, 2, code)

private const val MAX_INTEGER_DIGITS = 12
private fun pow10(d: Int): Long { var r = 1L; repeat(d) { r *= 10 }; return r }

/* A draft is the amount as typed in a canonical form: digits with an optional ".", such as "1234.5". */
private fun toMinor(draft: String, digits: Int): Long? {
    if (draft.isEmpty()) return null
    val whole = draft.substringBefore('.')
    val fraction = if ('.' in draft) draft.substringAfter('.') else ""
    return (whole.ifEmpty { "0" }.toLong()) * pow10(digits) + (fraction.padEnd(digits, '0').take(digits).ifEmpty { "0" }.toLong())
}
private fun fromMinor(minor: Long?, digits: Int): String {
    if (minor == null) return ""
    val text = abs(minor).toString().padStart(digits + 1, '0')
    return if (digits > 0) text.dropLast(digits) + "." + text.takeLast(digits) else text
}
private fun settle(draft: String, digits: Int) = if (draft.isEmpty()) "" else fromMinor(toMinor(draft, digits), digits)
private fun convertDraft(draft: String, digits: Int): String {
    if (draft.isEmpty()) return ""
    val whole = draft.substringBefore('.')
    if (digits == 0) return whole.ifEmpty { "0" }
    return if ('.' in draft) "$whole.${draft.substringAfter('.').take(digits)}" else whole
}
private fun groupInteger(whole: String): String {
    val sb = StringBuilder()
    whole.forEachIndexed { i, ch -> if (i > 0 && (whole.length - i) % 3 == 0) sb.append(','); sb.append(ch) }
    return sb.toString()
}
private fun displayOf(draft: String): String {
    if (draft.isEmpty()) return ""
    val whole = draft.substringBefore('.')
    return groupInteger(whole) + if ('.' in draft) "." + draft.substringAfter('.') else ""
}

private class MoneyPart(val key: String, val char: Char, val ghost: Boolean)

/** Columns keyed by place value, so 9 → 10 keeps the ones column the ones column. Missing fraction digits are ghosts that hold their width. */
private fun partsOf(draft: String, digits: Int): List<MoneyPart> {
    val whole = if (draft.isEmpty()) "" else draft.substringBefore('.')
    val fraction = if ('.' in draft) draft.substringAfter('.') else null
    val parts = mutableListOf<MoneyPart>()
    val intDigits = whole.ifEmpty { "0" }
    val ghostInt = whole.isEmpty()
    intDigits.forEachIndexed { i, ch ->
        val place = intDigits.length - 1 - i
        parts += MoneyPart("i$place", ch, ghostInt)
        if (place > 0 && place % 3 == 0) parts += MoneyPart("g$place", ',', ghostInt)
    }
    if (digits > 0) {
        parts += MoneyPart("d", '.', fraction == null)
        for (i in 0 until digits) parts += MoneyPart("f$i", fraction?.getOrNull(i) ?: '0', fraction == null || i >= fraction.length)
    }
    return parts
}

private fun isSignificant(ch: Char) = ch.isDigit() || ch == '.'
private fun positionAfter(text: String, count: Int): Int {
    if (count <= 0) return 0
    var seen = 0
    text.forEachIndexed { i, ch -> if (isSignificant(ch) && ++seen == count) return i + 1 }
    return text.length
}

private class Sanitized(val draft: String, val before: Int)

/** Reads what the field holds into a draft and counts the digits and decimal before the caret, so the caret can return to the same spot. */
private fun sanitize(raw: String, caret: Int, digits: Int): Sanitized? {
    val out = StringBuilder()
    var before = 0
    var dot = false
    raw.forEachIndexed { i, ch ->
        val kept = when {
            ch.isDigit() -> ch
            ch == '.' && digits > 0 && !dot -> { dot = true; '.' }
            else -> null
        }
        if (kept != null) { out.append(kept); if (i < caret) before++ }
    }
    val s = out.toString()
    var whole = s.substringBefore('.')
    val fraction = if ('.' in s) s.substringAfter('.') else null
    val stripped = whole.length - whole.trimStart('0').length
    whole = whole.trimStart('0')
    var shift = -min(stripped, before)
    if (fraction != null && whole.isEmpty()) { whole = "0"; shift += 1 }
    if (fraction == null && whole.isEmpty() && stripped > 0) { whole = "0"; shift += 1 }
    if (fraction != null && fraction.length > digits) return null
    if (whole.length > MAX_INTEGER_DIGITS) return null
    return Sanitized(if (fraction != null) "$whole.$fraction" else whole, max(0, before + shift))
}

private enum class MoneySource { Type, Chip, Key, External }

/** CSS `justify-content: space-between` with `gap`: items wrap once the gap no longer fits, a lone item sits at the start. */
private class SpaceBetweenWithGap(override val spacing: Dp) : Arrangement.Horizontal {
    override fun androidx.compose.ui.unit.Density.arrange(totalSize: Int, sizes: IntArray, layoutDirection: androidx.compose.ui.unit.LayoutDirection, outPositions: IntArray) {
        if (sizes.size <= 1) { if (sizes.isNotEmpty()) outPositions[0] = 0; return }
        val gap = (totalSize - sizes.sum()).toFloat() / (sizes.size - 1)
        var x = 0f
        sizes.forEachIndexed { i, w -> outPositions[i] = x.roundToInt(); x += w + gap }
    }
}

private val GLIDE = ArcSpring.visual(.28f, 0f)
/** A sideways kick when a limit refuses the change: the amount strains toward the press and springs home. */
private val KICK = ArcSpring.visual(.42f, 0f)

/**
 * Port of registry/components/money-input. A currency amount field: digits group as they are typed without moving the caret,
 * the missing cents wait as faint ghosts so the amount never changes width when it settles, long amounts scale down to fit
 * instead of scrolling, and quick add chips and arrow keys roll the digits. Amounts are in minor units, so $12.50 is 1250.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArcMoneyInput(
    label: String,
    modifier: Modifier = Modifier,
    hideLabel: Boolean = false,
    value: Long? = null,
    controlled: Boolean = false,
    defaultValue: Long? = null,
    onValueChange: ((Long?, ArcMoneyDetails) -> Unit)? = null,
    currency: String? = null,
    defaultCurrency: String = "USD",
    onCurrencyChange: ((String) -> Unit)? = null,
    currencies: List<String> = listOf("USD", "EUR", "GBP", "JPY", "CAD", "AUD", "CHF", "INR"),
    min: Long? = null,
    max: Long? = null,
    quickAdd: List<Long> = listOf(10, 50, 100),
    step: Long? = null,
    description: String? = null,
    error: String? = null,
    disabled: Boolean = false,
    height: Dp = 76.dp,
    defaultMenuOpen: Boolean = false,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val host = LocalOverlayHost.current
    val scope = rememberCoroutineScope()
    val isControlled = controlled || value != null

    var innerCurrency by remember { mutableStateOf(defaultCurrency) }
    val code = currency ?: innerCurrency
    val info = currencyInfo(code)
    val stepMinor = if (step != null && step > 0) step else pow10(info.digits)

    var draft by remember { mutableStateOf(fromMinor(if (isControlled) value else defaultValue, info.digits)) }
    val minor = toMinor(draft, info.digits)
    var source by remember { mutableStateOf(MoneySource.External) }
    var direction by remember { mutableIntStateOf(1) }
    var selection by remember { mutableStateOf(TextRange(draft.length)) }
    val seen = remember { arrayOf<Any?>(value) }
    val latest = remember { arrayOf<Long?>(minor) }
    latest[0] = minor
    if (isControlled && seen[0] != value) {
        seen[0] = value
        if (value != minor) {
            direction = if ((value ?: 0) >= (minor ?: 0)) 1 else -1
            source = MoneySource.External
            draft = fromMinor(value, info.digits)
            latest[0] = value
        }
    }

    var focused by remember { mutableStateOf(false) }
    var touched by remember { mutableStateOf(false) }
    var limitFlash by remember { mutableIntStateOf(0) }
    val flashJob = remember { arrayOfNulls<Job>(1) }
    val bumpX = remember { SpringValue(0f) }

    fun money(amount: Long?) = if (amount == null) "" else info.full(amount)
    fun refuse(toward: Int) {
        if (!reduced) bumpX.animateTo(scope, 0f, KICK.spec(), initialVelocity = toward * 160f * density.density)
        limitFlash++
        flashJob[0]?.cancel()
        flashJob[0] = scope.launch { delay(1400); limitFlash = 0 }
    }
    fun emit(next: Long?, nextInfo: CurrencyInfo = info) {
        onValueChange?.invoke(next, ArcMoneyDetails(nextInfo.code, next?.let { it.toDouble() / pow10(nextInfo.digits) }, next?.let { nextInfo.full(it) } ?: ""))
    }
    fun setAmount(nextDraft: String, nextSource: MoneySource) {
        val nextMinor = toMinor(nextDraft, info.digits)
        direction = if ((nextMinor ?: 0) >= (latest[0] ?: 0)) 1 else -1
        source = nextSource
        val before = minor
        draft = nextDraft
        latest[0] = nextMinor
        if (nextMinor != before) emit(nextMinor)
    }
    fun applyRaw(raw: String, caret: Int) {
        val shown = displayOf(draft)
        val result = sanitize(raw, caret, info.digits)
        if (result == null) {
            // A refused keystroke keeps the caret where it was: one significant character before where the edit left it.
            val count = raw.take(caret).count { isSignificant(it) } - 1
            selection = TextRange(positionAfter(shown, max(0, count)))
            return
        }
        val nextMinor = toMinor(result.draft, info.digits)
        if (max != null && nextMinor != null && nextMinor > max) {
            selection = TextRange(positionAfter(shown, max(0, result.before - 1)))
            refuse(1)
            return
        }
        setAmount(result.draft, MoneySource.Type)
        selection = TextRange(positionAfter(displayOf(result.draft), result.before))
    }
    fun nudge(amount: Long, nextSource: MoneySource) {
        val from = latest[0] ?: 0
        val floor = min ?: 0
        val ceiling = max ?: Long.MAX_VALUE
        var next = from + amount
        if (next > ceiling) { if (from >= ceiling) { refuse(1); return }; next = ceiling; refuse(1) }
        if (next < floor) { if (from <= floor && latest[0] != null) { refuse(-1); return }; next = floor }
        setAmount(fromMinor(next, info.digits), nextSource)
        selection = TextRange(displayOf(fromMinor(next, info.digits)).length)
    }

    val display = displayOf(draft)
    val parts = partsOf(draft, info.digits)
    val instant = source == MoneySource.Type

    // Currency menu.
    var menuOpen by remember { mutableStateOf(defaultMenuOpen) }
    var activeCode by remember { mutableStateOf(code) }
    val options = currencies.map { currencyInfo(it) }
    val canSwitch = options.size > 1
    val buttonCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val controlCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var menuCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    fun openMenu() { if (disabled) return; activeCode = code; menuOpen = true }
    fun chooseCurrency(next: CurrencyInfo) {
        menuOpen = false
        if (next.code == code) return
        val nextDraft = if (focused) convertDraft(draft, next.digits) else settle(convertDraft(draft, next.digits), next.digits)
        val nextMinor = toMinor(nextDraft, next.digits)
        if (currency == null) innerCurrency = next.code
        onCurrencyChange?.invoke(next.code)
        source = MoneySource.External
        draft = nextDraft
        latest[0] = nextMinor
        selection = TextRange(displayOf(nextDraft).length)
        emit(nextMinor, next)
    }
    if (menuOpen) DismissOnOutsidePress({ listOfNotNull(host?.boundsOf(menuCoords), host?.boundsOf(buttonCoords[0])) }) { menuOpen = false }

    // Messages.
    val range = when {
        min != null && max != null -> "${money(min)} to ${money(max)}"
        max != null -> "Up to ${money(max)}"
        min != null -> "At least ${money(min)}"
        else -> ""
    }
    val outOfRange = minor != null && ((min != null && minor < min) || (max != null && minor > max))
    val belowMin = minor != null && min != null && minor < min
    val builtIn = if (touched && !focused && outOfRange) (if (belowMin) "The minimum is ${money(min ?: 0)}" else "The maximum is ${money(max ?: 0)}") else null
    val message = error ?: builtIn
    val invalid = message != null
    val chips = quickAdd.filter { it > 0 }

    val narrow = with(density) { LocalWindowInfo.current.containerSize.width.toDp() }.let { it > 0.dp && it <= 420.dp }
    val groupStyle = TextStyle(
        fontFamily = ArcTheme.fonts.display, fontSize = if (narrow) ArcTextSize.xxl else ArcTextSize.xxxl, fontWeight = FontWeight.Medium,
        lineHeight = 1.2.em, letterSpacing = (-.03).em, fontFeatureSettings = "tnum",
        lineHeightStyle = arc.compose.theme.CssLineHeight, textMotion = arc.compose.theme.BrowserTextMotion,
    )
    val em = with(density) { groupStyle.fontSize.toDp() }

    val focus = remember { FocusRequester() }
    val controlSrc = remember { MutableInteractionSource() }
    val controlHovered by controlSrc.collectIsHoveredAsState()
    // The web menu lives inside the shell, so pointing at it still counts as hovering the field.
    val menuSrc = remember { MutableInteractionSource() }
    val menuHovered by menuSrc.collectIsHoveredAsState()
    val hovered = controlHovered || (menuOpen && menuHovered)
    val inputSrc = remember { MutableInteractionSource() }
    val fast = if (reduced) tween<Float>(0) else ArcMotion.tween(ArcMotion.Duration.fast)
    val edge by animateCssColorAsState(
        when { invalid -> c.danger; focused || (hovered && !disabled) -> c.foreground; else -> c.borderStrong }, fast,
    )
    val panel = RoundedCornerShape(ArcRadius.panel)

    Column(modifier) {
        if (!hideLabel) ArcText(label, Modifier.padding(bottom = 8.dp), style = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium), color = c.foreground)
        Row(
            Modifier
                .fillMaxWidth()
                .height(height)
                .onGloballyPositioned { controlCoords[0] = it }
                .alpha(if (disabled) .5f else 1f)
                .background(if (disabled) c.surfaceMuted else c.surface, panel)
                .border(1.dp, edge, panel)
                .hoverable(controlSrc, !disabled)
                .padding(start = if (narrow) 15.dp else 19.dp, end = 9.dp, top = 1.dp, bottom = 1.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The amount scales down to fit rather than scroll, so a long number is always read whole.
            val fit = remember { SpringValue(1f) }
            val fitFirst = remember { booleanArrayOf(true) }
            val fitGoal = remember { floatArrayOf(1f) }
            Layout(
                content = {
                    Row(
                        Modifier.graphicsLayer {
                            scaleX = fit.value; scaleY = fit.value; translationX = bumpX.value
                            transformOrigin = TransformOrigin(0f, .5f)
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (info.prefix) SymbolSlot(info.symbol, groupStyle, c.textSecondary, em, reduced, Modifier.padding(end = em * .06f))
                        Box(contentAlignment = Alignment.CenterStart) {
                            MoneyColumns(parts, direction, instant, reduced, groupStyle, em)
                            CompositionLocalProvider(LocalTextSelectionColors provides TextSelectionColors(c.foreground, c.foreground.copy(alpha = .16f))) {
                                BasicTextField(
                                    value = TextFieldValue(display, TextRange(selection.start.coerceIn(0, display.length), selection.end.coerceIn(0, display.length))),
                                    onValueChange = { tf ->
                                        if (tf.text == display) selection = tf.selection
                                        else applyRaw(tf.text, tf.selection.start)
                                    },
                                    modifier = Modifier
                                        .matchParentSize()
                                        .layout { m, cs ->
                                            val extra = (em * .5f).roundToPx()
                                            val p = m.measure(cs.copy(minWidth = cs.minWidth + extra, maxWidth = cs.maxWidth + extra))
                                            layout(cs.minWidth, cs.minHeight) { p.place(0, 0) }
                                        }
                                        .focusRequester(focus)
                                        .onFocusChanged {
                                            if (focused && !it.isFocused) { touched = true; if (draft.isNotEmpty()) draft = settle(draft, info.digits) }
                                            focused = it.isFocused
                                        }
                                        .semantics { contentDescription = "$label ${if (minor == null) "Empty" else money(minor)}" }
                                        .onPreviewKeyEvent { e ->
                                            if (disabled || e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                            val move = when (e.key) { Key.DirectionUp -> 1; Key.DirectionDown -> -1; Key.PageUp -> 10; Key.PageDown -> -10; else -> 0 }
                                            if (move != 0) { nudge(move * stepMinor * (if (e.isShiftPressed && abs(move) == 1) 10 else 1), MoneySource.Key); return@onPreviewKeyEvent true }
                                            if (e.key == Key.Enter || e.key == Key.NumPadEnter) { draft = settle(draft, info.digits); selection = TextRange(displayOf(draft).length); return@onPreviewKeyEvent true }
                                            val s = selection
                                            if (s.collapsed && e.key == Key.Backspace && s.start > 1 && display.getOrNull(s.start - 1) == ',') {
                                                applyRaw(display.substring(0, s.start - 2) + display.substring(s.start - 1), s.start - 2); return@onPreviewKeyEvent true
                                            }
                                            if (s.collapsed && e.key == Key.Delete && display.getOrNull(s.start) == ',') {
                                                applyRaw(display.substring(0, s.start + 1) + display.substring(s.start + 2), s.start); return@onPreviewKeyEvent true
                                            }
                                            false
                                        },
                                    enabled = !disabled,
                                    textStyle = groupStyle.copy(color = Color.Transparent),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = if (info.digits > 0) KeyboardType.Decimal else KeyboardType.Number),
                                    interactionSource = inputSrc,
                                    cursorBrush = SolidColor(c.foreground),
                                )
                            }
                        }
                        if (!info.prefix) SymbolSlot(info.symbol, groupStyle, c.textSecondary, em, reduced, Modifier.padding(start = em * .18f))
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clipToBounds()
                    .clickable(remember { MutableInteractionSource() }, null, enabled = !disabled) {
                        runCatching { focus.requestFocus() }; selection = TextRange(display.length)
                    },
            ) { measurables, cs ->
                val p = measurables.first().measure(Constraints(maxHeight = cs.maxHeight))
                val room = cs.maxWidth
                val target = if (p.width > 0 && room > 0) min(1f, room.toFloat() / p.width) else 1f
                if (fitFirst[0] || reduced) { if (fit.value != target) fit.jump(target); fitGoal[0] = target; fitFirst[0] = false }
                else if (target != fitGoal[0]) { fitGoal[0] = target; fit.animateTo(scope, target, ArcMotion.Spring.smooth.spec(.0005f)) }
                layout(cs.maxWidth, cs.maxHeight) { p.place(0, (cs.maxHeight - p.height) / 2) }
            }

            if (canSwitch) {
                CurrencyButton(code, menuOpen, disabled, info.name, Modifier.onGloballyPositioned { buttonCoords[0] = it }, onKey = { k ->
                    when {
                        !menuOpen && (k == Key.DirectionDown || k == Key.DirectionUp) -> { openMenu(); true }
                        menuOpen && (k == Key.DirectionDown || k == Key.DirectionUp) -> {
                            val at = options.indexOfFirst { it.code == activeCode }
                            activeCode = options[(at + if (k == Key.DirectionDown) 1 else -1).coerceIn(0, options.size - 1)].code; true
                        }
                        menuOpen && (k == Key.Enter || k == Key.NumPadEnter) -> { options.find { it.code == activeCode }?.let { chooseCurrency(it) }; true }
                        menuOpen && k == Key.Escape -> { menuOpen = false; true }
                        else -> false
                    }
                }) { if (menuOpen) menuOpen = false else openMenu() }
            } else {
                ArcText(code, Modifier.padding(horizontal = 10.dp), style = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium), color = c.textSecondary)
            }
        }

        if (chips.isNotEmpty() || range.isNotEmpty()) {
            FlowRow(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = SpaceBetweenWithGap(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                if (chips.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val atMax = max != null && (minor ?: 0) >= max
                    chips.forEach { amount -> QuickChip("+" + info.whole(amount), disabled, atMax) { nudge(amount * pow10(info.digits), MoneySource.Chip) } }
                }
                if (range.isNotEmpty()) {
                    val rangeColor by animateCssColorAsState(
                        if (limitFlash > 0) c.warning else c.textMuted,
                        if (reduced) tween(0) else ArcMotion.tween(if (limitFlash > 0) ArcMotion.Duration.instant else ArcMotion.Duration.standard),
                    )
                    ArcText(range, style = ArcTheme.fonts.body(ArcTextSize.xs).copy(fontFeatureSettings = "tnum"), color = rangeColor)
                }
            }
        }

        ArcFieldMessage(message ?: description, if (message != null) c.danger else c.textMuted, WordExit(ArcMotion.Duration.instant, ArcMotion.Ease.standard), alert = message != null)
    }

    CurrencyMenu(menuOpen, options, code, activeCode, height, menuSrc, { controlCoords[0] }, { menuCoords = it }, { activeCode = it }) { chooseCurrency(it) }
}

/**
 * The digit columns. Each column opens its width on the morph spring while its digit rises in the direction of change and
 * closes on the smooth spring; typing cuts straight to the result so the caret is never behind.
 */
@Composable
private fun MoneyColumns(parts: List<MoneyPart>, direction: Int, instant: Boolean, reduced: Boolean, style: TextStyle, em: Dp) {
    val keys = parts.map { it.key }
    val last = remember { mutableMapOf<String, MoneyPart>() }
    parts.forEach { last[it.key] = it }
    val order = remember { mutableStateListOf<String>().also { it.addAll(keys) } }
    // Gone columns keep their place until their exit finishes.
    run {
        val merged = keys.toMutableList()
        order.forEachIndexed { i, k -> if (k !in keys) merged.add(min(i, merged.size), k) }
        if (merged != order.toList()) { order.clear(); order.addAll(merged) }
    }
    val first = remember { booleanArrayOf(true) }
    val measurer = rememberTextMeasurer()
    val untracked = style.copy(letterSpacing = 0.sp)
    val trackPx = with(LocalDensity.current) { (style.fontSize.value * style.letterSpacing.value).sp.toPx() }
    // Columns sit at their exact fractional advances, as the browser lays them out; whole-pixel text boxes would drift.
    Layout(content = {
        for (k in order.toList()) androidx.compose.runtime.key(k) {
            val part = last[k]
            if (part != null) {
                val natural = remember(part.char, untracked) { measurer.measure(part.char.toString(), untracked).multiParagraph.intrinsics.maxIntrinsicWidth + trackPx }
                MoneyColumn(part, natural, k in keys, !first[0], direction, instant, reduced, style, em) { order.remove(k) }
            }
        }
    }) { ms, _ ->
        val ps = ms.map { it.measure(Constraints()) }
        val xs = FloatArray(ps.size + 1)
        ms.forEachIndexed { i, m -> xs[i + 1] = xs[i] + ((m.parentData as? ColumnWidth)?.width?.invoke() ?: ps[i].width.toFloat()) }
        val h = ps.maxOfOrNull { it.height } ?: 0
        layout(xs.last().roundToInt(), h) {
            ps.forEachIndexed { i, p ->
                val w = xs[i + 1] - xs[i]
                p.place((xs[i] + (w - p.width) / 2f).roundToInt(), (h - p.height) / 2)
            }
        }
    }
    first[0] = false
}

private class ColumnWidth(val width: () -> Float) : androidx.compose.ui.layout.ParentDataModifier {
    override fun androidx.compose.ui.unit.Density.modifyParentData(parentData: Any?) = this@ColumnWidth
}

@Composable
private fun MoneyColumn(part: MoneyPart, natural: Float, present: Boolean, animateIn: Boolean, direction: Int, instant: Boolean, reduced: Boolean, style: TextStyle, em: Dp, onGone: () -> Unit) {
    val c = ArcTheme.colors
    val scope = rememberCoroutineScope()
    val cut = instant || reduced
    val width = remember { SpringValue(if (animateIn && !cut) 0f else 1f) }
    val alpha = remember { Animatable(if (animateIn && !cut) 0f else 1f) }
    LaunchedEffect(present) {
        if (present) {
            if (width.value < 1f) { if (cut) width.jump(1f) else width.animateTo(scope, 1f, ArcMotion.Spring.morph.spec(.001f)) }
            if (cut) alpha.snapTo(1f) else alpha.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.motionEaseInOut))
        } else {
            if (cut) { width.jump(0f); alpha.snapTo(0f) } else coroutineScope {
                width.animateTo(this, 0f, ArcMotion.Spring.smooth.spec(.001f))
                launch { alpha.animateTo(0f, ArcMotion.tween(ArcMotion.Duration.instant, ArcMotion.Ease.motionEaseInOut)) }
            }
            while (width.isAnimating) delay(16)
            onGone()
        }
    }
    val color by animateCssColorAsState(
        if (part.ghost) c.textMuted.copy(alpha = c.textMuted.alpha * .55f) else c.foreground,
        if (reduced) tween(0) else ArcMotion.tween(ArcMotion.Duration.standard),
    )
    val feather = em * .18f
    val density = LocalDensity.current
    val untracked = style.copy(letterSpacing = 0.sp)
    val fpx = with(density) { feather.toPx() }
    Box(
        Modifier
            .then(ColumnWidth { natural * width.value })
            .layout { m, cs ->
                val p = m.measure(Constraints())
                val f = feather.roundToPx()
                // Tracking is applied by the parent's advance rather than by the text: Android drops letter-spacing on one-character text.
                // The box keeps the glyph's own width, centred on the column; the mask clips to the column's current width.
                val w = (natural * width.value).roundToInt()
                layout(w, max(0, p.height - 2 * f)) { p.placeWithLayer(((w - natural) / 2).roundToInt(), -f) { this.alpha = alpha.value } }
            }
            .gradientMask { _, h -> Brush.verticalGradient(0f to Color.Transparent, (fpx * 1.4f / h) to Color.Black, (1f - fpx * 1.4f / h) to Color.Black, 1f to Color.Transparent) }
            .clipToBounds()
            .padding(vertical = feather),
        contentAlignment = Alignment.Center,
    ) {
        ArcText(part.char.toString(), Modifier.alpha(0f), style = untracked, color = color, maxLines = 1)
        GlyphRoll(part.char, direction, instant, reduced, untracked, color, em)
    }
}

private class GlyphEntry(val id: Int, val char: Char, val dir: Int, entering: Boolean) {
    val alpha = Animatable(if (entering) 0f else 1f)
    val y = Animatable(if (entering) dir * .55f else 0f)
    val blur = Animatable(if (entering) ArcMotion.Blur.soft.toFloat() else 0f)
    var leaving by mutableStateOf(false)
}

/** One character that swaps by rolling: the new glyph rises from the side of change, the old one leaves the other way. */
@Composable
private fun GlyphRoll(char: Char, direction: Int, instant: Boolean, reduced: Boolean, style: TextStyle, color: Color, em: Dp) {
    val scope = rememberCoroutineScope()
    val entries = remember { mutableStateListOf(GlyphEntry(0, char, direction, false)) }
    val nextId = remember { intArrayOf(1) }
    val current = entries.lastOrNull { !it.leaving }
    if (current != null && current.char != char) {
        current.leaving = true
        if (instant) {
            entries.remove(current)
            entries.add(GlyphEntry(nextId[0]++, char, direction, false))
        } else {
            val old = current
            val e = GlyphEntry(nextId[0]++, char, direction, true)
            if (reduced) scope.launch { e.y.snapTo(0f); e.blur.snapTo(0f) }
            entries.add(e)
            scope.launch {
                val t = ArcMotion.tween<Float>(ArcMotion.Duration.instant, ArcMotion.Ease.standard)
                if (reduced) old.alpha.snapTo(0f) else coroutineScope {
                    launch { old.alpha.animateTo(0f, t) }
                    launch { old.y.animateTo(-direction * .55f, t) }
                    launch { old.blur.animateTo(ArcMotion.Blur.subtle.toFloat(), t) }
                }
                entries.remove(old)
            }
            scope.launch {
                if (reduced) { e.alpha.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.instant)); return@launch }
                coroutineScope {
                    launch { e.y.animateTo(0f, ArcMotion.Spring.snappy.spec(.001f)) }
                    launch { e.alpha.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.enter)) }
                    launch { e.blur.animateTo(0f, ArcMotion.tween(ArcMotion.Duration.exit, ArcMotion.Ease.enter)) }
                }
            }
        }
    }
    for (e in entries) androidx.compose.runtime.key(e.id) {
        ArcText(
            e.char.toString(),
            Modifier.motionFrame({ MotionFrame(alpha = e.alpha.value, y = em * e.y.value, blur = e.blur.value.dp) }),
            style = style, color = color, maxLines = 1,
        )
    }
}

/** The currency symbol swaps with a short roll while its slot springs to the new width. */
@Composable
private fun SymbolSlot(symbol: String, style: TextStyle, color: Color, em: Dp, reduced: Boolean, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    val untracked = style.copy(letterSpacing = 0.sp)
    val trackPx = with(LocalDensity.current) { (style.fontSize.value * style.letterSpacing.value).sp.toPx() }
    val width = remember { SpringValue(-1f) }
    val entries = remember { mutableStateListOf(Triple(0, symbol, Animatable(1f))) }
    val ids = remember { intArrayOf(1) }
    if (entries.last().second != symbol) {
        val old = entries.last()
        val e = Triple(ids[0]++, symbol, Animatable(0f))
        entries.add(e)
        scope.launch {
            if (reduced) e.third.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.instant))
            else e.third.animateTo(1f, ArcMotion.Spring.snappy.spec(.001f))
        }
        scope.launch { old.third.animateTo(-1f, ArcMotion.tween(ArcMotion.Duration.instant, ArcMotion.Ease.motionEaseInOut)); entries.remove(old) }
    }
    Layout(
        content = {
            ArcText(symbol, Modifier.alpha(0f), style = untracked, color = color, maxLines = 1)
            for (en in entries) androidx.compose.runtime.key(en.first) {
                val enterAlpha = remember { Animatable(if (en.first == 0) 1f else 0f) }
                val blur = remember { Animatable(if (en.first == 0 || reduced) 0f else ArcMotion.Blur.soft.toFloat()) }
                LaunchedEffect(Unit) {
                    launch { enterAlpha.animateTo(1f, ArcMotion.tween(if (reduced) ArcMotion.Duration.instant else ArcMotion.Duration.fast, ArcMotion.Ease.motionEaseInOut)) }
                    launch { blur.animateTo(0f, ArcMotion.tween(ArcMotion.Duration.exit, ArcMotion.Ease.motionEaseInOut)) }
                }
                ArcText(en.second, Modifier.motionFrame({
                    val p = en.third.value
                    if (p < 0f) MotionFrame(alpha = 1f + p, y = if (reduced) 0.dp else em * (.3f * p))
                    else MotionFrame(alpha = enterAlpha.value, y = if (reduced) 0.dp else em * (.4f * (1f - p)), blur = blur.value.dp)
                }), style = untracked, color = color, maxLines = 1)
            }
        },
        modifier = modifier,
    ) { ms, _ ->
        val sizer = ms[0].measure(Constraints())
        val target = sizer.width + symbol.length * trackPx
        if (width.value < 0f || reduced) width.jump(target)
        else if (abs(width.value - target) > .5f && !width.isAnimating) width.animateTo(scope, target, ArcMotion.Spring.morph.spec(.5f))
        val glyphs = ms.drop(1).map { it.measure(Constraints()) }
        layout(width.value.roundToInt(), sizer.height) { glyphs.forEach { it.place(0, 0) } }
    }
}

@Composable
private fun CurrencyButton(code: String, open: Boolean, disabled: Boolean, name: String, modifier: Modifier, onKey: (Key) -> Boolean, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val pressed by src.collectIsPressedAsState()
    val bg by animateCssColorAsState(
        if (!disabled && (hovered || pressed || open)) c.surfaceMuted else c.surfaceMuted.copy(alpha = 0f),
        if (reduced) tween(0) else ArcMotion.tween(ArcMotion.Duration.fast),
    )
    val turn by animateFloatAsState(if (open) 180f else 0f, if (reduced) tween(0) else GLIDE.spec(.01f))
    Row(
        modifier
            .height(36.dp)
            .background(bg, ArcRadius.pill)
            .hoverable(src, !disabled)
            .clickable(src, null, enabled = !disabled, role = Role.Button) { onClick() }
            .onPreviewKeyEvent { e -> if (e.type == KeyEventType.KeyDown) onKey(e.key) else false }
            .semantics { contentDescription = "Currency, $name" }
            .padding(start = 12.dp, end = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArcText(code, style = ArcTheme.fonts.control(ArcTextSize.sm, FontWeight.Medium).copy(fontFeatureSettings = "tnum"), color = c.foreground)
        ArcIconView(ArcIcon.ChevronDown, Modifier.graphicsLayer { rotationZ = turn }, size = 16.dp, color = c.textMuted, strokeWidth = 1.75f)
    }
}

@Composable
private fun QuickChip(text: String, disabled: Boolean, atMax: Boolean, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val press by rememberPressScale(src, PressSpec.css(.96f, 100))
    val fast = if (reduced) tween<Float>(0) else ArcMotion.tween(ArcMotion.Duration.fast)
    val on = hovered && !disabled
    val bg by animateCssColorAsState(if (on) c.surfaceMuted else c.surface, fast)
    val fg by animateCssColorAsState(if (on) c.foreground else c.textSecondary, fast)
    Box(
        Modifier
            .graphicsLayer { if (!reduced) { scaleX = press; scaleY = press } }
            .alpha(if (disabled || atMax) .45f else 1f)
            .height(30.dp)
            .background(bg, ArcRadius.pill)
            .border(1.dp, c.border, ArcRadius.pill)
            .hoverable(src, !disabled)
            .clickable(src, null, enabled = !disabled, role = Role.Button) { onClick() }
            .semantics { contentDescription = "Add ${text.drop(1)}" }
            .padding(horizontal = 13.dp),
        contentAlignment = Alignment.Center,
    ) { ArcText(text, style = ArcTheme.fonts.control(ArcTextSize.xs, FontWeight.Medium).copy(fontFeatureSettings = "tnum"), color = fg) }
}

/** The menu grows out of the currency button's corner and opens 8dp below the shell, aligned to its right edge. */
@Composable
private fun CurrencyMenu(
    open: Boolean, options: List<CurrencyInfo>, code: String, activeCode: String, controlHeight: Dp, hoverSrc: MutableInteractionSource,
    anchor: () -> LayoutCoordinates?, onPanel: (LayoutCoordinates) -> Unit, onActive: (String) -> Unit, onChoose: (CurrencyInfo) -> Unit,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val host = LocalOverlayHost.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var mounted by remember { mutableStateOf(open) }
    val alpha = remember { Animatable(0f) }
    val y = remember { Animatable(0f) }
    val scale = remember { Animatable(1f) }
    val blur = remember { Animatable(0f) }
    LaunchedEffect(open) {
        if (open) {
            mounted = true
            coroutineScope {
                if (reduced) { y.snapTo(0f); scale.snapTo(1f); blur.snapTo(0f); alpha.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.instant)); return@coroutineScope }
                if (alpha.value == 0f) { y.snapTo(-4f); scale.snapTo(.96f); blur.snapTo(ArcMotion.Blur.subtle.toFloat()) }
                launch { alpha.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.enter)) }
                launch { blur.animateTo(0f, ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.enter)) }
                launch { y.animateTo(0f, ArcMotion.Spring.snappy.spec()) }
                launch { scale.animateTo(1f, ArcMotion.Spring.snappy.spec()) }
            }
        } else if (mounted) {
            val t = tween<Float>(ArcMotion.Duration.instant, easing = ArcMotion.Ease.standard)
            coroutineScope {
                launch { alpha.animateTo(0f, t) }
                if (!reduced) { launch { y.animateTo(-2f, t) }; launch { scale.animateTo(.97f, t) }; launch { blur.animateTo(ArcMotion.Blur.subtle.toFloat(), t) } }
            }
            mounted = false
        }
    }
    if (!mounted) return
    val shape = RoundedCornerShape(ArcRadius.panel)
    val windowW = with(density) { LocalWindowInfo.current.containerSize.width.toDp() }
    val menuW = if (windowW > 0.dp) minOf(256.dp, windowW - 32.dp) else 256.dp
    val drop = (controlHeight - 36.dp) / 2 + 8.dp
    // The highlight glides between rows; rows are a fixed 36dp with 2dp between.
    val hy = remember { SpringValue(-1f) }
    val hyGoal = remember { floatArrayOf(-1f) }
    val at = options.indexOfFirst { it.code == activeCode }.coerceAtLeast(0)
    val rowPx = with(density) { 38.dp.toPx() }
    val targetY = at * rowPx
    if (hy.value < 0f || reduced) { hy.jump(targetY); hyGoal[0] = targetY }
    else if (hyGoal[0] != targetY) { hyGoal[0] = targetY; hy.animateTo(scope, targetY, GLIDE.spec(.5f)) }
    val scroll = rememberScrollState()
    Portal(80f) {
        Box(Modifier.layout { m, cs ->
            val a = host?.boundsOf(anchor()) ?: Rect.Zero
            val p = m.measure(Constraints.fixedWidth(menuW.roundToPx()))
            layout(cs.maxWidth, cs.maxHeight) { p.place(IntOffset((a.right - 1.dp.toPx() - p.width).roundToInt(), (a.bottom + 8.dp.toPx()).roundToInt())) }
        }) {
            Box(
                Modifier
                    .onGloballyPositioned(onPanel)
                    .hoverable(hoverSrc)
                    .graphicsLayer {
                        translationY = y.value.dp.toPx(); scaleX = scale.value; scaleY = scale.value
                        transformOrigin = TransformOrigin((size.width - 44.dp.toPx()) / size.width, -(drop + 18.dp).toPx() / size.height)
                    }
                    .motionFrame({ MotionFrame(alpha = alpha.value, blur = blur.value.dp) })
                    .boxShadow(ArcTheme.shadows.floating, shape)
                    .background(c.surfaceRaised, shape)
                    .border(1.dp, c.border, shape)
                    .padding(7.dp),
            ) {
                Box(Modifier.heightIn(max = 288.dp).verticalScroll(scroll)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .graphicsLayer { translationY = hy.value }
                            .background(c.foreground.copy(alpha = c.foreground.alpha * .065f), RoundedCornerShape(14.dp)),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        options.forEach { o -> CurrencyOption(o, o.code == code, o.code == activeCode, { if (o.code != activeCode) onActive(o.code) }) { onChoose(o) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun CurrencyOption(o: CurrencyInfo, selected: Boolean, active: Boolean, onMove: () -> Unit, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val fast = if (reduced) tween<Float>(0) else ArcMotion.tween(ArcMotion.Duration.fast)
    val fg by animateCssColorAsState(if (active || selected) c.foreground else c.textSecondary, fast)
    val checkAlpha by animateFloatAsState(if (selected) 1f else 0f, fast)
    val checkScale by animateFloatAsState(if (selected) 1f else .6f, if (reduced) tween(0) else tween(ArcMotion.Duration.spring, easing = ArcMotion.Ease.spring))
    val sm = ArcTheme.fonts.body(ArcTextSize.sm)
    Row(
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 36.dp)
            .pointerInput(Unit) { awaitPointerEventScope { while (true) { val e = awaitPointerEvent(); if (e.type == PointerEventType.Move || e.type == PointerEventType.Enter) onMove() } } }
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { onClick() }
            .semantics { contentDescription = "${o.code} ${o.name}" }
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(22.dp), contentAlignment = Alignment.Center) {
            ArcText(o.symbol, Modifier.wrapContentWidth(unbounded = true), style = sm, color = c.textMuted, maxLines = 1)
        }
        ArcText(o.code, style = sm.copy(fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"), color = fg)
        ArcText(o.name, Modifier.weight(1f), style = ArcTheme.fonts.body(ArcTextSize.xs), color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.size(16.dp).graphicsLayer { alpha = checkAlpha; scaleX = checkScale; scaleY = checkScale }, contentAlignment = Alignment.Center) {
            ArcIconView(ArcIcon.Check, size = 16.dp, color = c.foreground, strokeWidth = 1.75f)
        }
    }
}
