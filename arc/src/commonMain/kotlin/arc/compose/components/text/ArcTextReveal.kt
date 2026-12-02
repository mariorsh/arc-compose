package arc.compose.components.text

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.bleed
import arc.compose.motion.gradientMask
import arc.compose.motion.motionFrame
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * CSS `text-wrap: balance`: the narrowest width (down to half) that keeps the same number of lines, so lines come out
 * even. Returns the width to lay the text out in.
 */
internal fun balancedWidth(measurer: TextMeasurer, text: String, style: TextStyle, maxWidth: Int): Int {
    val lines = measurer.measure(text, style, constraints = Constraints(maxWidth = maxWidth)).lineCount
    if (lines <= 1) return maxWidth
    var lo = maxWidth / 2; var hi = maxWidth
    while (hi - lo > 1) {
        val mid = (lo + hi) / 2
        if (measurer.measure(text, style, constraints = Constraints(maxWidth = mid)).lineCount > lines) lo = mid else hi = mid
    }
    return hi
}

/**
 * Port of registry/components/text-reveal. Each word rises out of its own clip with a feathered bottom edge while it
 * sharpens from a blur, on three tracks (rise .76s, fade .44s, focus .58s), staggered by word. `\n` breaks a line.
 * Remount it (a new key) to replay.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArcTextReveal(text: String, style: TextStyle, modifier: Modifier = Modifier, heading: Boolean = true, delaySeconds: Float = 0f) {
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val lines = text.split("\n").map { l -> l.split(" ").filter { it.isNotEmpty() } }
    val count = lines.sumOf { it.size }
    val step = minOf(ArcMotion.Stagger.word / 1000f, (ArcMotion.Duration.considered / 1000f) / maxOf(count, 1))
    val blur = if (heading) ArcMotion.Blur.text.dp else ArcMotion.Blur.soft.dp
    val em = with(density) { style.fontSize.toDp() }
    val measurer = rememberTextMeasurer()
    val zero = remember(style) { measurer.measure("0", style).size.width }
    BoxWithConstraints(modifier.clearAndSetSemantics { contentDescription = text.replace('\n', ' '); if (heading) this.heading() }) {
        // max-width: 24ch, then balanced lines.
        val cap = minOf(constraints.maxWidth, zero * 24)
        Column {
            var index = 0
            lines.forEachIndexed { lineIndex, words ->
                val w = balancedWidth(measurer, words.joinToString(" "), style, cap)
                FlowRow(Modifier.widthIn(max = with(density) { w.toDp() + 1.dp })) {
                    words.forEachIndexed { wordIndex, word ->
                        val position = index++
                        val delayMs = ((delaySeconds + position * step + lineIndex * step) * 1000).toInt()
                        RevealWord(if (wordIndex < words.size - 1) "$word " else word, style, em, blur, delayMs, reduced)
                    }
                }
            }
        }
    }
}

@Composable
private fun RevealWord(word: String, style: TextStyle, em: Dp, blur: Dp, delayMs: Int, reduced: Boolean) {
    val rise = remember { Animatable(0f) }
    val fade = remember { Animatable(0f) }
    val focus = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (reduced) { rise.snapTo(1f); focus.snapTo(1f); delay(delayMs.toLong()); fade.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.fast)); return@LaunchedEffect }
        launch { rise.animateTo(1f, tween(760, delayMs, ArcMotion.Ease.enter)) }
        launch { fade.animateTo(1f, tween(440, delayMs, ArcMotion.Ease.standard)) }
        launch { focus.animateTo(1f, tween(580, delayMs, ArcMotion.Ease.enter)) }
    }
    // The clip: room of .1em .16em .24em around the word, with the bottom .18em feathered out.
    val feather = with(LocalDensity.current) { (em * .18f).toPx() }
    Box(
        Modifier.bleed(em * .16f, em * .1f, em * .16f, em * .24f)
            .then(if (reduced) Modifier else Modifier.gradientMask { _, h -> Brush.verticalGradient(0f to Color.Black, ((h - feather) / h) to Color.Black, 1f to Color.Transparent) }),
    ) {
        Box(
            Modifier.motionFrame({ MotionFrame(alpha = fade.value, y = em * (.62f * (1f - rise.value)), blur = blur * (1f - focus.value)) })
                .padding(start = em * .16f, top = em * .1f, end = em * .16f, bottom = em * .24f),
        ) { ArcText(word, style = style, maxLines = 1) }
    }
}
