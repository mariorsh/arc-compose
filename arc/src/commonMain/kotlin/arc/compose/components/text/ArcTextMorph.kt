package arc.compose.components.text

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.bleed
import arc.compose.motion.gradientMask
import arc.compose.motion.motionFrame
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private class Glyph(val key: String, val char: Char, x: Float, appeared: Boolean) {
    val x = Animatable(x)
    val enter = Animatable(if (appeared) 1f else 0f)
    val exit = Animatable(0f)
    var leaving = false
}

/** Letters match by character and occurrence, so the second "i" in one string pairs with the second "i" in the next. */
private fun keysOf(text: String): List<Pair<String, Char>> {
    val seen = mutableMapOf<Char, Int>()
    return text.map { c -> val n = seen[c] ?: 0; seen[c] = n + 1; "$c-$n" to c }
}

/**
 * Port of registry/components/text-morph. Letters both labels share glide to their new places on the morph spring, new
 * letters sharpen in (staggered in reading order), removed letters blur away where they were, and the width follows on
 * the morph spring behind a soft trailing edge. One line; assistive tech reads the plain text.
 */
@Composable
fun ArcTextMorph(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val em = with(density) { style.fontSize.toDp() }
    val glyphs = remember { mutableStateListOf<Glyph>() }
    // Fractional advances, as the browser lays inline-blocks out; whole-pixel glyph boxes would add up.
    val widthOf = { c: Char -> measurer.measure(if (c == ' ') " " else c.toString(), style).getLineRight(0) }
    val frameWidth = remember { Animatable(-1f) }
    val keys = keysOf(text)
    // Target positions for this label.
    val targets = remember(text) { var x = 0f; keys.map { (k, c) -> val at = x; x += widthOf(c); Triple(k, c, at) } }
    val total = remember(text) { keys.sumOf { widthOf(it.second).toDouble() }.toFloat() }
    if (glyphs.isEmpty()) targets.forEach { (k, c, x) -> glyphs.add(Glyph(k, c, x, appeared = true)) }

    LaunchedEffect(text, reduced) {
        val present = targets.map { it.first }.toSet()
        val previous = glyphs.filter { !it.leaving }.map { it.key }.toSet()
        var entering = 0
        for ((k, c, x) in targets) {
            val g = glyphs.firstOrNull { it.key == k && !it.leaving }
            if (g == null) {
                val ng = Glyph(k, c, x, appeared = reduced)
                glyphs.add(ng)
                val order = entering++
                if (!reduced) launch {
                    ng.enter.animateTo(1f, tween(ArcMotion.Duration.standard + 40, 50 + minOf(order, 8) * ArcMotion.Stagger.char * 2, ArcMotion.Ease.enter))
                }
            } else if (reduced) launch { g.x.snapTo(x) } else launch { g.x.animateTo(x, ArcMotion.Spring.morph.spec()) }
        }
        glyphs.filter { it.key !in present && !it.leaving && it.key in previous }.forEach { g ->
            g.leaving = true
            launch {
                if (!reduced) g.exit.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.exit))
                glyphs.remove(g)
            }
        }
        if (frameWidth.value < 0f || reduced) frameWidth.snapTo(total) else launch { frameWidth.animateTo(total, ArcMotion.Spring.morph.spec()) }
    }

    // The frame: room of .5em around (.2em leading), the trailing .5em feathered, so letters arrive through a soft edge.
    val edge = with(density) { (em * .5f).toPx() }
    Box(
        modifier.clearAndSetSemantics { contentDescription = text }
            .bleed(em * .2f, em * .5f, em * .5f, em * .5f)
            .gradientMask { w, _ -> Brush.horizontalGradient(0f to Color.Black, ((w - edge) / w).coerceIn(0f, 1f) to Color.Black, 1f to Color.Transparent) },
    ) {
        Layout(
            content = {
                glyphs.forEach { g ->
                    ArcText(
                        if (g.char == ' ') " " else g.char.toString(),
                        Modifier.motionFrame({
                            val e = g.enter.value; val x = g.exit.value
                            if (x > 0f) MotionFrame(alpha = 1f - x, scale = 1f - .14f * x, y = em * (-.1f * x), blur = ArcMotion.Blur.soft.dp * x)
                            else MotionFrame(alpha = e, scale = .8f + .2f * e, y = em * (.14f * (1f - e)), blur = ArcMotion.Blur.soft.dp * (1f - e))
                        }, TransformOrigin(.5f, .6f)),
                        style = style, maxLines = 1,
                    )
                }
            },
            modifier = Modifier,
        ) { measurables, constraints ->
            val ps = measurables.map { it.measure(androidx.compose.ui.unit.Constraints()) }
            val h = ps.maxOfOrNull { it.height } ?: 0
            val pad = (em * .5f).roundToPx(); val lead = (em * .2f).roundToPx()
            val w = (if (frameWidth.value < 0f) total else frameWidth.value).roundToInt()
            layout(w + lead + pad, h + 2 * pad) {
                ps.forEachIndexed { i, p -> glyphs.getOrNull(i)?.let { p.place(lead + it.x.value.roundToInt(), pad) } }
            }
        }
    }
}
