package arc.compose.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import arc.compose.color.animateCssColorAsState
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.delayed
import arc.compose.motion.presence
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.motion.frameDelay
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/* ================================================================================================
 * Shortcut model. A shortcut is a string such as "mod+shift+k". `mod` is ⌘ on Apple platforms and Ctrl elsewhere, so one
 * binding reads right everywhere. Keys come from the physical key, so ⌥K records as "alt+k" instead of "˚".
 * ============================================================================================== */

enum class ArcShortcutPlatform { Mac, Other;
    companion object { val current: ArcShortcutPlatform get() = if (isApplePlatform()) Mac else Other }
}

/** One key cap: what it shows, the physical key id it lights up for, and how it is spoken. */
data class ArcShortcutToken(val label: String, val id: String, val spoken: String)

/** A shortcut already in use, such as `ArcShortcutBinding("mod+k", "Command menu")`. */
data class ArcShortcutBinding(val shortcut: String, val label: String)

/** One key press: the physical key id ("k", "1", "enter", "meta", "shift"…, null for keys that never make a shortcut) and the held modifiers. */
data class ArcKeyStroke(val id: String?, val meta: Boolean = false, val ctrl: Boolean = false, val alt: Boolean = false, val shift: Boolean = false) {
    companion object {
        /** Reads a Compose key event. */
        fun of(event: KeyEvent) = ArcKeyStroke(ArcShortcuts.keyId(event.key), event.isMetaPressed, event.isCtrlPressed, event.isAltPressed, event.isShiftPressed)
    }
}

object ArcShortcuts {
    private val MODIFIER_ORDER = listOf("mod", "ctrl", "alt", "shift", "meta")
    private val BARE_MODIFIERS = setOf("meta", "ctrl", "alt", "shift")

    private val KEYS: List<Pair<Key, String>> by lazy {
        listOf(
            Key.A to "a", Key.B to "b", Key.C to "c", Key.D to "d", Key.E to "e", Key.F to "f", Key.G to "g", Key.H to "h", Key.I to "i",
            Key.J to "j", Key.K to "k", Key.L to "l", Key.M to "m", Key.N to "n", Key.O to "o", Key.P to "p", Key.Q to "q", Key.R to "r",
            Key.S to "s", Key.T to "t", Key.U to "u", Key.V to "v", Key.W to "w", Key.X to "x", Key.Y to "y", Key.Z to "z",
            Key.Zero to "0", Key.One to "1", Key.Two to "2", Key.Three to "3", Key.Four to "4", Key.Five to "5", Key.Six to "6", Key.Seven to "7", Key.Eight to "8", Key.Nine to "9",
            Key.NumPad0 to "0", Key.NumPad1 to "1", Key.NumPad2 to "2", Key.NumPad3 to "3", Key.NumPad4 to "4", Key.NumPad5 to "5", Key.NumPad6 to "6", Key.NumPad7 to "7", Key.NumPad8 to "8", Key.NumPad9 to "9",
            Key.Comma to ",", Key.Period to ".", Key.Slash to "/", Key.Semicolon to ";", Key.Apostrophe to "'", Key.LeftBracket to "[", Key.RightBracket to "]",
            Key.Backslash to "\\", Key.Minus to "-", Key.Equals to "=", Key.Grave to "`",
            Key.Spacebar to "space", Key.Enter to "enter", Key.NumPadEnter to "enter", Key.Escape to "escape", Key.Backspace to "backspace", Key.Delete to "delete", Key.Tab to "tab",
            Key.DirectionUp to "up", Key.DirectionDown to "down", Key.DirectionLeft to "left", Key.DirectionRight to "right",
            Key.MoveHome to "home", Key.MoveEnd to "end", Key.PageUp to "pageup", Key.PageDown to "pagedown",
            Key.F1 to "f1", Key.F2 to "f2", Key.F3 to "f3", Key.F4 to "f4", Key.F5 to "f5", Key.F6 to "f6", Key.F7 to "f7", Key.F8 to "f8", Key.F9 to "f9", Key.F10 to "f10", Key.F11 to "f11", Key.F12 to "f12",
            Key.MetaLeft to "meta", Key.MetaRight to "meta", Key.CtrlLeft to "ctrl", Key.CtrlRight to "ctrl", Key.AltLeft to "alt", Key.AltRight to "alt", Key.ShiftLeft to "shift", Key.ShiftRight to "shift",
        )
    }

    /** The physical key id for a key, or null for keys that never make a shortcut, such as Caps Lock. The first match wins, so
     *  Android's Delete (its Backspace) reads as "backspace". */
    fun keyId(key: Key): String? = KEYS.firstOrNull { it.first == key }?.second

    private fun split(shortcut: String): Pair<MutableSet<String>, String> {
        val parts = shortcut.lowercase().split("+").map { it.trim() }.filter { it.isNotEmpty() }
        return parts.filter { it in MODIFIER_ORDER }.toMutableSet() to (parts.lastOrNull { it !in MODIFIER_ORDER } ?: "")
    }

    /** One spelling per combination: on a Mac, Command is `mod`; elsewhere, Ctrl is. Modifiers come in a fixed order. */
    fun normalize(shortcut: String, platform: ArcShortcutPlatform): String {
        val (mods, key) = split(shortcut)
        if (platform == ArcShortcutPlatform.Mac && mods.remove("meta")) mods.add("mod")
        if (platform == ArcShortcutPlatform.Other && mods.remove("ctrl")) mods.add("mod")
        return (MODIFIER_ORDER.filter { it in mods } + key).filter { it.isNotEmpty() }.joinToString("+")
    }

    /** Reads a key press into a shortcut string, or null while only modifiers are down. */
    fun fromStroke(stroke: ArcKeyStroke, platform: ArcShortcutPlatform): String? {
        val key = stroke.id ?: return null
        if (key in BARE_MODIFIERS) return null
        val mac = platform == ArcShortcutPlatform.Mac
        val mods = buildList {
            if (if (mac) stroke.meta else stroke.ctrl) add("mod")
            if (mac && stroke.ctrl) add("ctrl")
            if (stroke.alt) add("alt")
            if (stroke.shift) add("shift")
            if (!mac && stroke.meta) add("meta")
        }
        return normalize((mods + key).joinToString("+"), platform)
    }

    /** True when a key press is this shortcut. Use it to run the action a recorded shortcut is bound to. */
    fun matches(stroke: ArcKeyStroke, shortcut: String, platform: ArcShortcutPlatform): Boolean =
        fromStroke(stroke, platform)?.let { it == normalize(shortcut, platform) } ?: false

    private val MAC_KEYS = mapOf("enter" to ("↩" to "Return"), "backspace" to ("⌫" to "Delete"), "delete" to ("⌦" to "Forward delete"), "tab" to ("⇥" to "Tab"), "escape" to ("esc" to "Escape"))
    private val SHARED_KEYS = mapOf(
        "space" to ("Space" to "Space"), "enter" to ("Enter" to "Enter"), "escape" to ("Esc" to "Escape"), "backspace" to ("Backspace" to "Backspace"), "delete" to ("Del" to "Delete"), "tab" to ("Tab" to "Tab"),
        "up" to ("↑" to "Up arrow"), "down" to ("↓" to "Down arrow"), "left" to ("←" to "Left arrow"), "right" to ("→" to "Right arrow"), "home" to ("Home" to "Home"), "end" to ("End" to "End"),
        "pageup" to ("PgUp" to "Page up"), "pagedown" to ("PgDn" to "Page down"),
        "," to ("," to "Comma"), "." to ("." to "Period"), "/" to ("/" to "Slash"), ";" to (";" to "Semicolon"), "'" to ("'" to "Quote"), "[" to ("[" to "Left bracket"), "]" to ("]" to "Right bracket"),
        "\\" to ("\\" to "Backslash"), "-" to ("-" to "Minus"), "=" to ("=" to "Equals"), "`" to ("`" to "Backtick"),
    )

    /** Key caps for a shortcut in platform order: ⌃ ⌥ ⇧ ⌘ on a Mac, Ctrl Alt Shift Win elsewhere. */
    fun tokens(shortcut: String, platform: ArcShortcutPlatform): List<ArcShortcutToken> {
        val (mods, key) = split(normalize(shortcut, platform))
        val out = mutableListOf<ArcShortcutToken>()
        if (platform == ArcShortcutPlatform.Mac) {
            if ("ctrl" in mods) out += ArcShortcutToken("⌃", "ctrl", "Control")
            if ("alt" in mods) out += ArcShortcutToken("⌥", "alt", "Option")
            if ("shift" in mods) out += ArcShortcutToken("⇧", "shift", "Shift")
            if ("mod" in mods || "meta" in mods) out += ArcShortcutToken("⌘", "meta", "Command")
        } else {
            if ("mod" in mods || "ctrl" in mods) out += ArcShortcutToken("Ctrl", "ctrl", "Control")
            if ("alt" in mods) out += ArcShortcutToken("Alt", "alt", "Alt")
            if ("shift" in mods) out += ArcShortcutToken("Shift", "shift", "Shift")
            if ("meta" in mods) out += ArcShortcutToken("Win", "meta", "Windows")
        }
        if (key.isNotEmpty()) {
            val named = (if (platform == ArcShortcutPlatform.Mac) MAC_KEYS[key] else null) ?: SHARED_KEYS[key]
            out += if (named != null) ArcShortcutToken(named.first, key, named.second) else ArcShortcutToken(key.uppercase(), key, key.uppercase())
        }
        return out
    }

    /** "⌘⇧K" on a Mac, "Ctrl+Shift+K" elsewhere, plus a spoken form for assistive technology. */
    fun format(shortcut: String, platform: ArcShortcutPlatform): Pair<String, String> {
        val t = tokens(shortcut, platform)
        return t.joinToString(if (platform == ArcShortcutPlatform.Mac) "" else "+") { it.label } to t.joinToString(" ") { it.spoken }
    }
}

/* ================================================================================================
 * Held keys. Compose has no window-wide key listener, so attach [trackPressedKeys] near the root of the screen.
 * ============================================================================================== */

@Stable
class ArcPressedKeys {
    var keys: Set<String> by mutableStateOf(emptySet())
        private set
    fun down(stroke: ArcKeyStroke) { stroke.id?.let { if (it !in keys) keys = keys + it } }
    fun up(stroke: ArcKeyStroke) {
        val next = keys.toMutableSet()
        stroke.id?.let { next.remove(it) }
        // macOS drops the other keyups while Command is down, so they go with it.
        if (stroke.id == "meta") next.retainAll { it in setOf("ctrl", "alt", "shift") }
        if (!stroke.meta) next.remove("meta"); if (!stroke.ctrl) next.remove("ctrl"); if (!stroke.alt) next.remove("alt"); if (!stroke.shift) next.remove("shift")
        if (next != keys) keys = next
    }
    fun clear() { if (keys.isNotEmpty()) keys = emptySet() }
}

@Composable
fun rememberArcPressedKeys(): ArcPressedKeys = remember { ArcPressedKeys() }

/** Records every key that passes through this subtree into [keys], without consuming it. */
fun Modifier.trackPressedKeys(keys: ArcPressedKeys): Modifier = onPreviewKeyEvent { e ->
    when (e.type) { KeyEventType.KeyDown -> keys.down(ArcKeyStroke.of(e)); KeyEventType.KeyUp -> keys.up(ArcKeyStroke.of(e)) }
    false
}

/* ================================================================================================
 * Kbd and keys
 * ============================================================================================== */

enum class ArcKbdSize(internal val height: Dp, internal val padX: Dp, internal val radius: Dp) { Sm(22.dp, 5.dp, 7.dp), Md(26.dp, 7.dp, 8.dp) }

/** A key cap: a one pixel edge with a heavier bottom. Held, it drops a pixel and takes the accent. */
@Composable
fun ArcShortcutKbd(text: String, modifier: Modifier = Modifier, pressed: Boolean = false, size: ArcKbdSize = ArcKbdSize.Md, warning: Boolean = false) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    // Pressing runs every transition in 90ms; letting go goes back to the cap's own timings.
    val colorSpec: AnimationSpec<Float> = if (reduced) snap() else tween(if (pressed) 90 else ArcMotion.Duration.fast, easing = ArcMotion.Ease.standard)
    val moveSpec: AnimationSpec<Float> = if (reduced) snap() else tween(if (pressed) 90 else ArcMotion.Duration.spring, easing = ArcMotion.Ease.spring)
    val drop by animateFloatAsState(if (pressed && !reduced) 1f else 0f, moveSpec, label = "drop")
    val bottomW by animateFloatAsState(if (pressed) 1f else 2f, colorSpec, label = "bottom")
    val border by animateCssColorAsState(when { warning -> mixOklab(c.warning, c.borderStrong, .55f); pressed -> mixOklab(c.accent, c.borderStrong, .55f); else -> c.borderStrong }, colorSpec)
    val bg by animateCssColorAsState(when { warning -> mixOklab(c.warning, c.surfaceRaised, .12f); pressed -> c.accentSubtle; else -> c.surfaceRaised }, colorSpec)
    val fg by animateCssColorAsState(if (pressed && !warning) c.accentStrong else c.foreground, colorSpec)
    val style = ArcTheme.fonts.control(ArcTextSize.xs, FontWeight.Medium).copy(lineHeight = 1.em, fontFeatureSettings = "tnum")
    Layout(
        content = { BasicText(text, style = style, color = { fg }, maxLines = 1, softWrap = false) },
        modifier = modifier
            .graphicsLayer { translationY = drop * density }
            .drawBehind {
                val r = size.radius.toPx(); val one = 1.dp.toPx(); val b = bottomW * density
                val inner = RoundRect(
                    one, one, this.size.width - one, this.size.height - b,
                    topLeftCornerRadius = CornerRadius(r - one), topRightCornerRadius = CornerRadius(r - one),
                    bottomRightCornerRadius = CornerRadius(r - one, r - b), bottomLeftCornerRadius = CornerRadius(r - one, r - b),
                )
                // The edge is a ring, so a see-through fill (the held accent) does not show it through.
                val ring = Path().apply {
                    fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
                    addRoundRect(RoundRect(0f, 0f, this@drawBehind.size.width, this@drawBehind.size.height, CornerRadius(r)))
                    addRoundRect(inner)
                }
                drawPath(Path().apply { addRoundRect(inner) }, bg)
                drawPath(ring, border)
            },
    ) { ms, _ ->
        val p = ms[0].measure(Constraints())
        val h = size.height.roundToPx()
        val w = max(size.height.roundToPx(), ceil(p.width + 2 * size.padX.toPx() + 2 * density).toInt())
        layout(w, h) {
            // The content box sits inside a 1px top edge and the bottom edge plus 1px of padding.
            val top = density
            val bottom = h - bottomW * density - density
            p.place(((w - p.width) / 2f).roundToInt(), (top + (bottom - top - p.height) / 2f).roundToInt())
        }
    }
}

/** A shortcut as key caps. Caps whose key id is in [pressed] light up. */
@Composable
fun ArcShortcutKeys(shortcut: String, modifier: Modifier = Modifier, platform: ArcShortcutPlatform = ArcShortcutPlatform.current, pressed: Set<String> = emptySet(), size: ArcKbdSize = ArcKbdSize.Md) {
    val tokens = ArcShortcuts.tokens(shortcut, platform)
    Row(modifier.semantics(mergeDescendants = true) { contentDescription = tokens.joinToString(" ") { it.spoken } }, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        tokens.forEach { t -> ArcShortcutKbd(t.label, pressed = t.id in pressed, size = size) }
    }
}

/* ================================================================================================
 * ShortcutRecorder
 * ============================================================================================== */

private val RESERVED = listOf(
    ArcShortcutBinding("mod+w", "Close tab"), ArcShortcutBinding("mod+t", "New tab"), ArcShortcutBinding("mod+n", "New window"), ArcShortcutBinding("mod+q", "Quit"),
    ArcShortcutBinding("mod+l", "Address bar"), ArcShortcutBinding("mod+r", "Reload"), ArcShortcutBinding("mod+shift+t", "Reopen tab"),
    ArcShortcutBinding("mod+c", "Copy"), ArcShortcutBinding("mod+v", "Paste"), ArcShortcutBinding("mod+x", "Cut"), ArcShortcutBinding("mod+z", "Undo"), ArcShortcutBinding("mod+a", "Select all"),
)

private data class SrPending(val shortcut: String, val conflict: ArcShortcutBinding, val reserved: Boolean)
private enum class SrTone { Hint, Warning }
private data class SrMessage(val tone: SrTone, val key: String, val text: String, val strong: String? = null, val pending: SrPending? = null)

/** Drives a recorder from code, as a keyboard would: start recording, then send key presses. */
@Stable
class ArcShortcutRecorderController {
    internal var onStart: (() -> Unit)? = null
    internal var onKeyDown: ((ArcKeyStroke) -> Boolean)? = null
    internal var onKeyUp: ((ArcKeyStroke) -> Unit)? = null
    fun startRecording() { onStart?.invoke() }
    fun keyDown(stroke: ArcKeyStroke) { onKeyDown?.invoke(stroke) }
    fun keyUp(stroke: ArcKeyStroke) { onKeyUp?.invoke(stroke) }
}

private val MIO = ArcMotion.Ease.motionEaseInOut
private fun <T> mio(ms: Int, delayMs: Int = 0): FiniteAnimationSpec<T> = tween(ms, delayMs, MIO)

/**
 * A field that records a keyboard shortcut. Press it, then press the combination: held modifiers light up as caps while you
 * build the chord, the finished shortcut settles into place, and a combination that is already taken asks before it is used.
 * Escape cancels, Backspace clears, and the reset button restores the default.
 *
 * [onValueChange] gets the new shortcut and, after "Use anyway", the binding it was taken from, so the caller can unbind it.
 */
@Composable
fun ArcShortcutRecorder(
    label: String,
    modifier: Modifier = Modifier,
    hideLabel: Boolean = false,
    value: String? = null,
    controlled: Boolean = false,
    defaultValue: String? = null,
    onValueChange: (value: String?, replaced: ArcShortcutBinding?) -> Unit = { _, _ -> },
    resetValue: String? = defaultValue,
    bindings: List<ArcShortcutBinding> = emptyList(),
    warnReserved: Boolean = true,
    requireModifier: Boolean = true,
    platform: ArcShortcutPlatform = ArcShortcutPlatform.current,
    placeholder: String = "Record shortcut",
    description: String? = null,
    disabled: Boolean = false,
    controller: ArcShortcutRecorderController? = null,
) {
    val c = ArcTheme.colors
    val fonts = ArcTheme.fonts
    val reduced = ArcTheme.reducedMotion
    val scope = rememberCoroutineScope()

    var inner by remember { mutableStateOf(defaultValue) }
    val current = if (controlled) value else inner
    var recording by remember { mutableStateOf(false) }
    var live by remember { mutableStateOf(emptyList<String>()) }
    var pending by remember { mutableStateOf<SrPending?>(null) }
    var nudge by remember { mutableStateOf<String?>(null) }
    var settled by remember { mutableIntStateOf(0) }
    var focused by remember { mutableStateOf(false) }
    var pointerFocus by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }

    val latestChange by rememberUpdatedState(onValueChange)
    fun commit(next: String?, replaced: ArcShortcutBinding? = null) {
        pending = null; nudge = null
        if (!controlled) inner = next
        latestChange(next, replaced)
        settled++
    }
    fun start() {
        if (disabled) return
        pending = null; nudge = null; live = emptyList(); recording = true
    }
    fun stop() { recording = false; live = emptyList() }
    fun conflictFor(shortcut: String): SrPending? {
        val normal = ArcShortcuts.normalize(shortcut, platform)
        if (current != null && ArcShortcuts.normalize(current, platform) == normal) return null
        bindings.firstOrNull { ArcShortcuts.normalize(it.shortcut, platform) == normal }?.let { return SrPending(shortcut, it, false) }
        val reserved = if (warnReserved) RESERVED.firstOrNull { ArcShortcuts.normalize(it.shortcut, platform) == normal } else null
        return reserved?.let { SrPending(shortcut, it, true) }
    }
    fun liveMods(s: ArcKeyStroke) = buildList {
        val mac = platform == ArcShortcutPlatform.Mac
        if (s.ctrl && mac) add("ctrl")
        if (s.alt) add("alt")
        if (s.shift) add("shift")
        if (if (mac) s.meta else s.ctrl) add("mod")
        if (!mac && s.meta) add("meta")
    }
    /** True when the recorder keeps the key from the rest of the screen. */
    fun keyDown(s: ArcKeyStroke): Boolean {
        val bare = !s.meta && !s.ctrl && !s.alt && !s.shift
        if (!recording) {
            if ((s.id == "backspace" || s.id == "delete") && current != null) { commit(null); return true }
            return false
        }
        if (s.id == "tab" && bare) { stop(); return false }
        if (bare && s.id == "escape") { stop(); return true }
        if (bare && (s.id == "backspace" || s.id == "delete")) { stop(); commit(null); return true }
        val shortcut = ArcShortcuts.fromStroke(s, platform)
        if (shortcut == null) { live = liveMods(s); return true }
        val parts = shortcut.split("+")
        val strong = parts.any { it == "mod" || it == "ctrl" || it == "alt" || it == "meta" }
        val key = parts.last()
        if (requireModifier && !strong && !Regex("^f\\d+$").matches(key)) {
            nudge = if (platform == ArcShortcutPlatform.Mac) "Include ⌘, ⌃, or ⌥" else "Include Ctrl or Alt"
            live = liveMods(s)
            return true
        }
        stop()
        val conflict = conflictFor(shortcut)
        if (conflict != null) { pending = conflict; return true }
        commit(shortcut)
        return true
    }
    fun keyUp(s: ArcKeyStroke) { if (recording) live = liveMods(s) }

    controller?.let { ctl ->
        ctl.onStart = { pointerFocus = false; runCatching { focus.requestFocus() }; start() }
        ctl.onKeyDown = { keyDown(it) }
        ctl.onKeyUp = { keyUp(it) }
    }

    LaunchedEffect(settled) { if (settled > 0) { frameDelay(700); settled = 0 } }

    val shown = pending?.shortcut ?: current
    val tokens = when {
        recording -> ArcShortcuts.tokens(live.joinToString("+"), platform)
        shown != null -> ArcShortcuts.tokens(shown, platform)
        else -> emptyList()
    }
    val restoreTo = resetValue
    val canReset = !recording && (pending != null || current != restoreTo)
    val canClear = !recording && current != null && pending == null
    val message = pending?.let { SrMessage(SrTone.Warning, "c-${it.shortcut}", if (it.reserved) "Reserved for " else "Already used by ", it.conflict.label, it) }
        ?: nudge?.let { SrMessage(SrTone.Hint, "n-$it", it) }
        ?: if (recording) SrMessage(SrTone.Hint, "rec", "Esc to cancel, Backspace to clear")
        else description?.let { SrMessage(SrTone.Hint, "d", it) }

    val controlSrc = remember { MutableInteractionSource() }
    val hovered by controlSrc.collectIsHoveredAsState()
    val focusVisible = focused && !pointerFocus
    val fast: AnimationSpec<Float> = if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast)
    val borderColor by animateCssColorAsState(
        when {
            focusVisible -> c.foreground
            recording -> c.accent
            pending != null -> c.warning
            hovered && !disabled -> c.foreground
            else -> c.borderStrong
        }, fast,
    )
    val bgColor by animateCssColorAsState(if (disabled) c.surfaceMuted else if (recording) mixOklab(c.accent, c.surface, .04f) else c.surface, fast)

    Column(modifier.semantics { contentDescription = label }) {
        if (!hideLabel) {
            ArcText(label, style = fonts.body(ArcTextSize.sm, FontWeight.Medium))
            Spacer(Modifier.height(ArcSpace.s2))
        }
        Row(
            Modifier.fillMaxWidth().height(ArcControlHeightMd).alpha(if (disabled) .5f else 1f)
                .hoverable(controlSrc)
                .drawBehind {
                    val r = 18.dp.toPx(); val bw = 1.dp.toPx()
                    drawRoundRect(bgColor, cornerRadius = CornerRadius(r))
                    drawRoundRect(borderColor, Offset(bw / 2, bw / 2), Size(size.width - bw, size.height - bw), CornerRadius(r - bw / 2), style = Stroke(bw))
                }
                .padding(1.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.weight(1f).fillMaxHeight()
                    .focusRequester(focus)
                    .onFocusChanged {
                        focused = it.isFocused
                        if (!it.isFocused) { pointerFocus = false; if (recording) { stop(); nudge = null } }
                    }
                    .onPreviewKeyEvent { e ->
                        val s = ArcKeyStroke.of(e)
                        when (e.type) { KeyEventType.KeyDown -> keyDown(s); KeyEventType.KeyUp -> { keyUp(s); recording }; else -> false }
                    }
                    .focusable(!disabled)
                    .pointerInput(disabled) {
                        if (disabled) return@pointerInput
                        detectTapGestures(
                            onPress = { pointerFocus = true; runCatching { focus.requestFocus() } },
                            onTap = { if (recording) stop() else start() },
                        )
                    }
                    .padding(start = 9.dp, end = 6.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                TokenRow(tokens, recording, pending != null, settled > 0 && pending == null, placeholder, reduced)
            }
            // AnimatePresence keeps a leaving button at its old index among the present ones, so a reset that arrives as the
            // clear button leaves comes in after it.
            val present = buildList { if (canReset) add("reset"); if (canClear) add("clear") }
            val rendered = remember { mutableStateListOf<String>().apply { addAll(present) } }
            val next = present.toMutableList().also { n -> rendered.forEachIndexed { i, k -> if (k !in present) n.add(minOf(i, n.size), k) } }
            if (next != rendered.toList()) { rendered.clear(); rendered.addAll(next) }
            Row(Modifier.padding(end = 4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                for (k in rendered.toList()) key(k) {
                    val reset = k == "reset"
                    ActionButton(k in present, if (reset) ArcIcon.RotateCcw else ArcIcon.X, reduced, onGone = { rendered.remove(k) }) {
                        commit(if (reset) restoreTo else null); pointerFocus = true; runCatching { focus.requestFocus() }
                    }
                }
            }
        }
        MessageSlot(message, reduced) { p, use ->
            if (use) commit(p.shortcut, if (p.reserved) null else p.conflict) else pending = null
            pointerFocus = true
            runCatching { focus.requestFocus() }
        }
    }
}

private val ArcControlHeightMd = 44.dp

/** The caps (or the prompt) in the field, each keyed so it enters, leaves out of flow, and slides to its new place. */
@Composable
private fun TokenRow(tokens: List<ArcShortcutToken>, recording: Boolean, warning: Boolean, settledPress: Boolean, placeholder: String, reduced: Boolean) {
    val c = ArcTheme.colors
    val fonts = ArcTheme.fonts
    val placeholderKey = if (recording) "prompt" else "placeholder"
    val keys = (if (tokens.isEmpty()) listOf(placeholderKey) else tokens.map { "t:" + it.id })
    val byKey = tokens.associateBy { "t:" + it.id }
    val order = remember { mutableStateListOf<String>().apply { addAll(keys) } }
    keys.forEachIndexed { i, k -> if (k !in order) order.add(minOf(i, order.size), k) }
    val lastLabel = remember { mutableMapOf<String, String>() }
    tokens.forEach { lastLabel["t:" + it.id] = it.label }
    val scope = rememberCoroutineScope()
    val positions = remember { mutableMapOf<String, Animatable<IntOffset, *>>() }
    val first = remember { booleanArrayOf(true) }
    // The dot breathes: full, to .35 at half the cycle, back.
    val breath = rememberInfiniteTransition(label = "breath")
    val dotAlpha by breath.animateFloat(1f, 1f, infiniteRepeatable(keyframes {
        durationMillis = 1400
        1f at 0 using ArcMotion.Ease.inOut
        .35f at 700 using ArcMotion.Ease.inOut
    }), label = "dot")

    Layout(
        content = {
            if (recording) Box(Modifier.layoutId("dot").padding(start = 3.dp, end = 6.dp).size(7.dp).graphicsLayer { alpha = if (reduced) 1f else dotAlpha }.background(c.accent, CircleShape))
            for (k in order.toList()) key(k) {
                val present = k in keys
                val state = remember { MutableTransitionState(first[0]) }
                state.targetState = present
                if (!present && state.isIdle && !state.currentState) LaunchedEffect(Unit) { order.remove(k); positions.remove(k) }
                val index = keys.indexOf(k).coerceAtLeast(0)
                val delayMs = if (recording) 0 else index * ArcMotion.Stagger.item
                AnimatedVisibility(state, Modifier.layoutId(k), enter = EnterTransition.None, exit = ExitTransition.None) {
                    if (k.startsWith("t:")) {
                        val m = if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(mio(100)), MotionSpecs.all(mio(60)))
                        else presence(
                            MotionFrame(alpha = 0f, scale = .72f, y = 4.dp, blur = ArcMotion.Blur.subtle.dp),
                            MotionFrame(alpha = 0f, scale = .8f, blur = ArcMotion.Blur.subtle.dp),
                            MotionSpecs(mio(140, delayMs), delayed(delayMs, ArcMotion.Spring.snappy.spec()), mio(160, delayMs)),
                            MotionSpecs.all(mio(100)),
                        )
                        ArcShortcutKbd(byKey[k]?.label ?: lastLabel[k].orEmpty(), m, pressed = recording || settledPress, warning = warning)
                    } else {
                        val m = if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(mio(100)), MotionSpecs.all(mio(80)))
                        else presence(
                            MotionFrame(alpha = 0f, y = 4.dp, blur = ArcMotion.Blur.subtle.dp), MotionFrame(alpha = 0f),
                            MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.enter)), MotionSpecs.all(mio(80)),
                        )
                        val prompt = k == "prompt"
                        ArcText(if (prompt) "Press keys" else placeholder, m.padding(start = 3.dp), style = fonts.control(ArcTextSize.sm, FontWeight.Normal),
                            color = if (prompt) c.textSecondary else c.textMuted, maxLines = 1)
                    }
                }
            }
        },
    ) { ms, cs ->
        val gap = 4.dp.roundToPx()
        val placeables = ms.map { it to it.measure(Constraints()) }
        val height = placeables.filter { (m, _) -> m.layoutId == "dot" || m.layoutId in keys }.maxOfOrNull { it.second.height } ?: 0
        val targets = mutableMapOf<String, IntOffset>()
        var x = 0
        var dot: IntOffset? = null
        placeables.firstOrNull { it.first.layoutId == "dot" }?.let { (_, p) -> dot = IntOffset(0, (height - p.height) / 2); x += p.width + gap }
        // Present items in order; leaving ones are out of flow (popLayout) and keep their last place.
        keys.forEach { k ->
            val p = placeables.firstOrNull { it.first.layoutId == k }?.second ?: return@forEach
            targets[k] = IntOffset(x, (height - p.height) / 2)
            x += p.width + gap
        }
        targets.forEach { (k, t) ->
            val a = positions[k]
            if (a == null) positions[k] = Animatable(t, IntOffset.VectorConverter)
            else if (a.targetValue != t) {
                // Caps slide to their new place (layout="position"); the prompt has no layout animation and jumps.
                if (first[0] || reduced || !k.startsWith("t:")) scope.launch { a.snapTo(t) } else scope.launch { a.animateTo(t, ArcMotion.Spring.snappy.spec(IntOffset(1, 1))) }
            }
        }
        first[0] = false
        val width = (x - gap).coerceAtLeast(0).coerceAtMost(cs.maxWidth)
        layout(width, height) {
            placeables.forEach { (m, p) ->
                val k = m.layoutId as String
                if (k == "dot") { dot?.let { p.place(it) }; return@forEach }
                val pos = positions[k]?.value ?: targets[k] ?: IntOffset.Zero
                p.place(pos, zIndex = if (k in keys) 1f else 0f)
            }
        }
    }
}

@Composable
private fun ActionButton(visible: Boolean, icon: ArcIcon, reduced: Boolean, onGone: () -> Unit, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val first = remember { visible }
    val state = remember { MutableTransitionState(first) }
    state.targetState = visible
    if (!visible && state.isIdle && !state.currentState) LaunchedEffect(Unit) { onGone() }
    AnimatedVisibility(state, enter = EnterTransition.None, exit = ExitTransition.None) {
        val m = presence(
            MotionFrame(alpha = 0f, scale = .6f), MotionFrame(alpha = 0f, scale = .6f),
            if (reduced) MotionSpecs.Instant else MotionSpecs.all(ArcMotion.Spring.snappy.spec()), MotionSpecs.all(mio(100)),
        )
        val src = remember { MutableInteractionSource() }
        val hovered by src.collectIsHoveredAsState()
        val fast: AnimationSpec<Float> = if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast)
        val bg by animateCssColorAsState(if (hovered) c.surfaceMuted else c.surfaceMuted.copy(alpha = 0f), fast)
        val fg by animateCssColorAsState(if (hovered) c.foreground else c.textMuted, fast)
        Box(
            m.size(32.dp).hoverable(src).background(bg, RoundedCornerShape(13.dp))
                .pointerInput(Unit) { detectTapGestures(onTap = { onClick() }) },
            contentAlignment = Alignment.Center,
        ) { ArcIconView(icon, size = 16.dp, color = fg, strokeWidth = 1.75f) }
    }
}

/** The hint under the field: its height springs to fit what it says, and messages swap with a rise and unblur. */
@Composable
private fun MessageSlot(message: SrMessage?, reduced: Boolean, onDecide: (SrPending, Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    var shown by remember { mutableStateOf(message) }
    if (message != null) shown = message
    val visible = message != null
    val initial = remember { visible }
    val alpha = remember { Animatable(if (initial) 1f else 0f) }
    val height = remember { Animatable(-1f) }
    val wasVisible = remember { booleanArrayOf(initial) }
    LaunchedEffect(visible) {
        if (visible == wasVisible[0]) return@LaunchedEffect
        wasVisible[0] = visible
        if (visible) {
            if (height.value < 0f) height.snapTo(0f)
            alpha.animateTo(1f, if (reduced) snap() else mio(ArcMotion.Duration.fast))
        } else {
            launch { alpha.animateTo(0f, if (reduced) snap() else mio(100)) }
            height.animateTo(0f, if (reduced) snap() else ArcMotion.Spring.smooth.spec(.5f))
            if (message == null) shown = null
        }
    }
    val current = shown ?: return
    Box(
        Modifier.fillMaxWidth().clipToBounds().graphicsLayer { this.alpha = alpha.value }.layout { m, cs ->
            val p = m.measure(cs.copy(minHeight = 0, maxHeight = Constraints.Infinity))
            val target = if (visible) p.height.toFloat() else 0f
            when {
                height.value < 0f -> scope.launch { height.snapTo(target) }
                visible && height.targetValue != target -> scope.launch { height.animateTo(target, if (reduced) snap() else ArcMotion.Spring.smooth.spec(.5f)) }
            }
            val h = if (height.value < 0f) p.height else height.value.roundToInt()
            layout(p.width, h) { p.place(0, 0) }
        },
    ) {
        PopSwap(current, Modifier.fillMaxWidth(), contentKey = { it.key }) { msg ->
            val m = if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(mio(100)), MotionSpecs.all(mio(80)))
            else presence(
                MotionFrame(alpha = 0f, y = (12 * .35f).dp, blur = ArcMotion.Blur.soft.dp), MotionFrame(alpha = 0f),
                MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)), MotionSpecs.all(mio(80)),
            )
            MessageRow(msg, m, onDecide)
        }
    }
}

@Composable
private fun MessageRow(msg: SrMessage, modifier: Modifier, onDecide: (SrPending, Boolean) -> Unit) {
    val c = ArcTheme.colors
    val fonts = ArcTheme.fonts
    val style = fonts.body(ArcTextSize.xs)
    val warn = msg.tone == SrTone.Warning
    Row(modifier.fillMaxWidth().padding(top = ArcSpace.s2), horizontalArrangement = Arrangement.SpaceBetween) {
        Row {
            if (warn) Box(Modifier.width(14.dp).height(16.8.dp).drawBehind { drawCircle(c.warning, 3.dp.toPx(), Offset(4.dp.toPx(), 9.dp.toPx())) })
            val text = buildAnnotatedString {
                append(msg.text)
                msg.strong?.let { withStyle(SpanStyle(color = c.foreground, fontWeight = FontWeight.Medium)) { append(it) } }
            }
            ArcText(text, style = style, color = if (warn) c.textSecondary else c.textMuted)
        }
        msg.pending?.let { p ->
            Row(horizontalArrangement = Arrangement.spacedBy(ArcSpace.s3)) {
                LinkButton("Use anyway", quiet = false) { onDecide(p, true) }
                LinkButton("Cancel", quiet = true) { onDecide(p, false) }
            }
        }
    }
}

@Composable
private fun LinkButton(text: String, quiet: Boolean, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val fast: AnimationSpec<Float> = if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast)
    val fg by animateCssColorAsState(if (quiet && !hovered) c.textMuted else c.foreground, fast)
    val line by animateCssColorAsState(if (hovered) c.foreground else c.borderStrong, fast)
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val style = ArcTheme.fonts.control(ArcTextSize.xs, if (quiet) FontWeight.Normal else FontWeight.Medium)
    BasicText(
        text,
        Modifier.hoverable(src).pointerInput(Unit) { detectTapGestures(onTap = { onClick() }) }
            .drawBehind {
                if (quiet) return@drawBehind
                val l = layout ?: return@drawBehind
                // text-underline-offset: 3px below the baseline, at the font's underline thickness.
                val y = l.firstBaseline + 3.dp.toPx()
                drawRect(line, Offset(0f, y), Size(size.width, 140f / 2048f * 12.dp.toPx()))
            },
        style = style, color = { fg }, onTextLayout = { layout = it }, maxLines = 1,
    )
}

/* ================================================================================================
 * ShortcutList
 * ============================================================================================== */

data class ArcShortcutListItem(val label: String, val shortcut: String, /** Extra words that match when searching. */ val keywords: String? = null)
data class ArcShortcutListGroup(val label: String, val items: List<ArcShortcutListItem>)

/**
 * A searchable, grouped cheatsheet. Holding a modifier lights that cap in every row and fades rows that do not use it; a row
 * whose whole combination is down lights up. Search matches names, groups, and key names such as "cmd k". Pass the held keys
 * from [rememberArcPressedKeys] and [trackPressedKeys].
 */
@Composable
fun ArcShortcutList(
    groups: List<ArcShortcutListGroup>,
    modifier: Modifier = Modifier,
    label: String = "Keyboard shortcuts",
    searchable: Boolean = true,
    searchPlaceholder: String = "Search shortcuts",
    pressedKeys: Set<String> = emptySet(),
    highlightPressed: Boolean = true,
    platform: ArcShortcutPlatform = ArcShortcutPlatform.current,
    query: String? = null,
    onQueryChange: ((String) -> Unit)? = null,
    searchFocusRequester: FocusRequester? = null,
) {
    val c = ArcTheme.colors
    val fonts = ArcTheme.fonts
    val reduced = ArcTheme.reducedMotion
    var innerQuery by remember { mutableStateOf("") }
    val q = query ?: innerQuery
    val setQuery: (String) -> Unit = { innerQuery = it; onQueryChange?.invoke(it) }
    val held = if (highlightPressed) pressedKeys else emptySet()
    val heldMods = held.filter { it in setOf("meta", "ctrl", "alt", "shift") }
    val mac = platform == ArcShortcutPlatform.Mac
    val words = q.trim().lowercase().replace("⌘", " cmd ").replace("⇧", " shift ").replace("⌥", " alt ").replace("⌃", " ctrl ")
        .split(Regex("[\\s+]+")).filter { it.isNotEmpty() }
    val aliases = mapOf("cmd" to "command", "command" to "command", "ctrl" to "control", "control" to "control", "opt" to "option",
        "option" to if (mac) "option" else "alt", "alt" to if (mac) "option" else "alt", "win" to "windows", "esc" to "escape", "return" to if (mac) "return" else "enter")
    val filtered = groups.map { g ->
        g.copy(items = g.items.filter { item ->
            if (words.isEmpty()) return@filter true
            val tokens = ArcShortcuts.tokens(item.shortcut, platform)
            val hay = "${item.label} ${g.label} ${item.keywords.orEmpty()} ${tokens.joinToString(" ") { "${it.spoken} ${it.label}" }}".lowercase()
            words.all { w -> hay.contains(aliases[w] ?: w) || hay.contains(w) }
        })
    }
    val total = filtered.sumOf { it.items.size }

    Column(modifier.semantics { contentDescription = label }, verticalArrangement = Arrangement.spacedBy(ArcSpace.s3)) {
        if (searchable) SearchRow(q, setQuery, searchFocusRequester, searchPlaceholder, if (q.isNotEmpty()) "$total ${if (total == 1) "match" else "matches"}" else "", reduced)
        Column {
            groups.forEach { g ->
                val fg = filtered.first { it.label == g.label }
                key(g.label) {
                    // A leaving group takes its rows with it as they were (nested AnimatePresence does not run their exits).
                    val groupVisible = fg.items.isNotEmpty()
                    val lastShown = remember { mutableMapOf<String, Boolean>() }
                    Collapse(groupVisible, reduced) {
                        Column {
                            ArcText(g.label, Modifier.padding(top = ArcSpace.s3, bottom = ArcSpace.s1), style = fonts.body(ArcTextSize.xs), color = c.textMuted)
                            var prevMatch = false
                            var firstShown = true
                            g.items.forEach { item ->
                                val shownItem = if (groupVisible) fg.items.any { it.label == item.label }.also { lastShown[item.label] = it } else lastShown[item.label] ?: true
                                val ids = ArcShortcuts.tokens(item.shortcut, platform).map { it.id }
                                val match = held.isNotEmpty() && ids.all { it in held }
                                val dim = heldMods.isNotEmpty() && !match && !heldMods.all { it in ids }
                                val separator = shownItem && !firstShown && !match && !prevMatch
                                if (shownItem) { firstShown = false; prevMatch = match }
                                key(item.label) { Collapse(shownItem, reduced) { ListRow(item, platform, held, match, dim, separator, reduced) } }
                            }
                        }
                    }
                }
            }
            if (total == 0) ArcText("No shortcuts match “${q.trim()}”", Modifier.padding(vertical = ArcSpace.s4), style = fonts.body(ArcTextSize.sm), color = c.textMuted)
        }
    }
}

/**
 * Motion's `initial={{ opacity: 0, height: 0 }} animate={{ opacity: 1, height: "auto" }} exit={{ opacity: 0, height: 0 }}` on the
 * smooth spring, with overflow hidden: the height runs in pixels from where it is, whatever the content does meanwhile.
 */
@Composable
private fun Collapse(visible: Boolean, reduced: Boolean, content: @Composable () -> Unit) {
    val height = remember { Animatable(if (visible) -1f else 0f) }
    val alpha = remember { Animatable(if (visible) 1f else 0f) }
    val natural = remember { intArrayOf(0) }
    LaunchedEffect(visible) {
        val spec: AnimationSpec<Float> = if (reduced) snap() else ArcMotion.Spring.smooth.spec(.5f)
        val fade: AnimationSpec<Float> = if (reduced) snap() else ArcMotion.Spring.smooth.spec(.001f)
        if (visible) {
            if (height.value < 0f) return@LaunchedEffect
            launch { alpha.animateTo(1f, fade) }
            height.animateTo(natural[0].toFloat(), spec)
            height.snapTo(-1f)
        } else {
            if (height.value < 0f) height.snapTo(natural[0].toFloat())
            launch { alpha.animateTo(0f, fade) }
            height.animateTo(0f, spec)
        }
    }
    Box(
        Modifier.clipToBounds().graphicsLayer { this.alpha = alpha.value }.layout { m, cs ->
            val p = m.measure(cs.copy(minHeight = 0, maxHeight = Constraints.Infinity))
            natural[0] = p.height
            val h = if (height.value < 0f) p.height else height.value.roundToInt()
            layout(p.width, h) { p.place(0, 0) }
        },
    ) { content() }
}

@Composable
private fun ListRow(item: ArcShortcutListItem, platform: ArcShortcutPlatform, held: Set<String>, match: Boolean, dim: Boolean, separator: Boolean, reduced: Boolean) {
    val c = ArcTheme.colors
    val fast: AnimationSpec<Float> = if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast)
    val alpha by animateFloatAsState(if (dim) .38f else 1f, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.standard), label = "dim")
    val bg by animateCssColorAsState(if (match) c.accentSubtle else c.accentSubtle.copy(alpha = 0f), fast)
    val fg by animateCssColorAsState(if (match) c.foreground else c.textSecondary, fast)
    Row(
        Modifier.fillMaxWidth().bleedX(8.dp).height(36.dp)
            .graphicsLayer { this.alpha = alpha }
            .drawBehind {
                drawRoundRect(bg, cornerRadius = CornerRadius(10.dp.toPx()))
                if (separator) drawRect(c.borderSubtle, Offset.Zero, Size(size.width, 1.dp.toPx()))
            }
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(ArcSpace.s3), verticalAlignment = Alignment.CenterVertically,
    ) {
        ArcText(item.label, Modifier.weight(1f), style = ArcTheme.fonts.body(ArcTextSize.sm), color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
        ArcShortcutKeys(item.shortcut, platform = platform, pressed = held, size = ArcKbdSize.Sm)
    }
}

/** Widens by [d] on both sides without changing the reported width, like a negative inline margin. */
private fun Modifier.bleedX(d: Dp) = layout { m, cs ->
    val e = d.roundToPx()
    val p = m.measure(if (cs.hasBoundedWidth) cs.copy(minWidth = cs.minWidth + 2 * e, maxWidth = cs.maxWidth + 2 * e) else cs)
    layout(p.width - 2 * e, p.height) { p.place(-e, 0) }
}

@Composable
private fun SearchRow(query: String, onQuery: (String) -> Unit, focusRequester: FocusRequester?, placeholder: String, count: String, reduced: Boolean) {
    val c = ArcTheme.colors
    val fonts = ArcTheme.fonts
    var focused by remember { mutableStateOf(false) }
    val focus = focusRequester ?: remember { FocusRequester() }
    val fast: AnimationSpec<Float> = if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast)
    val border by animateCssColorAsState(if (focused) c.foreground else c.border, fast)
    Row(
        Modifier.fillMaxWidth().height(36.dp)
            .drawBehind {
                val r = 18.dp.toPx(); val bw = 1.dp.toPx()
                drawRoundRect(c.surface, cornerRadius = CornerRadius(r))
                drawRoundRect(border, Offset(bw / 2, bw / 2), Size(size.width - bw, size.height - bw), CornerRadius(r - bw / 2), style = Stroke(bw))
            }
            .padding(start = 12.dp, end = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(ArcSpace.s2), verticalAlignment = Alignment.CenterVertically,
    ) {
        ArcIconView(ArcIcon.Search, size = 16.dp, color = c.textMuted, strokeWidth = 1.75f)
        val style = fonts.control(ArcTextSize.sm, FontWeight.Normal).copy(color = c.foreground)
        CompositionLocalProvider(LocalTextSelectionColors provides TextSelectionColors(c.accent, c.accent.copy(alpha = .25f))) {
            BasicTextField(
                query, onQuery,
                Modifier.weight(1f).focusRequester(focus).onFocusChanged { focused = it.isFocused }
                    .onPreviewKeyEvent { e -> if (e.type == KeyEventType.KeyDown && e.key == Key.Escape && query.isNotEmpty()) { onQuery(""); true } else false },
                textStyle = style, singleLine = true, cursorBrush = SolidColor(c.foreground),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) ArcText(placeholder, style = style, color = c.textMuted, maxLines = 1)
                        inner()
                    }
                },
            )
        }
        if (count.isNotEmpty()) ArcText(count, style = fonts.body(ArcTextSize.xs).copy(fontFeatureSettings = "tnum"), color = c.textMuted, maxLines = 1)
        val state = remember { MutableTransitionState(query.isNotEmpty()) }
        state.targetState = query.isNotEmpty()
        AnimatedVisibility(state, enter = EnterTransition.None, exit = ExitTransition.None) {
            val m = presence(
                MotionFrame(alpha = 0f, scale = .6f), MotionFrame(alpha = 0f, scale = .6f),
                if (reduced) MotionSpecs.Instant else MotionSpecs.all(ArcMotion.Spring.snappy.spec()), MotionSpecs.all(mio(100)),
            )
            Box(
                m.size(24.dp).background(c.foreground.copy(alpha = .08f), CircleShape)
                    .pointerInput(Unit) { detectTapGestures(onTap = { onQuery(""); runCatching { focus.requestFocus() } }) },
                contentAlignment = Alignment.Center,
            ) { ArcIconView(ArcIcon.X, size = 14.dp, color = c.textSecondary, strokeWidth = 1.75f) }
        }
    }
}
