package arc.compose.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import arc.compose.color.animateCssColorAsState
import arc.compose.components.text.ArcTextMorph
import arc.compose.motion.ArcMotion
import arc.compose.motion.ArcSpring
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.PressSpec
import arc.compose.motion.SpringValue
import arc.compose.motion.presence
import arc.compose.motion.rememberPressScale
import arc.compose.overlay.DismissOnOutsidePress
import arc.compose.overlay.LocalOverlayHost
import arc.compose.overlay.Portal
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcShadow
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.ShadowLayer
import arc.compose.theme.boxShadow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ArcColorFormat(val label: String) { Hex("Hex"), Rgb("RGB"), Hsl("HSL"), Oklch("OKLCH") }

data class ArcColorSwatch(val id: String, val color: String)

/** Hue in degrees, saturation, value and alpha from 0 to 1. */
data class ArcHsva(val h: Float, val s: Float, val v: Float, val a: Float)

private data class Rgba(val r: Float, val g: Float, val b: Float, val a: Float)

private fun clamp01(v: Float, lo: Float = 0f, hi: Float = 1f) = min(hi, max(lo, v))
/** JavaScript's Math.round: halves round up. */
private fun jsRound(v: Double): Long = floor(v + .5).toLong()
private fun roundTo(v: Double, digits: Int): Double { val f = 10.0.pow(digits); return floor(v * f + .5) / f }

private fun hsvToRgb(c: ArcHsva): Rgba {
    fun f(n: Float): Float { val k = (n + c.h / 60f) % 6f; return c.v - c.v * c.s * max(0f, min(min(k, 4f - k), 1f)) }
    return Rgba(f(5f), f(3f), f(1f), c.a)
}

private fun rgbToHsv(c: Rgba, hue: Float = 0f): ArcHsva {
    val mx = max(c.r, max(c.g, c.b)); val mn = min(c.r, min(c.g, c.b)); val d = mx - mn
    var h = hue
    if (d > 1e-6f) {
        h = when (mx) {
            c.r -> 60f * (((c.g - c.b) / d) % 6f)
            c.g -> 60f * ((c.b - c.r) / d + 2f)
            else -> 60f * ((c.r - c.g) / d + 4f)
        }
        if (h < 0f) h += 360f
    }
    return ArcHsva(h, if (mx == 0f) 0f else d / mx, mx, c.a)
}

private fun hslToRgb(h: Float, s: Float, l: Float, a: Float): Rgba {
    fun k(n: Float) = (n + h / 30f) % 12f
    val c = s * min(l, 1f - l)
    fun f(n: Float) = l - c * max(-1f, min(min(k(n) - 3f, 9f - k(n)), 1f))
    return Rgba(f(0f), f(8f), f(4f), a)
}

private fun toLinear(c: Float): Double = if (c <= .04045f) c / 12.92 else ((c + .055) / 1.055).pow(2.4)
private fun fromLinear(c: Double): Double = if (c <= .0031308) 12.92 * c else 1.055 * c.pow(1 / 2.4) - .055

private fun rgbToOklch(c: Rgba, hue: Float): Triple<Double, Double, Double> {
    val lr = toLinear(c.r); val lg = toLinear(c.g); val lb = toLinear(c.b)
    val l = cbrt(.4122214708 * lr + .5363325363 * lg + .0514459929 * lb)
    val m = cbrt(.2119034982 * lr + .6806995451 * lg + .1073969566 * lb)
    val s = cbrt(.0883024619 * lr + .2817188376 * lg + .6299787005 * lb)
    val L = .2104542553 * l + .793617785 * m - .0040720468 * s
    val A = 1.9779984951 * l - 2.428592205 * m + .4505937099 * s
    val B = .0259040371 * l + .7827717662 * m - .808675766 * s
    val C = hypot(A, B)
    var H = atan2(B, A) * 180 / PI
    if (H < 0) H += 360
    return Triple(L, C, if (C < .0005) hue.toDouble() else H)
}

private fun oklchToRgb(L: Double, C: Double, H: Double, a: Float): Rgba {
    val A = C * cos(H * PI / 180); val B = C * sin(H * PI / 180)
    val l = (L + .3963377774 * A + .2158037573 * B).pow(3)
    val m = (L - .1055613458 * A - .0638541728 * B).pow(3)
    val s = (L - .0894841775 * A - 1.291485548 * B).pow(3)
    fun ch(v: Double) = clamp01(fromLinear(v).toFloat())
    return Rgba(ch(4.0767416621 * l - 3.3077115913 * m + .2309699292 * s), ch(-1.2684380046 * l + 2.6097574011 * m - .3413193965 * s), ch(-.0041960863 * l - .7034186147 * m + 1.707614701 * s), a)
}

private fun byteOf(c: Float) = jsRound(clamp01(c) * 255.0).toInt()
private fun hex2(c: Float) = byteOf(c).toString(16).padStart(2, '0').uppercase()

/** The color as hex, with two alpha digits when it is not opaque. */
fun ArcHsva.toHex(): String { val c = hsvToRgb(this); return "#${hex2(c.r)}${hex2(c.g)}${hex2(c.b)}${if (a < .999f) hex2(a) else ""}" }

private fun jsNumber(v: Double): String = if (v == floor(v) && abs(v) < 1e15) v.toLong().toString() else v.toString()

private fun formatColor(c: ArcHsva, kind: ArcColorFormat): String {
    val rgb = hsvToRgb(c)
    val alpha = if (c.a < .999f) " / ${jsRound(c.a * 100.0)}%" else ""
    return when (kind) {
        ArcColorFormat.Hex -> c.toHex()
        ArcColorFormat.Rgb -> "rgb(${byteOf(rgb.r)} ${byteOf(rgb.g)} ${byteOf(rgb.b)}$alpha)"
        ArcColorFormat.Hsl -> {
            val mx = max(rgb.r, max(rgb.g, rgb.b)); val mn = min(rgb.r, min(rgb.g, rgb.b)); val l = (mx + mn) / 2; val d = mx - mn
            val s = if (d < 1e-6f) 0f else d / (1 - abs(2 * l - 1))
            val h = if (d < 1e-6f) c.h else rgbToHsv(rgb.copy(a = 1f)).h
            "hsl(${jsRound(h.toDouble()) % 360} ${jsRound(s * 100.0)}% ${jsRound(l * 100.0)}%$alpha)"
        }
        ArcColorFormat.Oklch -> {
            val (l, ch, h) = rgbToOklch(rgb, c.h)
            "oklch(${jsNumber(roundTo(l * 100, 1))}% ${jsNumber(roundTo(ch, 3))} ${jsNumber(roundTo(h, 1) % 360)}$alpha)"
        }
    }
}

private fun readAlpha(text: String?): Float = when {
    text == null -> 1f
    text.endsWith("%") -> clamp01((text.dropLast(1).toFloatOrNull() ?: 100f) / 100f)
    else -> clamp01(text.toFloatOrNull() ?: 1f)
}

private val HexRe = Regex("^#?([0-9a-f]{3,4}|[0-9a-f]{6}|[0-9a-f]{8})$")
private val RgbRe = Regex("^rgba?\\(\\s*([\\d.]+)[\\s,]+([\\d.]+)[\\s,]+([\\d.]+)(?:\\s*[/,]\\s*([\\d.]+%?))?\\s*\\)$")
private val HslRe = Regex("^hsla?\\(\\s*([\\d.]+)(?:deg)?[\\s,]+([\\d.]+)%?[\\s,]+([\\d.]+)%?(?:\\s*[/,]\\s*([\\d.]+%?))?\\s*\\)$")
private val OklchRe = Regex("^oklch\\(\\s*([\\d.]+)(%?)\\s+([\\d.]+)\\s+([\\d.]+)(?:deg)?(?:\\s*/\\s*([\\d.]+%?))?\\s*\\)$")

/** Reads hex, rgb(), hsl() and oklch() in modern or comma syntax. Returns null for anything else. */
fun parseColor(input: String, hue: Float = 0f): ArcHsva? {
    val text = input.trim().lowercase()
    HexRe.find(text)?.let { m ->
        var digits = m.groupValues[1]
        if (digits.length <= 4) digits = digits.map { "$it$it" }.joinToString("")
        fun n(i: Int) = digits.substring(i, i + 2).toInt(16) / 255f
        return rgbToHsv(Rgba(n(0), n(2), n(4), if (digits.length == 8) n(6) else 1f), hue)
    }
    RgbRe.find(text)?.let { m ->
        val g = m.groupValues
        return rgbToHsv(Rgba(clamp01(g[1].toFloat() / 255f), clamp01(g[2].toFloat() / 255f), clamp01(g[3].toFloat() / 255f), readAlpha(g[4].ifEmpty { null })), hue)
    }
    HslRe.find(text)?.let { m ->
        val g = m.groupValues
        val h = g[1].toFloat() % 360f
        val next = rgbToHsv(hslToRgb(h, clamp01(g[2].toFloat() / 100f), clamp01(g[3].toFloat() / 100f), readAlpha(g[4].ifEmpty { null })), h)
        return next.copy(h = h)
    }
    OklchRe.find(text)?.let { m ->
        val g = m.groupValues
        val L = if (g[2].isNotEmpty()) g[1].toDouble() / 100 else g[1].toDouble()
        return rgbToHsv(oklchToRgb(L.coerceIn(0.0, 1.0), g[3].toDouble(), g[4].toDouble(), readAlpha(g[5].ifEmpty { null })), hue)
    }
    return null
}

/** WCAG contrast of a color, composited over the background, against that background. */
private fun contrastOf(c: ArcHsva, bg: Rgba): Double {
    val fg = hsvToRgb(c)
    fun mix(x: Float, b: Float) = x * fg.a + b * (1 - fg.a)
    fun lum(r: Float, g: Float, b: Float) = .2126 * toLinear(r) + .7152 * toLinear(g) + .0722 * toLinear(b)
    val a = lum(mix(fg.r, bg.r), mix(fg.g, bg.g), mix(fg.b, bg.b)); val b = lum(bg.r, bg.g, bg.b)
    return (max(a, b) + .05) / (min(a, b) + .05)
}

private fun gradeOf(ratio: Double) = when { ratio >= 7 -> "AAA"; ratio >= 4.5 -> "AA"; ratio >= 3 -> "AA large"; else -> "Fails" }

private fun Rgba.color() = Color(byteOf(r) / 255f, byteOf(g) / 255f, byteOf(b) / 255f, a)
private fun ArcHsva.color(): Color = hsvToRgb(this).let { Color(byteOf(it.r) / 255f, byteOf(it.g) / 255f, byteOf(it.b) / 255f, (roundTo(a.toDouble(), 3)).toFloat()) }
private fun ArcHsva.opaque(): Color = color().copy(alpha = 1f)
private fun pureHue(h: Float) = hsvToRgb(ArcHsva(h, 1f, 1f, 1f)).let { Color(it.r, it.g, it.b) }
private fun colorOf(text: String): Color = parseColor(text)?.color() ?: Color.Black

/** Motion's physical(): a critically damped spring with tight rest thresholds. */
private fun physical(visualDuration: Float, bounce: Float = 0f) = ArcSpring.visual(visualDuration, bounce)
/** Thumbs chase the pointer on a quick spring, so a click lands with a soft settle and a drag trails by a hair. */
private val ThumbSpring = physical(.26f)
/** Under a drag the thumb stays glued to the pointer. */
private val DragSpring = physical(.1f)
private val OpenSpring = physical(.42f, .1f)
private val CloseSpring = physical(.3f)

/** Springs a value to a new target, or jumps under reduced motion. Retargeting keeps the current velocity. */
@Composable
private fun follow(target: Float, reduced: Boolean, dragging: Boolean = false): SpringValue {
    val v = remember { SpringValue(target) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(target, dragging, reduced) {
        if (reduced) { v.jump(target); return@LaunchedEffect }
        if (v.value == target && !v.isAnimating) return@LaunchedEffect
        v.animateTo(scope, target, spring((if (dragging) DragSpring else ThumbSpring).dampingRatio, (if (dragging) DragSpring else ThumbSpring).stiffness, .0005f))
    }
    return v
}

/** The checkerboard behind translucent colors: 5px squares in a 10px tile, starting at the element's own origin. */
private fun DrawScope.checker(dark: Boolean) {
    val a = if (dark) Color(77, 77, 77) else Color(215, 215, 215)
    val b = if (dark) Color(46, 46, 46) else Color.White
    drawRect(b)
    val cell = 5.dp.toPx()
    var y = 0f; var row = 0
    while (y < size.height) {
        var x = 0f; var col = 0
        while (x < size.width) {
            // repeating-conic-gradient(a 0 25%, b 0 50%): the top right and bottom left quarter of each tile take the first color.
            if ((col + row) % 2 == 1) drawRect(a, Offset(x, y), Size(cell, cell))
            x += cell; col++
        }
        y += cell; row++
    }
}

@Composable
private fun Chip(color: Color, modifier: Modifier = Modifier, size: Dp = 32.dp) {
    val dark = ArcTheme.colors.isDark
    Box(modifier.size(size).clip(CircleShape).drawBehind {
        checker(dark)
        drawCircle(color)
        drawCircle(Color.Black.copy(alpha = .1f), radius = this.size.minDimension / 2 - .5.dp.toPx(), style = Stroke(1.dp.toPx()))
    })
}

/** The panel's clip: the trigger's box grown toward the panel's by [q]. */
private class GrowShape(val q: Float, val inset: (Density) -> Pair<Float, Float>) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val (dx, dy) = inset(density)
        val r = with(density) { (22f + 4f * q).dp.toPx() }
        return Outline.Rounded(RoundRect(0f, 0f, size.width - dx, size.height - dy, CornerRadius(r)))
    }
}

/**
 * A color field whose swatch grows into a full picker. Pick saturation and brightness on the area, hue and opacity on the
 * sliders, or type a value in hex, RGB, HSL or OKLCH; the format button morphs the text between them. Saved swatches can
 * be added, applied, dragged or moved with Alt and the arrow keys, and removed with Delete. A contrast readout compares
 * the color with the [background] it will sit on. Arrow keys move every thumb, Shift takes bigger steps, and Escape
 * closes the panel.
 *
 * [onValueChange] receives the color as hex, with two alpha digits when it is not opaque. [onPickFromScreen], where the
 * platform has an eyedropper, shows a pipette button and returns the picked color, or null when cancelled.
 */
@Composable
fun ArcColorPicker(
    modifier: Modifier = Modifier,
    value: String? = null,
    defaultValue: String = "#2F6BFF",
    onValueChange: (String) -> Unit = {},
    background: String = "#FFFFFF",
    label: String = "Color",
    swatches: List<ArcColorSwatch>? = null,
    defaultSwatches: List<ArcColorSwatch> = emptyList(),
    onSwatchesChange: (List<ArcColorSwatch>) -> Unit = {},
    maxSwatches: Int = 7,
    defaultFormat: ArcColorFormat = ArcColorFormat.Hex,
    onPickFromScreen: (suspend () -> String?)? = null,
    defaultOpen: Boolean = false,
) {
    val c = ArcTheme.colors
    val fonts = ArcTheme.fonts
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val host = LocalOverlayHost.current
    val window = LocalWindowInfo.current

    var hsva by remember { mutableStateOf(parseColor(value ?: defaultValue) ?: ArcHsva(220f, .8f, 1f, 1f)) }
    val synced = remember { arrayOf(value) }
    if (value != null && value != synced[0]) {
        synced[0] = value
        if (value.uppercase() != hsva.toHex()) parseColor(value, hsva.h)?.let { hsva = it }
    }
    var ownSwatches by remember { mutableStateOf(defaultSwatches) }
    val list = swatches ?: ownSwatches
    var open by remember { mutableStateOf(defaultOpen) }
    var shown by remember { mutableStateOf(defaultOpen) }
    var kind by remember { mutableStateOf(defaultFormat) }
    var draft by remember { mutableStateOf<TextFieldValue?>(null) }
    var invalid by remember { mutableStateOf(false) }
    var morph by remember { mutableStateOf<Triple<Int, String, String>?>(null) }
    var morphPhase by remember { mutableStateOf(0) }
    var active by remember { mutableStateOf<String?>(null) }

    val hex = hsva.toHex()
    val css = hsva.color()
    val opaque = hsva.opaque()
    val pure = pureHue(hsva.h)
    val bg = parseColor(background)
    val ratio = contrastOf(hsva, bg?.let { hsvToRgb(it) } ?: Rgba(1f, 1f, 1f, 1f))
    val text = formatColor(hsva, kind)
    val fill = if (c.isDark) c.surfaceRaised else c.surface

    fun commit(next: ArcHsva) {
        val nextHex = next.toHex()
        val changed = nextHex != hsva.toHex()
        hsva = next
        if (changed) onValueChange(nextHex)
    }
    fun setSwatches(next: List<ArcColorSwatch>) { if (swatches == null) ownSwatches = next; onSwatchesChange(next) }

    // The surface: one progress value grows the swatch's box into the panel's box; the content fades in behind the leading edge.
    val progress = remember { SpringValue(if (defaultOpen) 1f else 0f) }
    val fade = remember { Animatable(if (defaultOpen) 1f else 0f) }
    var panelSize by remember { mutableStateOf(Size(300f, 420f)) }
    var triggerSize by remember { mutableStateOf(Size(160f, 44f)) }
    val openNow = remember { booleanArrayOf(defaultOpen) }
    LaunchedEffect(open, shown) {
        if (!shown) return@LaunchedEffect
        if (reduced) {
            if (open) progress.jump(1f)
            fade.animateTo(if (open) 1f else 0f, tween(ArcMotion.Duration.fast, easing = ArcMotion.Ease.standard))
            if (!openNow[0]) { progress.jump(0f); shown = false }
            return@LaunchedEffect
        }
        fade.snapTo(1f)
        val s = if (open) OpenSpring else CloseSpring
        progress.animateTo(scope, if (open) 1f else 0f, spring(s.dampingRatio, s.stiffness, .0005f))
        if (!open) {
            while (progress.isAnimating) withFrameNanos { }
            if (!openNow[0]) shown = false
        }
    }

    val triggerFocus = remember { FocusRequester() }
    val areaFocus = remember { FocusRequester() }
    fun show() { openNow[0] = true; shown = true; open = true }
    fun hide(returnFocus: Boolean = true) {
        openNow[0] = false
        open = false; draft = null; invalid = false
        if (returnFocus) runCatching { triggerFocus.requestFocus() }
    }
    LaunchedEffect(open) { if (open) { withFrameNanos { }; runCatching { areaFocus.requestFocus() } } }

    val rootCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    if (open) DismissOnOutsidePress({
        val a = host?.boundsOf(rootCoords[0]) ?: return@DismissOnOutsidePress emptyList()
        val q = clamp01(progress.value)
        val w = triggerSize.width + (panelSize.width - triggerSize.width) * q
        val h = triggerSize.height + (panelSize.height - triggerSize.height) * q
        val px = density.density
        listOf(Rect(a.left - px, a.top - px, a.left - px + w * px, a.top - px + h * px), a)
    }) { hide(false) }

    // Format morph: the new text mounts showing the old string, then morphs to the new one; the field returns once it settles.
    LaunchedEffect(morph?.first) {
        val m = morph ?: return@LaunchedEffect
        morphPhase = 0
        withFrameNanos { }
        morphPhase = 1
        delay(620)
        if (morph?.first == m.first) morph = null
    }
    fun cycleFormat() {
        val next = ArcColorFormat.entries[(kind.ordinal + 1) % ArcColorFormat.entries.size]
        val from = text
        kind = next; draft = null; invalid = false
        if (!reduced) morph = Triple((morph?.first ?: 0) + 1, from, formatColor(hsva, next))
    }
    val fieldX = remember { Animatable(0f) }
    fun submitDraft(): Boolean {
        val d = draft ?: return true
        val next = parseColor(d.text, hsva.h)
        if (next == null) {
            invalid = true
            if (!reduced) scope.launch {
                fieldX.animateTo(0f, keyframes {
                    durationMillis = 320
                    0f at 0 using ArcMotion.Ease.standard
                    -5f at 80 using ArcMotion.Ease.standard
                    4f at 160 using ArcMotion.Ease.standard
                    -2f at 240 using ArcMotion.Ease.standard
                })
            }
            return false
        }
        commit(next); draft = null; invalid = false
        return true
    }

    val ratioValue = follow(ratio.toFloat(), reduced)
    val grade = gradeOf(ratio)

    // ---- Trigger ----
    val trigSrc = remember { MutableInteractionSource() }
    val trigHover by trigSrc.collectIsHoveredAsState()
    val trigBorder by animateCssColorAsState(if (trigHover) c.borderStrong else c.border, tween(ArcMotion.Duration.fast, easing = ArcMotion.Ease.standard))
    val nameStyle = fonts.control(ArcTextSize.xs, FontWeight.Normal).copy(lineHeight = 1.15.em)
    val hexStyle = fonts.control(ArcTextSize.sm, FontWeight.Medium).copy(lineHeight = 1.15.em, fontFeatureSettings = "tnum")

    Box(modifier.onGloballyPositioned { rootCoords[0] = it }) {
        Row(
            Modifier.height(44.dp)
                .onSizeChanged { triggerSize = Size(it.width / density.density, it.height / density.density) }
                .boxShadow(ArcTheme.shadows.resting, RoundedCornerShape(22.dp))
                .background(fill, RoundedCornerShape(22.dp))
                .border(1.dp, trigBorder, RoundedCornerShape(22.dp))
                .hoverable(trigSrc)
                .focusRequester(triggerFocus)
                .clickable(trigSrc, null) { if (open) hide() else show() }
                .semantics { contentDescription = "$label $hex" }
                .padding(start = 7.dp, end = 17.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Chip(css)
            Column {
                ArcText(label, style = nameStyle, color = c.textSecondary, maxLines = 1)
                ArcText(hex, style = hexStyle, color = c.foreground, maxLines = 1)
            }
        }

        if (shown) {
            val panel: @Composable () -> Unit = {
                ColorPanel(
                    hsva, css, opaque, pure, hex, label, fill, progress, fade, panelSize, triggerSize, reduced, active,
                    onPanelSize = { panelSize = it },
                    onActive = { active = it }, onCommit = ::commit, onDone = { hide() }, onEscape = { hide() },
                    areaFocus = areaFocus, onPick = onPickFromScreen?.let { pick -> { scope.launch { pick()?.let { s -> parseColor(s, hsva.h)?.let { commit(it.copy(a = hsva.a)) } } } } },
                    field = {
                        ColorField(kind, text, draft, invalid, morph, morphPhase, fieldX.value, label,
                            onDraft = { draft = it; invalid = false }, onCycle = ::cycleFormat,
                            onSubmit = { if (submitDraft()) draft = draft },
                            onEscape = { if (draft != null) { draft = null; invalid = false; true } else false },
                            onBlur = { if (!submitDraft()) { draft = null; invalid = false } })
                    },
                    contrast = { ContrastRow(ratioValue, grade, css, colorOf(background), reduced) },
                    swatches = {
                        SwatchRow(list, hex, reduced,
                            onAdd = { setSwatches((listOf(ArcColorSwatch(newSwatchId(), hex)) + list).take(maxSwatches)) },
                            onApply = { s -> parseColor(s.color, hsva.h)?.let { commit(it) } },
                            onChange = ::setSwatches)
                    },
                )
            }
            val winW = window.containerSize.width / density.density
            val place = Modifier.layout { m, cs ->
                val p = m.measure(Constraints())
                val origin = if (host != null) host.boundsOf(rootCoords[0])?.topLeft else Offset.Zero
                val portal = host != null
                layout(if (portal) cs.maxWidth else 0, if (portal) cs.maxHeight else 0) {
                    if (origin != null && (!portal || host.boundsOf(rootCoords[0]) != Rect.Zero)) {
                        p.place(IntOffset((origin.x - 1.dp.toPx()).roundToInt(), (origin.y - 1.dp.toPx()).roundToInt()))
                    }
                }
            }
            val sized = Modifier.width(min(304f, winW - 32f).dp)
            if (host != null) Portal(20f) { Box(Modifier.fillMaxSize().then(place)) { Box(sized) { panel() } } }
            else Box(place) { Box(sized) { panel() } }
        }
    }
}

private var swatchCount = 0
private fun newSwatchId() = "swatch-${kotlin.time.TimeSource.Monotonic.markNow().hashCode().toString(36)}-${swatchCount++}"

@Composable
private fun ColorPanel(
    hsva: ArcHsva, css: Color, opaque: Color, pure: Color, hex: String, label: String, fill: Color,
    progress: SpringValue, fade: Animatable<Float, *>, panelSize: Size, triggerSize: Size, reduced: Boolean, active: String?,
    onPanelSize: (Size) -> Unit, onActive: (String?) -> Unit, onCommit: (ArcHsva) -> Unit, onDone: () -> Unit, onEscape: () -> Unit,
    areaFocus: FocusRequester, onPick: (() -> Unit)?,
    field: @Composable () -> Unit, contrast: @Composable () -> Unit, swatches: @Composable () -> Unit,
) {
    val c = ArcTheme.colors
    val fonts = ArcTheme.fonts
    val density = LocalDensity.current
    val q = clamp01(progress.value)
    val shape = GrowShape(q) { d -> with(d) { ((panelSize.width - triggerSize.width) * (1 - q)).dp.toPx() to ((panelSize.height - triggerSize.height) * (1 - q)).dp.toPx() } }
    // The drop shadow follows the clipped shape, so it grows with the panel.
    val shadows = if (c.isDark) listOf(ShadowLayer(20.dp, 44.dp, Color.Black.copy(alpha = .5f)))
    else listOf(ShadowLayer(18.dp, 36.dp, Color.Black.copy(alpha = .12f)), ShadowLayer(2.dp, 6.dp, Color.Black.copy(alpha = .06f)))
    val contentAlpha = clamp01((progress.value - .35f) / (.9f - .35f))
    val contentY = -10f * (1f - clamp01(progress.value))
    val panelShape = RoundedCornerShape(ArcRadius.panel)
    val nameStyle = fonts.body(ArcTextSize.xs).copy(lineHeight = 1.15.em)
    val hexStyle = fonts.body(ArcTextSize.sm, FontWeight.Medium).copy(lineHeight = 1.15.em, fontFeatureSettings = "tnum")

    Box(Modifier.graphicsLayer { alpha = fade.value }) {
    // The drop shadow follows the clipped shape: a box the size of the clip, so the outline is rebuilt as it grows.
    Box(
        Modifier.matchParentSize().layout { m, cs ->
            val (dx, dy) = shape.inset(this)
            val w = max(0, (cs.maxWidth - dx).roundToInt()); val h = max(0, (cs.maxHeight - dy).roundToInt())
            val p = m.measure(Constraints.fixed(w, h))
            layout(cs.maxWidth, cs.maxHeight) { p.place(0, 0) }
        }.then(shadows.asReversed().fold(Modifier as Modifier) { m, l -> m.dropShadow(RoundedCornerShape((22f + 4f * q).dp), Shadow(radius = l.blur, color = l.color, offset = DpOffset(0.dp, l.y))) }),
    )
    Box(
        Modifier
            .clip(shape)
            .onSizeChanged { onPanelSize(Size(it.width / density.density, it.height / density.density)) }
            .onPreviewKeyEvent { e -> if (e.type == KeyEventType.KeyDown && e.key == Key.Escape) { onEscape(); true } else false },
    ) {
        Column(
            Modifier.fillMaxWidth().background(fill, panelShape).border(1.dp, c.border, panelShape).padding(1.dp).padding(bottom = 14.dp)
                .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false) } },
        ) {
            // The head repeats the trigger, so the swatch never moves while the panel grows out of it.
            Row(Modifier.fillMaxWidth().height(44.dp).padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Chip(css)
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    ArcText(label, style = nameStyle, color = c.textSecondary, maxLines = 1)
                    ArcText(hex, style = hexStyle, color = c.foreground, maxLines = 1)
                }
                Row(Modifier.padding(start = 10.dp).graphicsLayer { alpha = contentAlpha }, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (onPick != null) IconButton(ArcIcon.Pipette, "Pick a color from the screen", onPick)
                    IconButton(ArcIcon.Check, "Done", onDone)
                }
            }
            Column(
                Modifier.fillMaxWidth().graphicsLayer { alpha = contentAlpha; translationY = contentY.dp.toPx() }.padding(start = 14.dp, end = 14.dp, top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Area(hsva, opaque, pure, reduced, active == "area", areaFocus, onActive = { onActive(if (it) "area" else null) }) { s, v -> onCommit(hsva.copy(s = s, v = v)) }
                ColorSlider("Hue", hsva.h / 360f, reduced, active == "hue", pure,
                    track = { w ->
                        val t = 11.dp.toPx() / w; val span = (w - 22.dp.toPx()) / w
                        Brush.horizontalGradient(
                            0f to Color.Red, t to Color.Red, (t + span * .1666f) to Color.Yellow, (t + span * .3333f) to Color.Green, .5f to Color.Cyan,
                            (t + span * .6666f) to Color.Blue, (t + span * .8333f) to Color.Magenta, (1f - t) to Color.Red, 1f to Color.Red,
                        )
                    },
                    checkered = false, onActive = { onActive(if (it) "hue" else null) },
                    onKey = { step -> onCommit(hsva.copy(h = clamp01(hsva.h + step, 0f, 359.9f))) },
                ) { f -> onCommit(hsva.copy(h = clamp01(f * 360f, 0f, 359.9f))) }
                ColorSlider("Opacity", hsva.a, reduced, active == "alpha", css,
                    track = { w ->
                        val t = 11.dp.toPx() / w
                        Brush.horizontalGradient(0f to opaque.copy(alpha = 0f), t to opaque.copy(alpha = 0f), (1f - t) to opaque, 1f to opaque)
                    },
                    checkered = true, onActive = { onActive(if (it) "alpha" else null) },
                    onKey = { step -> onCommit(hsva.copy(a = clamp01(hsva.a + step / 100f))) },
                ) { f -> onCommit(hsva.copy(a = clamp01(f))) }
                field()
                contrast()
                swatches()
            }
        }
    }
    }
}

@Composable
private fun IconButton(icon: ArcIcon, label: String, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val fast = tween<Float>(ArcMotion.Duration.fast, easing = ArcMotion.Ease.standard)
    val bg by animateCssColorAsState(if (hovered) c.surfaceMuted else c.surfaceMuted.copy(alpha = 0f), fast)
    val fg by animateCssColorAsState(if (hovered) c.foreground else c.textSecondary, fast)
    val scale by rememberPressScale(src, PressSpec(.94f, fast, fast))
    Box(
        Modifier.size(32.dp).graphicsLayer { scaleX = scale; scaleY = scale }.background(bg, RoundedCornerShape(12.dp))
            .hoverable(src).clickable(src, null, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { ArcIconView(icon, size = 18.dp, color = fg, strokeWidth = 1.75f) }
}

/** Tracks a pointer drag and reports its position as fractions of the element's box. */
private fun Modifier.pad(onActive: (Boolean) -> Unit, onMove: (Float, Float) -> Unit) = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        onActive(true)
        onMove(clamp01(down.position.x / size.width), clamp01(down.position.y / size.height))
        while (true) {
            val e = awaitPointerEvent()
            val ch = e.changes.firstOrNull { it.id == down.id } ?: break
            if (!ch.pressed) { ch.consume(); break }
            if (ch.position != ch.previousPosition) onMove(clamp01(ch.position.x / size.width), clamp01(ch.position.y / size.height))
            ch.consume()
        }
        onActive(false)
    }
}

private fun Modifier.thumbShadow() = boxShadow(
    ArcShadow(listOf(ShadowLayer(0.dp, 0.dp, Color.White, spread = 3.dp), ShadowLayer(2.dp, 8.dp, Color.Black.copy(alpha = .3f)))), CircleShape,
)

@Composable
private fun Area(hsva: ArcHsva, opaque: Color, pure: Color, reduced: Boolean, active: Boolean, focus: FocusRequester, onActive: (Boolean) -> Unit, onMove: (Float, Float) -> Unit) {
    val x = follow(hsva.s, reduced, active)
    val y = follow(1f - hsva.v, reduced, active)
    val scale by animateFloatAsState(if (active) 1.2f else 1f, if (reduced) tween(0) else tween(ArcMotion.Duration.spring, easing = ArcMotion.Ease.spring))
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier.fillMaxWidth().height(164.dp)
            .drawBehind {
                val r = CornerRadius(16.dp.toPx())
                drawRoundRect(pure, cornerRadius = r)
                drawRoundRect(Brush.horizontalGradient(listOf(Color.White, Color.White.copy(alpha = 0f))), cornerRadius = r)
                drawRoundRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0f), Color.Black)), cornerRadius = r)
                drawRoundRect(Color.Black.copy(alpha = .08f), Offset(.5.dp.toPx(), .5.dp.toPx()), Size(size.width - 1.dp.toPx(), size.height - 1.dp.toPx()), CornerRadius(16.dp.toPx() - .5.dp.toPx()), style = Stroke(1.dp.toPx()))
            }
            .pad(onActive) { fx, fy -> onMove(fx, 1f - fy) }
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val size = if (e.isShiftPressed || e.key == Key.PageUp || e.key == Key.PageDown) 10f else 1f
                val step = when (e.key) {
                    Key.DirectionRight -> size to 0f; Key.DirectionLeft -> -size to 0f
                    Key.DirectionUp -> 0f to size; Key.DirectionDown -> 0f to -size
                    Key.PageUp -> 10f to 0f; Key.PageDown -> -10f to 0f
                    else -> return@onPreviewKeyEvent false
                }
                onMove(clamp01(hsva.s + step.first / 100f), clamp01(hsva.v + step.second / 100f)); true
            },
    ) {
        Box(
            Modifier.layout { m, cs ->
                val p = m.measure(Constraints.fixed(22.dp.roundToPx(), 22.dp.roundToPx()))
                layout(cs.maxWidth, cs.maxHeight) { p.place((x.value * cs.maxWidth - p.width / 2f).roundToInt(), (y.value * cs.maxHeight - p.height / 2f).roundToInt()) }
            }.graphicsLayer { scaleX = scale; scaleY = scale }
                .thumbShadow().background(opaque, CircleShape)
                .drawBehind { drawCircle(Color.Black.copy(alpha = .12f), radius = size.minDimension / 2 - .5.dp.toPx(), style = Stroke(1.dp.toPx())) }
                .focusRequester(focus).focusable()
                .semantics { contentDescription = "Saturation ${(hsva.s * 100).roundToInt()}%, brightness ${(hsva.v * 100).roundToInt()}%" },
        )
    }
}

@Composable
private fun ColorSlider(
    label: String, value: Float, reduced: Boolean, active: Boolean, thumbFill: Color, track: DrawScope.(Float) -> Brush, checkered: Boolean,
    onActive: (Boolean) -> Unit, onKey: (Float) -> Unit, onChange: (Float) -> Unit,
) {
    val dark = ArcTheme.colors.isDark
    val x = follow(value, reduced, active)
    val scale by animateFloatAsState(if (active) 1.2f else 1f, if (reduced) tween(0) else tween(ArcMotion.Duration.spring, easing = ArcMotion.Ease.spring))
    Box(
        Modifier.fillMaxWidth().height(14.dp)
            .drawBehind {
                val r = CornerRadius(size.height / 2)
                if (checkered) clipPath(Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, r)) }) { checker(dark) }
                drawRoundRect(track(size.width), cornerRadius = r)
                drawRoundRect(Color.Black.copy(alpha = .08f), Offset(.5.dp.toPx(), .5.dp.toPx()), Size(size.width - 1.dp.toPx(), size.height - 1.dp.toPx()), CornerRadius(size.height / 2 - .5.dp.toPx()), style = Stroke(1.dp.toPx()))
            }
            .padding(horizontal = 11.dp)
            .pad(onActive) { fx, _ -> onChange(fx) }
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val size = if (e.isShiftPressed) 10f else 1f
                when (e.key) {
                    Key.DirectionRight, Key.DirectionUp -> onKey(size); Key.DirectionLeft, Key.DirectionDown -> onKey(-size)
                    Key.PageUp -> onKey(10f); Key.PageDown -> onKey(-10f)
                    Key.MoveHome -> onChange(0f); Key.MoveEnd -> onChange(1f)
                    else -> return@onPreviewKeyEvent false
                }
                true
            },
    ) {
        Box(
            Modifier.layout { m, cs ->
                val p = m.measure(Constraints.fixed(22.dp.roundToPx(), 22.dp.roundToPx()))
                layout(cs.maxWidth, cs.maxHeight) { p.place((x.value * cs.maxWidth - p.width / 2f).roundToInt(), ((cs.maxHeight - p.height) / 2f).roundToInt()) }
            }.graphicsLayer { scaleX = scale; scaleY = scale }
                .thumbShadow().clip(CircleShape)
                .drawBehind {
                    checker(dark)
                    drawCircle(thumbFill)
                    drawCircle(Color.Black.copy(alpha = .12f), radius = size.minDimension / 2 - .5.dp.toPx(), style = Stroke(1.dp.toPx()))
                }
                .focusable().semantics { contentDescription = label },
        )
    }
}

@Composable
private fun ColorField(
    kind: ArcColorFormat, text: String, draft: TextFieldValue?, invalid: Boolean, morph: Triple<Int, String, String>?, morphPhase: Int, shakeX: Float, label: String,
    onDraft: (TextFieldValue) -> Unit, onCycle: () -> Unit, onSubmit: () -> Unit, onEscape: () -> Boolean, onBlur: () -> Unit,
) {
    val c = ArcTheme.colors
    val fonts = ArcTheme.fonts
    val fast = tween<Float>(ArcMotion.Duration.fast, easing = ArcMotion.Ease.standard)
    val border by animateCssColorAsState(if (invalid) c.danger else c.border, fast)
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val formatBg by animateCssColorAsState(if (hovered) c.foreground.copy(alpha = .05f) else c.foreground.copy(alpha = 0f), fast)
    val shape = RoundedCornerShape(14.dp)
    val inputStyle = fonts.control(ArcTextSize.xs, FontWeight.Normal).copy(fontFeatureSettings = "tnum", color = c.foreground)
    val morphStyle = fonts.body(ArcTextSize.xs).copy(fontFeatureSettings = "tnum", color = c.foreground)
    var focused by remember { mutableStateOf(false) }
    Column {
        Row(
            Modifier.padding(top = 2.dp).fillMaxWidth().height(40.dp).graphicsLayer { translationX = shakeX.dp.toPx() }
                .background(c.surfaceMuted, shape).border(1.dp, border, shape).padding(1.dp).clip(RoundedCornerShape(13.dp)),
        ) {
            Box(
                Modifier.fillMaxHeight().widthIn(min = 56.dp).background(formatBg)
                    .drawBehind { drawRect(c.border, Offset(size.width - 1.dp.toPx(), 0f), Size(1.dp.toPx(), size.height)) }
                    .hoverable(src).clickable(src, null, onClick = onCycle)
                    .semantics { contentDescription = "Format: ${kind.label}. Switch format" }
                    .padding(start = 10.dp, end = 11.dp),
                contentAlignment = Alignment.Center,
            ) { ArcTextMorph(kind.label, fonts.control(ArcTextSize.xs, FontWeight.Medium).copy(color = c.foreground)) }
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                CompositionLocalProvider(LocalTextSelectionColors provides TextSelectionColors(c.foreground, c.accent.copy(alpha = .3f))) {
                    BasicTextField(
                        value = draft ?: TextFieldValue(text, TextRange(text.length)),
                        onValueChange = { if (it.text != (draft?.text ?: text) || draft != null) onDraft(it) },
                        singleLine = true,
                        textStyle = if (morph != null) inputStyle.copy(color = Color.Transparent) else inputStyle,
                        cursorBrush = SolidColor(c.foreground),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp)
                            .onFocusChanged { if (focused && !it.isFocused) onBlur(); focused = it.isFocused }
                            .semantics { contentDescription = "$label in ${kind.label}" }
                            .onPreviewKeyEvent { e ->
                                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                when (e.key) {
                                    Key.Enter, Key.NumPadEnter -> { onSubmit(); true }
                                    Key.Escape -> onEscape()
                                    else -> false
                                }
                            },
                    )
                }
                if (morph != null) Box(Modifier.fillMaxSize().clipToBounds().padding(horizontal = 10.dp), contentAlignment = Alignment.CenterStart) {
                    ArcTextMorph(if (morphPhase == 0) morph.second else morph.third, morphStyle)
                }
            }
        }
        // margin: -10px 2px -4px against the body's 14px gap: 4px below the field, 10px above what follows.
        if (invalid) ArcText("Enter a hex, RGB, HSL, or OKLCH color", Modifier.padding(horizontal = 2.dp).layout { m, cs ->
            val p = m.measure(cs)
            layout(p.width, p.height) { p.place(0, 4.dp.roundToPx()) }
        }, style = fonts.body(ArcTextSize.xs), color = c.danger)
    }
}

@Composable
private fun ContrastRow(ratio: SpringValue, grade: String, color: Color, background: Color, reduced: Boolean) {
    val c = ArcTheme.colors
    val fonts = ArcTheme.fonts
    val sm = fonts.body(ArcTextSize.sm, FontWeight.Medium)
    val std = tween<Float>(ArcMotion.Duration.standard, easing = ArcMotion.Ease.standard)
    val (tint, wash) = when (grade) {
        "Fails" -> c.danger to .12f
        "AA large" -> c.warning to .16f
        else -> c.success to .14f
    }
    val gradeBg by animateCssColorAsState(tint.copy(alpha = wash), std)
    val gradeFg by animateCssColorAsState(tint, std)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(36.dp, 28.dp).background(background, RoundedCornerShape(9.dp)).border(1.dp, c.border, RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
            ArcText("Aa", style = sm, color = color, maxLines = 1)
        }
        // min-width: 4.4ch, in Inter's tabular zero at 14px.
        Box(Modifier.widthIn(min = (4.4f * 14f * .6328f).dp)) {
            ArcText("${(kotlin.math.round(ratio.value * 100) / 100).let { formatFixed2(it) }}:1", style = sm.copy(fontFeatureSettings = "tnum"), color = c.foreground, maxLines = 1)
        }
        ArcText("against background", Modifier.weight(1f), style = fonts.body(ArcTextSize.xs), color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.height(22.dp).background(gradeBg, ArcRadius.pill).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            PopSwap(grade, alignment = Alignment.Center) { g ->
                val m = presence(
                    if (reduced) MotionFrame(alpha = 0f) else MotionFrame(alpha = 0f, y = (.3f * 12f).dp, blur = ArcMotion.Blur.subtle.dp),
                    if (reduced) MotionFrame(alpha = 0f) else MotionFrame(alpha = 0f, y = (.3f * 12f).dp, blur = ArcMotion.Blur.subtle.dp),
                    MotionSpecs.all(if (reduced) tween(ArcMotion.Duration.instant) else tween(ArcMotion.Duration.standard, easing = ArcMotion.Ease.enter)),
                    MotionSpecs.all(tween(ArcMotion.Duration.instant, easing = ArcMotion.Ease.motionEaseInOut)),
                )
                ArcText(g, m, style = fonts.body(ArcTextSize.xs, FontWeight.Medium), color = gradeFg, maxLines = 1)
            }
        }
    }
}

private fun formatFixed2(v: Float): String {
    val n = kotlin.math.round(v * 100).toLong()
    return "${n / 100}.${(abs(n) % 100).toString().padStart(2, '0')}"
}

private class SwatchItem(val swatch: ArcColorSwatch, entering: Boolean) {
    val visible = MutableTransitionState(!entering).apply { targetState = true }
    val x = Animatable(Float.NaN)
}

@Composable
private fun SwatchRow(list: List<ArcColorSwatch>, hex: String, reduced: Boolean, onAdd: () -> Unit, onApply: (ArcColorSwatch) -> Unit, onChange: (List<ArcColorSwatch>) -> Unit) {
    val c = ArcTheme.colors
    val scope = rememberCoroutineScope()
    val items = remember { mutableStateListOf<SwatchItem>().apply { list.forEach { add(SwatchItem(it, false)) } } }
    // Present items, in list order, plus leaving ones where they were.
    val ids = list.map { it.id }.toSet()
    for (s in list) if (items.none { it.swatch.id == s.id && it.visible.targetState }) items.add(SwatchItem(s, true))
    for (it in items) if (it.swatch.id !in ids) it.visible.targetState = false
    items.removeAll { !it.visible.targetState && !it.visible.currentState && it.visible.isIdle }
    val step = 36f
    val order = list.map { s -> items.first { it.swatch.id == s.id && it.visible.targetState } }

    // Drag to reorder: the held swatch follows the pointer and its neighbours make way as it crosses their centers.
    var dragging by remember { mutableStateOf<String?>(null) }
    val dragX = remember { Animatable(0f) }
    val latest = remember { arrayOf(list) }
    latest[0] = list

    val addSrc = remember { MutableInteractionSource() }
    val addHover by addSrc.collectIsHoveredAsState()
    val fast = tween<Float>(ArcMotion.Duration.fast, easing = ArcMotion.Ease.standard)
    val addBorder by animateCssColorAsState(if (addHover) c.foreground else c.borderStrong, fast)
    val addFg by animateCssColorAsState(if (addHover) c.foreground else c.textSecondary, fast)
    val addScale by rememberPressScale(addSrc, PressSpec(.92f, fast, fast))

    Row(Modifier.fillMaxWidth().height(32.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier.size(30.dp).graphicsLayer { scaleX = addScale; scaleY = addScale }
                .drawBehind {
                    val w = 1.dp.toPx()
                    // A 1px dashed circle, with Chrome's 3px dashes.
                    drawCircle(addBorder, radius = size.minDimension / 2 - w / 2, style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))))
                }
                .hoverable(addSrc).clickable(addSrc, null, onClick = onAdd).semantics { contentDescription = "Save $hex" },
            contentAlignment = Alignment.Center,
        ) { ArcIconView(ArcIcon.Plus, size = 16.dp, color = addFg, strokeWidth = 1.75f) }
        Box(Modifier.weight(1f).height(30.dp)) {
            for (item in items) key(item.swatch.id, item.hashCode()) {
                val index = order.indexOf(item)
                val target = (if (index >= 0) index else items.indexOf(item).coerceAtMost(max(0, order.size))) * step
                LaunchedEffect(target) {
                    if (item.x.value.isNaN() || reduced) item.x.snapTo(target)
                    else item.x.animateTo(target, ArcMotion.Spring.smooth.spec())
                }
                if (item.x.value.isNaN()) LaunchedEffect(Unit) { item.x.snapTo(target) }
                androidx.compose.animation.AnimatedVisibility(visibleState = item.visible, modifier = Modifier.layout { m, cs ->
                    val p = m.measure(cs.copy(minWidth = 0, minHeight = 0))
                    val held = dragging == item.swatch.id
                    val x = if (held) dragX.value else item.x.value.takeIf { !it.isNaN() } ?: target
                    layout(0, 0) { p.place((x * density).roundToInt(), 0, if (held) 2f else 0f) }
                }, enter = EnterTransition.None, exit = ExitTransition.None) {
                    val m = presence(
                        if (reduced) MotionFrame(alpha = 0f) else MotionFrame(alpha = 0f, scale = .4f),
                        if (reduced) MotionFrame(alpha = 0f) else MotionFrame(alpha = 0f, scale = .4f),
                        MotionSpecs.all(if (reduced) tween(0) else ArcMotion.Spring.snappy.spec()),
                        MotionSpecs.all(tween(ArcMotion.Duration.fast)),
                    )
                    val held = dragging == item.swatch.id
                    val lift by animateFloatAsState(if (held && !reduced) 1.15f else 1f, ArcMotion.Spring.snappy.spec())
                    val current = item.swatch.color.uppercase() == hex
                    val chipScale by animateFloatAsState(if (current) .78f else 1f, if (reduced) tween(0) else tween(ArcMotion.Duration.spring, easing = ArcMotion.Ease.spring))
                    Box(
                        m.size(30.dp).graphicsLayer { scaleX = lift; scaleY = lift }
                            .then(if (current) Modifier.drawBehind { drawCircle(c.foreground, radius = size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx())) } else Modifier)
                            .pointerInput(item.swatch.id) {
                                awaitEachGesture {
                                    val down = awaitFirstDown()
                                    var moved = false
                                    val startX = item.x.value
                                    var travel = 0f
                                    while (true) {
                                        val e = awaitPointerEvent()
                                        val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!ch.pressed) { ch.consume(); break }
                                        travel = (ch.position.x - down.position.x) / density
                                        if (!moved && abs(travel) > 3f) { moved = true; dragging = item.swatch.id; scope.launch { dragX.snapTo(startX) } }
                                        if (moved) {
                                            ch.consume()
                                            val x = startX + travel
                                            scope.launch { dragX.snapTo(x) }
                                            val cur = latest[0]
                                            val from = cur.indexOfFirst { it.id == item.swatch.id }
                                            val to = ((x + step / 2) / step).toInt().coerceIn(0, cur.size - 1)
                                            if (from >= 0 && to != from) onChange(cur.toMutableList().apply { add(to, removeAt(from)) })
                                        }
                                    }
                                    if (moved) {
                                        dragging = null
                                        scope.launch { item.x.snapTo(dragX.value) }
                                    } else onApply(item.swatch)
                                }
                            }
                            .semantics { contentDescription = "${item.swatch.color}. Alt and arrow keys to move, Delete to remove" },
                        contentAlignment = Alignment.Center,
                    ) { Chip(colorOf(item.swatch.color), Modifier.graphicsLayer { scaleX = chipScale; scaleY = chipScale }, 26.dp) }
                }
            }
        }
    }
}
