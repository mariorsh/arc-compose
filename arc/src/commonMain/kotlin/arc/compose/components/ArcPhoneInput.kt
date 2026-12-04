package arc.compose.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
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
import arc.compose.motion.SpringValue
import arc.compose.motion.frameDelay
import arc.compose.motion.motionFrame
import arc.compose.overlay.DismissOnOutsidePress
import arc.compose.overlay.LocalOverlayHost
import arc.compose.overlay.Portal
import arc.compose.theme.ArcControlHeight
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow
import arc.compose.theme.lerpShadow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign

/* ------------------------------------------------------------------------------------------------
 * Country table. Patterns format the national significant number (no trunk prefix); `#` is a digit.
 * ---------------------------------------------------------------------------------------------- */

/** A country the phone field knows: calling code, national formats (`#` is a digit), trunk prefix and a realistic example. */
data class ArcPhoneCountry(
    val iso: String, val name: String, val dial: String, val patterns: List<String>, val example: String,
    val trunk: String = "0", val areaCodes: List<String>? = null,
)

private fun country(iso: String, name: String, dial: String, pattern: String, example: String, trunk: String = "0", areaCodes: List<String>? = null) =
    ArcPhoneCountry(iso, name, dial, listOf(pattern), example, trunk, areaCodes)
private fun country(iso: String, name: String, dial: String, patterns: List<String>, example: String, trunk: String = "0") =
    ArcPhoneCountry(iso, name, dial, patterns, example, trunk)

private val CA_AREA_CODES = ("204 226 236 249 250 263 289 306 343 354 365 367 368 382 387 403 416 418 428 431 437 438 450 468 474 506 514 519 548 579 581 " +
    "584 587 604 613 639 647 672 683 705 709 742 753 778 780 782 807 819 825 867 873 879 902 905").split(" ")

val ArcPhoneCountries: List<ArcPhoneCountry> = listOf(
    country("US", "United States", "1", "(###) ###-####", "2015550123", "1"),
    country("CA", "Canada", "1", "(###) ###-####", "5065550123", "1", CA_AREA_CODES),
    country("MX", "Mexico", "52", "## #### ####", "2221234567", ""),
    country("BR", "Brazil", "55", listOf("(##) ####-####", "(##) #####-####"), "11961234567"),
    country("AR", "Argentina", "54", "## ####-####", "1123456789"),
    country("CO", "Colombia", "57", "### ### ####", "3211234567", ""),
    country("CL", "Chile", "56", "# #### ####", "221234567", ""),
    country("PE", "Peru", "51", "### ### ###", "912345678"),
    country("GB", "United Kingdom", "44", "#### ######", "7400123456"),
    country("IE", "Ireland", "353", "## ### ####", "850123456"),
    country("FR", "France", "33", "# ## ## ## ##", "612345678"),
    country("DE", "Germany", "49", listOf("### #######", "### ########"), "15123456789"),
    country("ES", "Spain", "34", "### ## ## ##", "612345678", ""),
    country("IT", "Italy", "39", listOf("### ### ###", "### ### ####"), "3123456789", ""),
    country("PT", "Portugal", "351", "### ### ###", "912345678", ""),
    country("NL", "Netherlands", "31", "# ########", "612345678"),
    country("BE", "Belgium", "32", "### ## ## ##", "470123456"),
    country("CH", "Switzerland", "41", "## ### ## ##", "781234567"),
    country("AT", "Austria", "43", listOf("### #######", "### ########"), "6641234567"),
    country("SE", "Sweden", "46", "## ### ## ##", "701234567"),
    country("NO", "Norway", "47", "### ## ###", "40612345", ""),
    country("DK", "Denmark", "45", "## ## ## ##", "32123456", ""),
    country("FI", "Finland", "358", listOf("## ### ####", "## ### #####"), "412345678"),
    country("PL", "Poland", "48", "### ### ###", "512345678", ""),
    country("CZ", "Czechia", "420", "### ### ###", "601123456", ""),
    country("GR", "Greece", "30", "### ### ####", "6912345678", ""),
    country("UA", "Ukraine", "380", "## ### ## ##", "501234567"),
    country("TR", "Turkey", "90", "### ### ## ##", "5012345678"),
    country("IL", "Israel", "972", "##-###-####", "502345678"),
    country("AE", "United Arab Emirates", "971", "## ### ####", "501234567"),
    country("SA", "Saudi Arabia", "966", "## ### ####", "512345678"),
    country("EG", "Egypt", "20", "### ### ####", "1001234567"),
    country("NG", "Nigeria", "234", "### ### ####", "8021234567"),
    country("KE", "Kenya", "254", "### ######", "712123456"),
    country("ZA", "South Africa", "27", "## ### ####", "711234567"),
    country("IN", "India", "91", "#####-#####", "8123456789"),
    country("PK", "Pakistan", "92", "### #######", "3012345678"),
    country("CN", "China", "86", "### #### ####", "13123456789"),
    country("JP", "Japan", "81", "##-####-####", "9012345678"),
    country("KR", "South Korea", "82", listOf("##-###-####", "##-####-####"), "1020000000"),
    country("TW", "Taiwan", "886", "### ### ###", "912345678"),
    country("HK", "Hong Kong", "852", "#### ####", "51234567", ""),
    country("SG", "Singapore", "65", "#### ####", "81234567", ""),
    country("PH", "Philippines", "63", "### ### ####", "9051234567"),
    country("ID", "Indonesia", "62", listOf("###-###-####", "###-####-####", "###-####-#####"), "81234567890"),
    country("TH", "Thailand", "66", "## ### ####", "812345678"),
    country("VN", "Vietnam", "84", "## ### ## ##", "912345678"),
    country("AU", "Australia", "61", "### ### ###", "412345678"),
    country("NZ", "New Zealand", "64", listOf("# ### ####", "## ### ####", "## #### ####"), "211234567"),
)

private val BY_ISO = ArcPhoneCountries.associateBy { it.iso }
private fun capacity(pattern: String) = pattern.count { it == '#' }
private fun lengthsOf(c: ArcPhoneCountry) = c.patterns.map(::capacity)
private fun onlyDigits(text: String) = text.filter { it.isDigit() }
private fun splitTrunk(c: ArcPhoneCountry, digits: String): Pair<String, String> =
    if (c.trunk.isNotEmpty() && digits.startsWith(c.trunk)) c.trunk to digits.drop(c.trunk.length) else "" to digits
/** A typed trunk prefix earns its own room; without one the longest valid length is the cap. */
private fun capDigits(c: ArcPhoneCountry, digits: String) = digits.take(splitTrunk(c, digits).first.length + lengthsOf(c).max())

/** Regional indicator letters, which platforms with color emoji draw as the flag. */
fun phoneFlagOf(iso: String): String = buildString { iso.uppercase().forEach { ch -> val cp = 0x1F1E6 + (ch - 'A'); append(Char(0xD800 + ((cp - 0x10000) shr 10))); append(Char(0xDC00 + ((cp - 0x10000) and 0x3FF))) } }

/** Separators only print while digits follow, so a half typed number never ends in a dangling ") " or "-". */
private fun applyPattern(digits: String, pattern: String): String {
    val out = StringBuilder()
    var i = 0
    for (ch in pattern) {
        if (i >= digits.length) break
        if (ch == '#') out.append(digits[i++]) else out.append(ch)
    }
    return out.append(digits.drop(i)).toString()
}
private fun patternFor(c: ArcPhoneCountry, length: Int) = c.patterns.firstOrNull { capacity(it) >= length } ?: c.patterns.last()

/** Formats national digits as typed, keeping a typed trunk prefix: "07911123456" in the UK reads "07911 123456". */
fun formatPhoneNational(c: ArcPhoneCountry, digits: String): String {
    val (trunk, rest) = splitTrunk(c, digits)
    val pattern = patternFor(c, rest.length)
    val body = applyPattern(rest, pattern)
    if (trunk.isEmpty()) return body
    if (rest.isEmpty()) return trunk
    return trunk + (if (pattern.startsWith("#")) "" else " ") + body
}

enum class ArcPhoneStatus { Empty, Incomplete, Valid, TooLong }

private fun statusOf(c: ArcPhoneCountry, digits: String): ArcPhoneStatus {
    val length = splitTrunk(c, digits).second.length
    val lengths = lengthsOf(c)
    return when {
        length == 0 -> ArcPhoneStatus.Empty
        length in lengths -> ArcPhoneStatus.Valid
        length > lengths.max() -> ArcPhoneStatus.TooLong
        else -> ArcPhoneStatus.Incomplete
    }
}

private fun toE164(c: ArcPhoneCountry, digits: String): String { val rest = splitTrunk(c, digits).second; return if (rest.isNotEmpty()) "+${c.dial}$rest" else "" }

/** Reads "+44 (0)7911 123456", "0044 7911…", or "+14165550123" into a country and national digits. Longest calling code wins. */
fun parsePhoneNumber(input: String, pool: List<ArcPhoneCountry> = ArcPhoneCountries): Pair<ArcPhoneCountry, String>? {
    val trimmed = input.trim()
    var digits = onlyDigits(trimmed)
    if (!trimmed.startsWith("+")) { if (!trimmed.startsWith("00")) return null; digits = digits.drop(2) }
    for (size in listOf(3, 2, 1)) {
        val dial = digits.take(size)
        val matches = pool.filter { it.dial == dial }
        if (matches.isEmpty()) continue
        var rest = digits.drop(size)
        val entry = matches.find { m -> m.areaCodes?.any { rest.startsWith(it) } == true } ?: matches.find { it.areaCodes == null } ?: matches.first()
        // "+44 (0)7911…" carries a trunk zero it should not; drop it when the rest is still a full number without it.
        if (entry.trunk.isNotEmpty() && rest.startsWith(entry.trunk) && rest.length - entry.trunk.length >= lengthsOf(entry).min()) rest = rest.drop(entry.trunk.length)
        return entry to capDigits(entry, rest)
    }
    return null
}

/** Formats an E.164 number for display, such as "+44 7400 123456". Returns the input when it cannot be read. */
fun formatPhoneNumber(e164: String): String = parsePhoneNumber(e164)?.let { (c, n) -> "+${c.dial} ${formatPhoneNational(c, n)}" } ?: e164

/** What each change hands back besides the E.164 value. */
data class ArcPhoneDetails(val country: ArcPhoneCountry, val formatted: String, val status: ArcPhoneStatus, val valid: Boolean)

private fun matchesQuery(c: ArcPhoneCountry, needle: String): Boolean {
    if (needle.isEmpty()) return true
    val d = onlyDigits(needle)
    if (d.isNotEmpty() && needle.all { it.isDigit() || it in "+ ()-" }) return c.dial.startsWith(d) || d.startsWith(c.dial)
    if (needle.replace("+", "").isEmpty()) return true
    return c.name.lowercase().contains(needle) || c.iso.lowercase() == needle
}

/** Position in the formatted text just after the nth digit. */
private fun caretAfterDigits(text: String, count: Int): Int {
    if (count <= 0) { val first = text.indexOfFirst { it.isDigit() }; return if (first < 0) text.length else first }
    var seen = 0
    text.forEachIndexed { i, ch -> if (ch.isDigit() && ++seen == count) return i + 1 }
    return text.length
}

private class PhoneRow(val key: String, val entry: ArcPhoneCountry)
private class PhoneSection(val key: String, val label: String?, val rows: List<PhoneRow>)

/** Duration springs restated as stiffness and damping, so a retarget mid flight keeps the velocity it already has. */
private val GROW = ArcSpring.visual(.4f)
private val SHRINK = ArcSpring.visual(.32f)
private val PGLIDE = ArcSpring.visual(.28f)
private val WIDTH = ArcSpring.visual(.42f)
private const val PANEL_MAX = 340f
private const val CLOSED_RADIUS = 17f
private const val OPEN_RADIUS = 22f
private const val PAGE = 8

/**
 * Port of registry/components/phone-input. A phone number field with a country picker: the country button grows into a
 * searchable list, the number formats as it is typed with a faint guide showing the rest of the expected shape, pasted
 * international numbers pick their own country, and the value comes out in E.164. Typing "+" in the number opens the picker
 * with a calling code search.
 */
@Composable
fun ArcPhoneInput(
    label: String,
    modifier: Modifier = Modifier,
    hideLabel: Boolean = false,
    value: String? = null,
    defaultValue: String? = null,
    onValueChange: ((String, ArcPhoneDetails) -> Unit)? = null,
    country: String? = null,
    defaultCountry: String = "US",
    onCountryChange: ((String) -> Unit)? = null,
    countries: List<String>? = null,
    preferredCountries: List<String> = listOf("US", "CA", "GB"),
    description: String? = null,
    error: String? = null,
    validate: Boolean = true,
    disabled: Boolean = false,
    defaultOpen: Boolean = false,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val host = LocalOverlayHost.current
    val scope = rememberCoroutineScope()

    val pool = remember(countries) { if (!countries.isNullOrEmpty()) ArcPhoneCountries.filter { it.iso in countries } else ArcPhoneCountries }
    val fallback = BY_ISO[defaultCountry] ?: ArcPhoneCountries.first()
    var stateIso by remember { mutableStateOf("") }
    var digits by remember { mutableStateOf("") }
    val init = remember {
        parsePhoneNumber(value ?: defaultValue ?: "", pool)?.let { (cc, n) -> stateIso = cc.iso; digits = n } ?: run { stateIso = fallback.iso }
        true
    }
    check(init)
    val iso = country ?: stateIso
    val current = BY_ISO[iso] ?: fallback
    val e164 = toE164(current, digits)

    // A controlled value that differs from what the field last produced is read back in.
    val seen = remember { arrayOf(value) }
    if (value != seen[0]) {
        seen[0] = value
        if (value != null && value != e164) {
            val parsed = parsePhoneNumber(value, pool)
            if (parsed != null) { stateIso = parsed.first.iso; digits = parsed.second } else digits = ""
        }
    }

    val formatted = formatPhoneNational(current, digits)
    val status = statusOf(current, digits)
    var touched by remember { mutableStateOf(false) }
    val lengths = lengthsOf(current)
    val lengthCopy = if (lengths.size == 1) "${lengths[0]}" else "${lengths.dropLast(1).joinToString(", ")} or ${lengths.last()}"
    val builtIn = if (validate && touched && (status == ArcPhoneStatus.Incomplete || status == ArcPhoneStatus.TooLong)) "Numbers in ${current.name} have $lengthCopy digits" else null
    val message = error ?: builtIn

    // The guide: the rest of the example number, in the shape this country expects, drawn faintly after what was typed.
    val guide = run {
        val (trunk, rest) = splitTrunk(current, digits)
        if (rest.length >= current.example.length) "" else {
            val full = formatPhoneNational(current, trunk + rest + current.example.drop(rest.length))
            if (full.startsWith(formatted)) full.drop(formatted.length) else ""
        }
    }

    var selection by remember { mutableStateOf(TextRange(formatted.length)) }
    val resetScroll = remember { arrayOfNulls<() -> Unit>(1) }
    val numberWasFocused = remember { booleanArrayOf(false) }
    fun emit(entry: ArcPhoneCountry, next: String) {
        val st = statusOf(entry, next)
        onValueChange?.invoke(toE164(entry, next), ArcPhoneDetails(entry, formatPhoneNational(entry, next), st, st == ArcPhoneStatus.Valid))
    }
    fun setNumber(nextDigits: String, caretDigits: Int?, entry: ArcPhoneCountry = current) {
        val capped = capDigits(entry, nextDigits)
        if (entry.iso != current.iso) onCountryChange?.invoke(entry.iso)
        val text = formatPhoneNational(entry, capped)
        selection = TextRange(caretAfterDigits(text, min(caretDigits ?: capped.length, capped.length)))
        if (capped == digits && entry.iso == current.iso) return
        stateIso = entry.iso; digits = capped
        emit(entry, capped)
    }

    /* ---------- Country picker ---------- */
    var open by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf(TextFieldValue("")) }
    var active by remember { mutableStateOf<String?>(null) }
    var roll by remember { mutableStateOf(1) }
    val needle = query.text.trim().lowercase()
    val sorted = remember(pool) { pool.sortedBy { it.name } }
    val sections = remember(needle, pool, preferredCountries) {
        if (needle.isNotEmpty() && needle != "+") {
            var hits = sorted.filter { matchesQuery(it, needle) }
            val d = onlyDigits(needle)
            if (d.isNotEmpty()) hits = hits.sortedWith(compareBy<ArcPhoneCountry>({ if (it.dial == d) 0 else 1 }, { it.dial.length }))
            listOf(PhoneSection("results", null, hits.map { PhoneRow("r-${it.iso}", it) }))
        } else {
            val preferred = preferredCountries.mapNotNull { code -> pool.find { it.iso == code } }
            val all = PhoneSection("all", if (preferred.isNotEmpty()) "All countries" else null, sorted.map { PhoneRow("a-${it.iso}", it) })
            if (preferred.isNotEmpty()) listOf(PhoneSection("preferred", "Suggested", preferred.map { PhoneRow("p-${it.iso}", it) }), all) else listOf(all)
        }
    }
    val rows = sections.flatMap { it.rows }
    val activeKey = active?.takeIf { k -> rows.any { it.key == k } } ?: rows.firstOrNull()?.key
    val orderOf = remember(sorted) { sorted.mapIndexed { i, e -> e.iso to i }.toMap() }

    val searchFocus = remember { FocusRequester() }
    val numberFocus = remember { FocusRequester() }
    val triggerFocus = remember { FocusRequester() }
    val scrollIntent = remember { booleanArrayOf(false) }

    fun openList(seed: String = "") {
        if (disabled || open) return
        query = TextFieldValue(seed, TextRange(seed.length))
        active = if (seed.isNotEmpty()) null else "a-${current.iso}"
        scrollIntent[0] = true
        open = true
    }
    fun close(focus: FocusRequester?) {
        open = false
        if (focus != null) scope.launch { frameDelay(16); runCatching { focus.requestFocus() } }
    }
    fun pick(entry: ArcPhoneCountry?) {
        if (entry == null) return
        if (entry.iso != current.iso) {
            roll = ((orderOf[entry.iso] ?: 0) - (orderOf[current.iso] ?: 0)).sign.takeIf { it != 0 } ?: 1
            val nextDigits = capDigits(entry, digits)
            if (country == null) stateIso = entry.iso
            digits = nextDigits
            onCountryChange?.invoke(entry.iso)
            emit(entry, nextDigits)
            selection = TextRange(formatPhoneNational(entry, nextDigits).length)
        }
        close(numberFocus)
    }
    fun move(key: String?) { if (key == null) return; scrollIntent[0] = true; active = key }
    fun onQuery(next: TextFieldValue) {
        if (next.text != query.text) { active = null; scrollIntent[0] = false; resetScroll[0]?.invoke() }
        query = next
    }

    /* ---------- The surface: one shape whose width, height and corners spring between the button and the list ---------- */
    val controlCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val anchorCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val sizes = remember { floatArrayOf(0f, 0f, 0f, 0f) } // trigger, lid, panel, list
    val anchorW = remember { SpringValue(-1f) }
    val sw = remember { SpringValue(0f) }
    val sh = remember { SpringValue(0f) }
    val sr = remember { SpringValue(CLOSED_RADIUS) }
    val measured = remember { booleanArrayOf(false) }
    val anchorGoal = remember { floatArrayOf(-1f) }
    val goals = remember { floatArrayOf(-1f, -1f, -1f) }
    val liveOpen = remember { booleanArrayOf(false) }
    val r1 = with(density) { 1.dp.toPx() }
    fun place(animated: Boolean) {
        val (trigger, lid, panel, list) = sizes.toList()
        if (trigger <= 0f || lid <= 0f) return
        val isOpen = liveOpen[0]
        val tw = if (isOpen) max(trigger, panel) else trigger
        val th = if (isOpen) lid + 2 * r1 + list else lid
        val tr = with(density) { (if (isOpen) OPEN_RADIUS else CLOSED_RADIUS).dp.toPx() }
        if (!animated || reduced || !measured[0]) {
            anchorW.jump(trigger); sw.jump(tw); sh.jump(th); sr.jump(tr); measured[0] = true; return
        }
        val spring = if (isOpen) GROW else SHRINK
        if (anchorGoal[0] != trigger) { anchorGoal[0] = trigger; anchorW.animateTo(scope, trigger, WIDTH.spec(.5f)) }
        if (goals[0] != tw) { goals[0] = tw; sw.animateTo(scope, tw, spring.spec(.5f)) }
        if (goals[1] != th) { goals[1] = th; sh.animateTo(scope, th, spring.spec(.5f)) }
        if (goals[2] != tr) { goals[2] = tr; sr.animateTo(scope, tr, spring.spec(.05f)) }
    }
    fun updateSize(i: Int, v: Float) { if (sizes[i] != v) { sizes[i] = v; if (i != 3 || liveOpen[0]) place(measured[0]) } }

    var floating by remember { mutableStateOf(false) }
    var portalShown by remember { mutableStateOf(false) }
    var listMounted by remember { mutableStateOf(false) }
    val openSeen = remember { booleanArrayOf(false) }
    if (openSeen[0] != open) {
        openSeen[0] = open
        if (open) { floating = true; listMounted = true }
        SideEffect { liveOpen[0] = open; place(true) }
    }
    LaunchedEffect(open) {
        if (open) { frameDelay(16); runCatching { searchFocus.requestFocus() }; return@LaunchedEffect }
        if (!listMounted) return@LaunchedEffect
        frameDelay(100)
        listMounted = false
        while (sw.isAnimating || sh.isAnimating || sr.isAnimating) withFrameNanos { }
        floating = false
        portalShown = false
    }
    LaunchedEffect(Unit) { if (defaultOpen) { withFrameNanos { }; withFrameNanos { }; openList() } }
    if (open) DismissOnOutsidePress({
        val a = host?.boundsOf(anchorCoords[0]) ?: return@DismissOnOutsidePress emptyList()
        listOf(Rect(a.left - r1, a.top - r1, a.left - r1 + sw.value, a.top - r1 + sh.value))
    }) { close(null) }

    // Highlight rows.
    val rowBounds = remember { mutableStateMapOf<String, Pair<Float, Float>>() }
    val hy = remember { SpringValue(0f) }
    val hh = remember { SpringValue(0f) }
    val ho = remember { Animatable(0f) }
    val scroll = rememberScrollState()
    resetScroll[0] = { scope.launch { scroll.scrollTo(0) } }
    val hlGoal = remember { floatArrayOf(-1f) }
    val target = if (open) activeKey?.let { rowBounds[it] } else null
    LaunchedEffect(target, open) {
        if (target == null) { ho.animateTo(0f, if (reduced || !open) tween(0) else tween(120, easing = ArcMotion.Ease.standard)); return@LaunchedEffect }
        val (top, height) = target
        if (ho.value < .05f || reduced) { hy.jump(top); hh.jump(height); hlGoal[0] = top }
        else if (hlGoal[0] != top) { hlGoal[0] = top; hy.animateTo(scope, top, PGLIDE.spec(.5f)); hh.animateTo(scope, height, PGLIDE.spec(.5f)) }
        if (scrollIntent[0]) {
            scrollIntent[0] = false
            val pad = with(density) { 6.dp.toPx() }
            val vp = scroll.viewportSize.toFloat()
            if (vp > 0f) {
                if (top < scroll.value + pad) scroll.scrollTo((top - pad).roundToInt())
                else if (top + height > scroll.value + vp - pad) scroll.scrollTo((top + height - vp + pad).roundToInt())
            }
        }
        ho.animateTo(1f, if (reduced) tween(0) else tween(120, easing = ArcMotion.Ease.enter))
    }

    /* ---------- Chrome ---------- */
    val numberSrc = remember { MutableInteractionSource() }
    val numberFocused by numberSrc.collectIsFocusedAsState()
    val controlSrc = remember { MutableInteractionSource() }
    val controlHovered by controlSrc.collectIsHoveredAsState()
    val invalid = message != null
    val fast = if (reduced) tween<Float>(0) else ArcMotion.tween(ArcMotion.Duration.fast)
    val edge by animateCssColorAsState(
        when { invalid -> c.danger; numberFocused || (controlHovered && !disabled) -> c.foreground; else -> c.borderStrong }, fast,
    )
    val dividerAlpha by animateFloatAsState(if (open) 0f else 1f, fast)
    val shapeBg by animateCssColorAsState(if (disabled) c.surface.copy(alpha = 0f) else if (open) c.surfaceRaised else c.surface, fast)
    val shadowT by animateFloatAsState(if (open) 1f else 0f, if (reduced) tween(0) else ArcMotion.tween(ArcMotion.Duration.considered))
    val edgeAlpha by animateFloatAsState(if (open) 1f else 0f, fast)
    val chevron by animateFloatAsState(if (open) 180f else 0f, if (reduced) tween(0) else PGLIDE.spec(.05f))
    val body = ArcTheme.fonts.body(ArcTextSize.sm)
    val em = with(density) { body.fontSize.toDp() }
    val flagStyle = TextStyle(fontSize = 17.sp, lineHeight = 1.em, fontWeight = FontWeight.Normal)
    val dialStyle = body.copy(fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum")

    @Composable
    fun Face(entry: ArcPhoneCountry, color: Color) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(20.dp), contentAlignment = Alignment.Center) { ArcText(phoneFlagOf(entry.iso), style = flagStyle, maxLines = 1) }
            ArcText("+${entry.dial}", style = dialStyle, color = color, maxLines = 1)
        }
    }

    val visual: @Composable () -> Unit = {
        val shape = RoundedCornerShape(with(density) { sr.value.toDp() })
        val shadow = lerpShadow(arc.compose.theme.ArcShadow.None, ArcTheme.shadows.floating, shadowT)
        Box(
            Modifier
                .layout { m, _ ->
                    val w = sw.value.roundToInt().coerceAtLeast(0); val h = sh.value.roundToInt().coerceAtLeast(0)
                    val p = m.measure(Constraints.fixed(w, h))
                    val o = if (open) -r1.roundToInt() else 0
                    layout(w, h) { p.place(o, o) }
                }
                .boxShadow(shadow, shape)
                .clip(shape)
                .background(shapeBg)
                .drawWithContent {
                    drawContent()
                    if (edgeAlpha > 0f) {
                        val s = 1.dp.toPx()
                        drawRoundRect(c.border.copy(alpha = c.border.alpha * edgeAlpha), Offset(s / 2, s / 2), Size(size.width - s, size.height - s), CornerRadius(sr.value - s / 2), style = Stroke(s))
                    }
                },
        ) {
            val lid = with(density) { sizes[1].toDp() }
            // The lid: the country button, or the search row while the list is open.
            Box(Modifier.fillMaxWidth().height(lid)) {
                val tSrc = remember { MutableInteractionSource() }
                val tHover by tSrc.collectIsHoveredAsState()
                val tPress by tSrc.collectIsPressedAsState()
                val tBg by animateCssColorAsState(if (!open && !disabled && (tHover || tPress)) c.surfaceMuted else c.surfaceMuted.copy(alpha = 0f), fast)
                val slotAlpha by animateFloatAsState(if (open) 0f else 1f, if (reduced) tween(0) else tween(ArcMotion.Duration.instant, easing = ArcMotion.Ease.standard))
                Box(
                    Modifier
                        .padding(3.dp)
                        .fillMaxSize()
                        .background(tBg, RoundedCornerShape(ArcRadius.control - 4.dp))
                        .focusRequester(triggerFocus)
                        .hoverable(tSrc, !disabled && !open)
                        .clickable(tSrc, null, enabled = !disabled && !open, role = Role.Button) { openList() }
                        .onPreviewKeyEvent { e ->
                            if (e.type != KeyEventType.KeyDown || open) return@onPreviewKeyEvent false
                            when (e.key) {
                                Key.DirectionDown, Key.DirectionUp -> { openList(); true }
                                else -> {
                                    val cp = e.utf16CodePoint
                                    if (cp > 32 && cp < 0xD800) { openList(cp.toChar().toString()); true } else false
                                }
                            }
                        }
                        .semantics { contentDescription = "Country, ${current.name} +${current.dial}" }
                        .padding(start = 9.dp, end = 33.dp)
                        .alpha(slotAlpha),
                    contentAlignment = Alignment.CenterStart,
                ) { RollLayer(current.iso, roll, em, reduced) { Face(current, c.foreground) } }

                if (listMounted) SearchRow(open, query, reduced, searchFocus, ::onQuery, onClose = { close(triggerFocus) }) { e ->
                    val at = rows.indexOfFirst { it.key == activeKey }
                    when (e) {
                        Key.DirectionDown -> { move(rows.getOrNull(min(rows.size - 1, at + 1))?.key); true }
                        Key.DirectionUp -> { move(rows.getOrNull(max(0, at - 1))?.key); true }
                        Key.PageDown -> { move(rows.getOrNull(min(rows.size - 1, at + PAGE))?.key); true }
                        Key.PageUp -> { move(rows.getOrNull(max(0, at - PAGE))?.key); true }
                        Key.Enter, Key.NumPadEnter -> { pick(rows.getOrNull(at)?.entry); true }
                        Key.Escape -> { close(triggerFocus); true }
                        else -> false
                    }
                }
                ArcIconView(
                    ArcIcon.ChevronDown, Modifier.align(Alignment.CenterEnd).padding(end = 12.dp).graphicsLayer { rotationZ = chevron },
                    size = 16.dp, color = c.textMuted, strokeWidth = 1.75f,
                )
            }
            // The list hangs under the lid at its final width, so rows never reflow while the surface springs open.
            if (listMounted) {
                val fa = remember { Animatable(0f) }
                val fy = remember { Animatable(-6f) }
                val fb = remember { Animatable(ArcMotion.Blur.subtle.toFloat()) }
                LaunchedEffect(open) {
                    if (open) coroutineScope {
                        if (reduced) { fy.snapTo(0f); fb.snapTo(0f); fa.animateTo(1f, tween(120)); return@coroutineScope }
                        launch { fy.animateTo(0f, GROW.spec(.01f)) }
                        launch { fa.animateTo(1f, tween(200, 40, ArcMotion.Ease.enter)) }
                        launch { fb.animateTo(0f, tween(220, 40, ArcMotion.Ease.enter)) }
                    } else coroutineScope {
                        val t = tween<Float>(100, easing = ArcMotion.Ease.standard)
                        launch { fa.animateTo(0f, t) }
                        if (!reduced) { launch { fy.animateTo(-6f, t) }; launch { fb.animateTo(ArcMotion.Blur.subtle.toFloat(), t) } }
                    }
                }
                Box(
                    Modifier
                        .offset(y = lid)
                        .layout { m, _ ->
                            val p = m.measure(Constraints.fixedWidth(sizes[2].roundToInt().coerceAtLeast(0)))
                            updateSize(3, p.height.toFloat())
                            layout(p.width, p.height) { p.place(0, 0) }
                        }
                        .motionFrame({ MotionFrame(alpha = fa.value, y = fy.value.dp, blur = fb.value.dp) })
                        .padding(start = 6.dp, end = 6.dp, bottom = 6.dp),
                ) {
                    Box(Modifier.padding(horizontal = 8.dp).fillMaxWidth().height(1.dp).background(c.borderSubtle))
                    PhoneList(
                        sections, rows, current, activeKey, query.text.trim(), scroll, rowBounds, hy, hh, ho,
                        onActive = { if (it != activeKey) active = it }, onPick = { pick(it) },
                    )
                }
            }
        }
    }

    Column(modifier) {
        if (!hideLabel) ArcText(label, Modifier.padding(bottom = 8.dp), style = body.copy(fontWeight = FontWeight.Medium), color = c.foreground)
        val shapeOuter = RoundedCornerShape(ArcRadius.control)
        Row(
            Modifier
                .fillMaxWidth()
                .height(ArcControlHeight.md)
                .onGloballyPositioned { controlCoords[0] = it; updateSize(2, min(with(density) { PANEL_MAX.dp.toPx() }, it.size.width.toFloat())) }
                .alpha(if (disabled) .5f else 1f)
                .background(if (disabled) c.surfaceMuted else c.surface, shapeOuter)
                .border(1.dp, edge, shapeOuter)
                .hoverable(controlSrc, !disabled)
                .padding(1.dp),
        ) {
            // The anchor holds the closed button's place and springs to a new width when the calling code changes length.
            Box(
                Modifier
                    .fillMaxHeight()
                    .onSizeChanged { updateSize(1, it.height.toFloat()) }
                    .onGloballyPositioned { anchorCoords[0] = it }
                    .layout { m, cs ->
                        val p = m.measure(cs.copy(minWidth = 0, maxWidth = Constraints.Infinity))
                        val w = if (anchorW.value < 0f) p.width else anchorW.value.roundToInt()
                        layout(w, cs.maxHeight) { p.place(0, 0) }
                    }
                    .drawWithContent {
                        drawContent()
                        if (dividerAlpha > 0f) {
                            val t = 10.dp.toPx()
                            drawRect(c.border.copy(alpha = c.border.alpha * dividerAlpha), Offset(size.width - r1, t), Size(r1, size.height - 2 * t))
                        }
                    },
            ) {
                // Sizes the closed button: same padding and content, so the width spring has a target before anything moves.
                // The web's sizing copy has no gap between the flag and the code; only the visible layer does.
                Row(Modifier.alpha(0f).onSizeChanged { updateSize(0, it.width.toFloat()) }.padding(start = 12.dp, end = 36.dp)) {
                    Box(Modifier.width(20.dp)) { ArcText(phoneFlagOf(current.iso), style = flagStyle, maxLines = 1) }
                    ArcText("+${current.dial}", style = dialStyle, maxLines = 1)
                }
                if (!floating || !portalShown) Box(Modifier.layout { m, _ ->
                    val p = m.measure(Constraints())
                    layout(0, 0) { p.place(0, 0) }
                }) { visual() }
            }
            // The number and its guide share one box.
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                val numberStyle = body.copy(fontFeatureSettings = "tnum")
                val guideColor = c.textMuted.copy(alpha = c.textMuted.alpha * .72f)
                ArcText(
                    buildAnnotatedString { withStyle(SpanStyle(color = Color.Transparent)) { append(formatted) }; append(guide) },
                    Modifier.padding(start = 12.dp, end = 36.dp), style = numberStyle, color = guideColor, maxLines = 1, overflow = TextOverflow.Clip,
                )
                BasicTextField(
                    value = TextFieldValue(formatted, TextRange(selection.start.coerceIn(0, formatted.length), selection.end.coerceIn(0, formatted.length))),
                    onValueChange = { tf ->
                        if (tf.text == formatted) { selection = tf.selection; return@BasicTextField }
                        val raw = tf.text
                        if (raw.contains('+') && raw.length > formatted.length + 1 || (raw.trimStart().startsWith("00") && onlyDigits(raw).length > 6)) {
                            val parsed = parsePhoneNumber(raw.drop(max(0, raw.indexOf('+'))), pool)
                            if (parsed != null && parsed.second.isNotEmpty()) { setNumber(parsed.second, parsed.second.length, parsed.first); return@BasicTextField }
                        }
                        if (raw.contains('+')) { openList("+"); return@BasicTextField }
                        val caret = tf.selection.start
                        setNumber(onlyDigits(raw), onlyDigits(raw.take(caret)).length)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(numberFocus)
                        .onFocusChanged { if (!it.isFocused && numberWasFocused[0]) touched = digits.isNotEmpty(); numberWasFocused[0] = it.isFocused }
                        .semantics { contentDescription = label }
                        .onPreviewKeyEvent { e ->
                            if (disabled || e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            val s = selection
                            if (!s.collapsed) return@onPreviewKeyEvent false
                            if (e.key == Key.Backspace && s.start > 0 && !formatted[s.start - 1].isDigit()) {
                                val index = onlyDigits(formatted.take(s.start)).length
                                if (index > 0) setNumber(digits.take(index - 1) + digits.drop(index), index - 1)
                                return@onPreviewKeyEvent true
                            }
                            if (e.key == Key.Delete && s.start < formatted.length && !formatted[s.start].isDigit()) {
                                val index = onlyDigits(formatted.take(s.start)).length
                                setNumber(digits.take(index) + digits.drop(index + 1), index)
                                return@onPreviewKeyEvent true
                            }
                            false
                        }
                        .padding(start = 12.dp, end = 36.dp),
                    enabled = !disabled,
                    textStyle = numberStyle.copy(color = c.foreground),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    interactionSource = numberSrc,
                    cursorBrush = SolidColor(c.foreground),
                )
                ValidCheck(status == ArcPhoneStatus.Valid, reduced, Modifier.align(Alignment.CenterEnd).padding(end = 12.dp))
            }
        }
        val exit = WordExit(100, ArcMotion.Ease.standard)
        ArcFieldMessage(if (message == null) description else null, c.textMuted, exit)
        ArcFieldMessage(message, c.danger, exit, alert = true)
    }

    if (floating) Portal(30f) {
        Box(Modifier.fillMaxSize().layout { m, cs ->
            val p = m.measure(Constraints())
            val a = host?.boundsOf(anchorCoords[0]) ?: Rect.Zero
            layout(cs.maxWidth, cs.maxHeight) { if (a != Rect.Zero) p.place(IntOffset(a.left.roundToInt(), a.top.roundToInt())) }
        }.onPlaced { if (!portalShown && host?.boundsOf(anchorCoords[0]).let { it != null && it != Rect.Zero }) portalShown = true }) { visual() }
    }
}

/** The flag and calling code roll in the direction of the list: a country further down rises from below. */
@Composable
private fun RollLayer(key: String, dir: Int, em: Dp, reduced: Boolean, content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    class Layer(val id: Int, val key: String, val dir: Int, entering: Boolean) {
        val a = Animatable(if (entering) 0f else 1f)
        val y = Animatable(if (entering && !reduced) dir * .6f else 0f)
        val b = Animatable(if (entering && !reduced) ArcMotion.Blur.soft.toFloat() else 0f)
        var content: @Composable () -> Unit = {}
    }
    val layers = remember { mutableStateListOf<Layer>() }
    val ids = remember { intArrayOf(0) }
    if (layers.isEmpty()) layers.add(Layer(ids[0]++, key, dir, false))
    val top = layers.last()
    if (top.key != key) {
        val old = top
        val l = Layer(ids[0]++, key, dir, true)
        layers.add(l)
        scope.launch {
            val t = tween<Float>(120, easing = ArcMotion.Ease.standard)
            coroutineScope {
                launch { old.a.animateTo(0f, if (reduced) tween(80) else t) }
                if (!reduced) { launch { old.y.animateTo(-dir * .5f, t) }; launch { old.b.animateTo(ArcMotion.Blur.subtle.toFloat(), t) } }
            }
            layers.remove(old)
        }
        scope.launch {
            coroutineScope {
                launch { l.a.animateTo(1f, if (reduced) tween(120) else tween(200, easing = ArcMotion.Ease.enter)) }
                if (!reduced) {
                    launch { l.y.animateTo(0f, PGLIDE.spec(.001f)) }
                    launch { l.b.animateTo(0f, tween(220, easing = ArcMotion.Ease.enter)) }
                }
            }
        }
    }
    layers.last().content = content
    Box(Modifier.wrapContentWidth(Alignment.Start, unbounded = true), contentAlignment = Alignment.CenterStart) {
        for (l in layers) androidx.compose.runtime.key(l.id) {
            Box(Modifier.motionFrame({ MotionFrame(alpha = l.a.value, y = em * l.y.value, blur = l.b.value.dp) })) { l.content() }
        }
    }
}

@Composable
private fun SearchRow(
    open: Boolean, query: TextFieldValue, reduced: Boolean, focus: FocusRequester, onQuery: (TextFieldValue) -> Unit, onClose: () -> Unit, onKey: (Key) -> Boolean,
) {
    val c = ArcTheme.colors
    val a = remember { Animatable(0f) }
    val b = remember { Animatable(if (reduced) 0f else ArcMotion.Blur.subtle.toFloat()) }
    LaunchedEffect(open) {
        if (open) coroutineScope {
            val t = tween<Float>(180, if (reduced) 0 else 50, ArcMotion.Ease.enter)
            launch { a.animateTo(1f, t) }; launch { b.animateTo(0f, t) }
        } else coroutineScope {
            val t = tween<Float>(100, easing = ArcMotion.Ease.standard)
            launch { a.animateTo(0f, t) }; if (!reduced) launch { b.animateTo(ArcMotion.Blur.subtle.toFloat(), t) }
        }
    }
    val body = ArcTheme.fonts.body(ArcTextSize.sm)
    Row(
        Modifier.fillMaxSize().motionFrame({ MotionFrame(alpha = a.value, blur = b.value.dp) }).padding(start = 13.dp, end = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArcIconView(ArcIcon.Search, size = 16.dp, color = c.textMuted, strokeWidth = 1.75f)
        BasicTextField(
            value = query, onValueChange = onQuery, enabled = open,
            modifier = Modifier.weight(1f).focusRequester(focus).semantics { contentDescription = "Search countries or calling codes" }
                .onPreviewKeyEvent { e -> if (e.type == KeyEventType.KeyDown) onKey(e.key) else false },
            textStyle = body.copy(color = c.foreground), singleLine = true, cursorBrush = SolidColor(c.foreground),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.text.isEmpty()) ArcText("Country or code", style = body, color = c.textMuted, maxLines = 1)
                    inner()
                }
            },
        )
        ClearSearch(query.text.isNotEmpty(), reduced) { onQuery(TextFieldValue("")); runCatching { focus.requestFocus() } }
        val src = remember { MutableInteractionSource() }
        val hov by src.collectIsHoveredAsState()
        val bg by animateCssColorAsState(if (hov) c.foreground.copy(alpha = c.foreground.alpha * .08f) else c.foreground.copy(alpha = 0f), ArcMotion.tween(ArcMotion.Duration.fast))
        Box(
            Modifier.size(36.dp).background(bg, ArcRadius.pill).hoverable(src)
                .clickable(src, null, role = Role.Button) { onClose() }.semantics { contentDescription = "Close country list" },
        )
    }
}

@Composable
private fun ClearSearch(shown: Boolean, reduced: Boolean, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val p = remember { Animatable(if (shown) 1f else 0f) }
    var mounted by remember { mutableStateOf(shown) }
    LaunchedEffect(shown) {
        if (shown) { mounted = true; p.animateTo(1f, if (reduced) tween(0) else PGLIDE.spec(.001f)) }
        else { p.animateTo(0f, tween(100)); mounted = false }
    }
    if (!mounted) return
    val src = remember { MutableInteractionSource() }
    val hov by src.collectIsHoveredAsState()
    val fg by animateCssColorAsState(if (hov) c.foreground else c.textSecondary, ArcMotion.tween(ArcMotion.Duration.fast))
    Box(
        Modifier
            .graphicsLayer { alpha = p.value.coerceIn(0f, 1f); val s = .6f + .4f * p.value; scaleX = s; scaleY = s }
            .size(24.dp)
            .background(c.foreground.copy(alpha = c.foreground.alpha * .08f), ArcRadius.pill)
            .hoverable(src)
            .clickable(src, null, role = Role.Button) { onClick() }
            .semantics { contentDescription = "Clear search" },
        contentAlignment = Alignment.Center,
    ) { ArcIconView(ArcIcon.X, size = 14.dp, color = fg, strokeWidth = 1.75f) }
}

@Composable
private fun PhoneList(
    sections: List<PhoneSection>, rows: List<PhoneRow>, current: ArcPhoneCountry, activeKey: String?, query: String, scroll: ScrollState,
    rowBounds: MutableMap<String, Pair<Float, Float>>, hy: SpringValue, hh: SpringValue, ho: Animatable<Float, *>,
    onActive: (String) -> Unit, onPick: (ArcPhoneCountry) -> Unit,
) {
    val c = ArcTheme.colors
    val optionsCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    Box(Modifier.heightIn(max = 280.dp).verticalScroll(scroll).padding(top = 6.dp)) {
        Box(Modifier.onGloballyPositioned { optionsCoords[0] = it }) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .layout { m, cs ->
                        val h = hh.value.roundToInt().coerceAtLeast(0)
                        val p = m.measure(Constraints.fixed(cs.maxWidth, h))
                        layout(cs.maxWidth, 0) { p.placeWithLayer(0, hy.value.roundToInt()) { alpha = ho.value } }
                    }
                    .background(c.foreground.copy(alpha = c.foreground.alpha * .065f), RoundedCornerShape(16.dp)),
            )
            Column {
                sections.forEachIndexed { si, section ->
                    Column(Modifier.padding(top = if (si > 0) 6.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (section.label != null) ArcText(section.label, Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 4.dp),
                            style = ArcTheme.fonts.body(ArcTextSize.xs), color = c.textMuted)
                        section.rows.forEach { row ->
                            PhoneOption(row, row.entry.iso == current.iso, row.key == activeKey,
                                Modifier.onGloballyPositioned { co ->
                                    val base = optionsCoords[0] ?: return@onGloballyPositioned
                                    if (!co.isAttached || !base.isAttached) return@onGloballyPositioned
                                    val y = base.localPositionOf(co, Offset.Zero).y
                                    val b = y to co.size.height.toFloat()
                                    if (rowBounds[row.key] != b) rowBounds[row.key] = b
                                },
                                { onActive(row.key) }) { onPick(row.entry) }
                        }
                    }
                }
                if (rows.isEmpty()) ArcText("No countries match “$query”", Modifier.padding(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 14.dp),
                    style = ArcTheme.fonts.body(ArcTextSize.sm), color = c.textMuted)
            }
        }
    }
}

@Composable
private fun PhoneOption(row: PhoneRow, selected: Boolean, active: Boolean, modifier: Modifier, onMove: () -> Unit, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val fast = if (reduced) tween<Float>(0) else ArcMotion.tween(ArcMotion.Duration.fast)
    val fg by animateCssColorAsState(if (active || selected) c.foreground else c.textSecondary, fast)
    val checkAlpha by animateFloatAsState(if (selected) 1f else 0f, fast)
    val checkScale by animateFloatAsState(if (selected) 1f else .6f, if (reduced) tween(0) else tween(ArcMotion.Duration.spring, easing = ArcMotion.Ease.spring))
    val sm = ArcTheme.fonts.body(ArcTextSize.sm)
    Row(
        modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 36.dp)
            .pointerInput(Unit) { awaitPointerEventScope { while (true) { val e = awaitPointerEvent(); if (e.type == PointerEventType.Move && e.changes.any { it.position != it.previousPosition }) onMove() } } }
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { onClick() }
            .semantics { this.selected = selected; contentDescription = "${row.entry.name} +${row.entry.dial}" }
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(20.dp), contentAlignment = Alignment.Center) {
            ArcText(phoneFlagOf(row.entry.iso), style = TextStyle(fontSize = 17.sp, lineHeight = 1.em), maxLines = 1)
        }
        ArcText(row.entry.name, Modifier.weight(1f), style = sm.copy(fontWeight = FontWeight.Medium), color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
        ArcText("+${row.entry.dial}", style = ArcTheme.fonts.body(ArcTextSize.xs).copy(fontFeatureSettings = "tnum"), color = c.textMuted)
        Box(Modifier.size(16.dp).graphicsLayer { alpha = checkAlpha; scaleX = checkScale; scaleY = checkScale }, contentAlignment = Alignment.Center) {
            ArcIconView(ArcIcon.Check, size = 16.dp, color = c.foreground, strokeWidth = 1.75f)
        }
    }
}

@Composable
private fun ValidCheck(shown: Boolean, reduced: Boolean, modifier: Modifier) {
    val c = ArcTheme.colors
    val scope = rememberCoroutineScope()
    var mounted by remember { mutableStateOf(shown) }
    val a = remember { Animatable(if (shown) 1f else 0f) }
    val s = remember { SpringValue(1f) }
    val b = remember { Animatable(0f) }
    LaunchedEffect(shown) {
        if (shown) {
            mounted = true
            if (a.value == 0f && !reduced) { s.jump(.6f); b.snapTo(ArcMotion.Blur.subtle.toFloat()) }
            if (reduced) a.animateTo(1f, tween(120)) else coroutineScope {
                s.animateTo(scope, 1f, ArcMotion.Spring.snappy.spec(.001f))
                launch { b.animateTo(0f, ArcMotion.Spring.snappy.spec(.001f)) }
                launch { a.animateTo(1f, ArcMotion.Spring.snappy.spec(.001f)) }
            }
        } else if (mounted) {
            if (!reduced) s.animateTo(scope, .8f, tween(100))
            a.animateTo(0f, tween(100))
            mounted = false
        }
    }
    if (!mounted) return
    Box(
        modifier.size(18.dp).motionFrame({ MotionFrame(alpha = a.value, scale = s.value, blur = b.value.dp) }),
        contentAlignment = Alignment.Center,
    ) { ArcIconView(ArcIcon.Check, size = 16.dp, color = c.success, strokeWidth = 2f) }
}
