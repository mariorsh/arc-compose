package arc.compose.components.text

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import arc.compose.motion.ArcMotion
import arc.compose.motion.ArcSpring
import arc.compose.motion.MotionFrame
import arc.compose.motion.PopSwap
import arc.compose.motion.bleed
import arc.compose.motion.delayed
import arc.compose.motion.gradientMask
import arc.compose.motion.inView
import arc.compose.motion.motionFrame
import arc.compose.motion.textSwap
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

/** A digit column keyed by place value, or a separator. */
private sealed class Part(val key: String) {
    class Digit(key: String, val digit: Int, val order: Int) : Part(key)
    class Text(key: String, val text: String) : Part(key)
}

/** en-US formatting split by place value, so 999 → 1,000 keeps the ones column the ones column. */
private fun partsFor(value: Double, decimals: Int): List<Part> {
    val negative = value < 0
    val scaled = (abs(value) * 10.0.pow(decimals)).roundToLong()
    val intPart = (scaled / 10.0.pow(decimals).toLong()).toString()
    val fracPart = if (decimals > 0) (scaled % 10.0.pow(decimals).toLong()).toString().padStart(decimals, '0') else ""
    val out = mutableListOf<Part>()
    var order = 0
    if (negative) out += Part.Text("minusSign0", "-")
    var place = intPart.length
    intPart.forEachIndexed { i, ch ->
        if (i > 0 && (intPart.length - i) % 3 == 0) out += Part.Text("g$place", ",")
        out += Part.Digit("i${--place}", ch - '0', order++)
    }
    if (decimals > 0) { out += Part.Text("d", "."); fracPart.forEachIndexed { i, ch -> out += Part.Digit("f$i", ch - '0', order++) } }
    return out
}

/** The reveal: the smooth spring stretched to the considered duration. */
private val RevealSpring = ArcSpring.visual(ArcMotion.Duration.considered / 1000f)

/**
 * Port of registry/components/animated-counter. Each digit is a wheel behind a feathered window that turns the way the
 * whole number moved, wrapping 9 → 0 like an odometer; place-value columns open and close their width when the number
 * gains or loses a digit. With [animateOnView] every wheel rolls up from zero the first time it scrolls into view.
 */
@Composable
fun ArcAnimatedCounter(
    value: Double,
    modifier: Modifier = Modifier,
    label: String? = null,
    prefix: String = "",
    suffix: String = "",
    decimals: Int = 0,
    animateOnView: Boolean = false,
    style: TextStyle = ArcTheme.fonts.display(ArcTextSize.xxxl, FontWeight.Medium).copy(lineHeight = 1.em, fontFeatureSettings = "tnum"),
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    var inView by remember { mutableStateOf(false) }
    var previous by remember { mutableStateOf(value) }
    var direction by remember { mutableStateOf(1) }
    if (value != previous) { direction = if (value > previous) 1 else -1; previous = value }
    val parts = partsFor(value, decimals)
    val armed = animateOnView && !inView
    val text = prefix + parts.joinToString("") { if (it is Part.Digit) "${it.digit}" else (it as Part.Text).text } + suffix
    val em = with(density) { style.fontSize.toDp() }

    // Every key ever shown keeps its slot so leaving columns can close.
    val known = remember { mutableStateOf(parts.map { it.key }) }
    val keys = parts.map { it.key }
    val merged = mergeOrder(known.value, keys).also { known.value = it }
    val last = remember { mutableMapOf<String, Part>() }
    parts.forEach { last[it.key] = it }

    Column(modifier.inView(true, .6f) { inView = it }.clearAndSetSemantics { contentDescription = text }) {
        if (label != null) {
            val ls = ArcTheme.fonts.body(ArcTextSize.xs)
            PopSwap(label, Modifier.padding(bottom = ArcSpace.s2)) { l -> ArcText(l, textSwap(with(density) { ls.fontSize.toDp() }, reduced), style = ls, color = c.textMuted) }
        }
        val first = remember { booleanArrayOf(true) }
        Row(verticalAlignment = Alignment.Top) {
            if (prefix.isNotEmpty()) ArcText(prefix, style = style, color = c.foreground)
            for (k in merged) key(k) {
                val present = k in keys
                val part = last[k]
                // Columns present at first composition stay still; later ones open.
                val state = remember(k) { MutableTransitionState(present && first[0]) }
                state.targetState = present
                if (part != null) {
                val morph = ArcMotion.Spring.morph
                AnimatedVisibility(
                    state,
                    enter = if (reduced) EnterTransition.None else expandHorizontally(morph.spec(IntSize(1, 1)), Alignment.Start) + fadeIn(morph.spec()),
                    exit = if (reduced) ExitTransition.None else shrinkHorizontally(morph.spec(IntSize(1, 1)), Alignment.Start) + fadeOut(morph.spec()),
                ) {
                    when (part) {
                        is Part.Digit -> Wheel(part.digit, direction, armed, minOf(part.order * ArcMotion.Stagger.item, 250), reduced, style)
                        is Part.Text -> ArcText(part.text, style = style, color = c.foreground)
                    }
                }
                            }
            }
            if (suffix.isNotEmpty()) ArcText(suffix, style = style, color = c.foreground)
        }
        first[0] = false
    }
}

private fun mergeOrder(old: List<String>, new: List<String>): List<String> {
    if (old == new) return new
    // Keep the new order and slot leaving keys back next to where they were.
    val result = new.toMutableList()
    old.forEachIndexed { i, k -> if (k !in result) result.add(minOf(i, result.size), k) }
    return result
}

/** One digit wheel; its position turns toward the target in the direction the number moved. */
@Composable
private fun Wheel(digit: Int, direction: Int, armed: Boolean, delayMs: Int, reduced: Boolean, style: TextStyle) {
    val c = ArcTheme.colors
    val em = with(LocalDensity.current) { style.fontSize.toDp() }
    val position = remember { Animatable(if (armed) 0f else digit.toFloat()) }
    val wheel = remember { intArrayOf(if (armed) 0 else digit, if (armed) 0 else digit, if (armed) 0 else 1) } // digit, target, revealed
    LaunchedEffect(digit, armed, reduced) {
        if (armed || wheel[0] == digit) { if (!armed) wheel[2] = 1; return@LaunchedEffect }
        wheel[1] += if (direction < 0 && wheel[2] == 1) -((wheel[0] - digit + 10) % 10) else (digit - wheel[0] + 10) % 10
        wheel[0] = digit
        val revealed = wheel[2] == 1
        wheel[2] = 1
        if (reduced) position.snapTo(wheel[1].toFloat())
        else position.animateTo(wheel[1].toFloat(), if (revealed) ArcMotion.Spring.smooth.spec() else delayed(delayMs, RevealSpring.spec()))
    }
    // The window reaches .16em past the line box and feathers out, so a turning digit fades at the edge.
    val feather = em * .16f
    val featherPx = with(LocalDensity.current) { feather.toPx() }
    Box(
        Modifier.bleed(top = feather, bottom = feather).clipToBounds()
            .gradientMask { _, h -> Brush.verticalGradient(0f to Color.Transparent, (featherPx * 1.5f / h) to Color.Black, (1f - featherPx * 1.5f / h) to Color.Black, 1f to Color.Transparent) }
            .padding(vertical = feather),
        contentAlignment = Alignment.Center,
    ) {
        ArcText("0", Modifier.alpha(0f), style = style)
        for (d in 0..9) {
            ArcText("$d", Modifier.motionFrame({
                val offset = ((((d - position.value) % 10f) + 15f) % 10f) - 5f
                val a = (1f - abs(offset)).coerceAtLeast(0f)
                MotionFrame(alpha = a, y = em * offset, blur = if (abs(offset) < .02f || abs(offset) >= 1f) 0.dp else ArcMotion.Blur.subtle.dp * abs(offset))
            }), style = style, color = c.foreground)
        }
    }
}
