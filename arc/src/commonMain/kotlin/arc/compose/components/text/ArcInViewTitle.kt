package arc.compose.components.text

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.onSizeChanged
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.bleed
import arc.compose.motion.gradientMask
import arc.compose.motion.inView
import arc.compose.motion.motionFrame
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTheme
import kotlinx.coroutines.launch

enum class ArcInViewVariant { Word, Line, Blur, Tracking, Wipe }

/** One title track: transform settles longest, blur clears sooner, opacity leads; hiding is a quick fade. */
private class Tracks { val move = Animatable(0f); val focus = Animatable(0f); val fade = Animatable(0f) }

@Composable
private fun rememberTracks(visible: Boolean, delayMs: Int, settleMs: Int, reduced: Boolean): Tracks {
    val t = remember { Tracks() }
    LaunchedEffect(visible, reduced) {
        val to = if (visible) 1f else 0f
        if (reduced) { t.move.snapTo(to); t.focus.snapTo(to); t.fade.snapTo(to); return@LaunchedEffect }
        if (!visible) { val s = ArcMotion.tween<Float>(ArcMotion.Duration.exit); launch { t.move.animateTo(0f, s) }; launch { t.focus.animateTo(0f, s) }; launch { t.fade.animateTo(0f, s) }; return@LaunchedEffect }
        launch { t.move.animateTo(1f, tween(settleMs, delayMs, ArcMotion.Ease.enter)) }
        launch { t.focus.animateTo(1f, tween((settleMs * .78f).toInt(), delayMs, ArcMotion.Ease.enter)) }
        launch { t.fade.animateTo(1f, tween((settleMs * .56f).toInt(), delayMs, ArcMotion.Ease.standard)) }
    }
    return t
}

/**
 * Port of registry/components/in-view-title: a section title that reveals itself once it scrolls into view. `Blur` sharpens
 * word by word; `Word` and `Line` rise out of a clip; `Tracking` opens tight letter spacing; `Wipe` uncovers it left to
 * right through a soft edge.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArcInViewTitle(text: String, style: TextStyle, modifier: Modifier = Modifier, variant: ArcInViewVariant = ArcInViewVariant.Blur, lines: List<String>? = null, once: Boolean = true) {
    val reduced = ArcTheme.reducedMotion
    var visible by remember { mutableStateOf(false) }
    val em = with(LocalDensity.current) { style.fontSize.toDp() }
    val words = text.split(" ").filter { it.isNotEmpty() }
    val stepMs = (minOf(ArcMotion.Stagger.word * 1.5f / 1000f, .4f / maxOf(words.size, 1)) * 1000).toInt()
    val root = modifier.inView(once, .45f) { visible = it }.clearAndSetSemantics { contentDescription = text; heading() }
    when (variant) {
        ArcInViewVariant.Word -> FlowRow(root) {
            words.forEachIndexed { i, w ->
                val t = rememberTracks(visible, i * stepMs, 800, reduced)
                Box(Modifier.bleed(em * .14f, em * .08f, em * .14f, em * .2f).clipToBounds().padding(start = em * .14f, top = em * .08f, end = em * .14f, bottom = em * .2f)) {
                    ArcText(if (i < words.size - 1) "$w " else w, Modifier.motionFrame({ MotionFrame(alpha = t.fade.value, y = em * (.9f * (1f - t.move.value))) }), style = style, maxLines = 1)
                }
            }
        }
        ArcInViewVariant.Line -> Column(root) {
            (lines?.takeIf { it.isNotEmpty() } ?: listOf(text)).forEachIndexed { i, line ->
                val t = rememberTracks(visible, i * ArcMotion.Stagger.line, 860, reduced)
                Box(Modifier.bleed(em * .12f, em * .06f, em * .12f, em * .18f).clipToBounds().padding(start = em * .12f, top = em * .06f, end = em * .12f, bottom = em * .18f)) {
                    // y: 112% of the line's own height.
                    var h by remember { mutableStateOf(0.dp) }
                    val density = LocalDensity.current
                    ArcText(line, Modifier.onSizeChanged { h = with(density) { it.height.toDp() } }.motionFrame({ MotionFrame(alpha = t.fade.value, y = h * (1.12f * (1f - t.move.value))) }), style = style)
                }
            }
        }
        ArcInViewVariant.Blur -> FlowRow(root) {
            words.forEachIndexed { i, w ->
                val t = rememberTracks(visible, i * stepMs, 800, reduced)
                ArcText(if (i < words.size - 1) "$w " else w, Modifier.motionFrame({
                    MotionFrame(alpha = t.fade.value, y = em * (.2f * (1f - t.move.value)), blur = ArcMotion.Blur.text.toDpLocal() * (1f - t.focus.value))
                }), style = style, maxLines = 1)
            }
        }
        ArcInViewVariant.Tracking -> FlowRow(root) {
            words.forEachIndexed { i, w ->
                val delayMs = i * ArcMotion.Stagger.char * 2
                val word = rememberTracks(visible, delayMs, 900, reduced)
                val letters = rememberTracks(visible, delayMs, 1000, reduced)
                val center = (w.length - 1) / 2f
                Row(Modifier.motionFrame({ MotionFrame(alpha = word.fade.value, blur = ArcMotion.Blur.soft.toDpLocal() * (1f - word.focus.value)) })) {
                    w.forEachIndexed { li, ch ->
                        ArcText(ch.toString(), Modifier.motionFrame({ MotionFrame(x = em * ((center - li) * .06f * (1f - letters.move.value))) }), style = style, maxLines = 1)
                    }
                    if (i < words.size - 1) ArcText(" ", style = style)
                }
            }
        }
        ArcInViewVariant.Wipe -> {
            val t = rememberTracks(visible, 0, 900, reduced)
            Box(
                root.bleed(em * .12f, em * .1f, em * .12f, em * .22f)
                    .motionFrame({ MotionFrame(x = em * (-.12f * (1f - t.move.value))) })
                    .gradientMask { w, _ ->
                        // mask-image: linear-gradient(90deg, #000 44%, transparent 56%); mask-size: 230%; position from 100% to 0%.
                        val maskW = w * 2.3f
                        val pos = 1f - wipeEase(t.move.value)
                        val left = (w - maskW) * pos
                        Brush.horizontalGradient(.44f to Color.Black, .56f to Color.Transparent, startX = left, endX = left + maskW)
                    }
                    .padding(start = em * .12f, top = em * .1f, end = em * .12f, bottom = em * .22f),
            ) { ArcText(text, style = style) }
        }
    }
}

/** The wipe's `--wipe` track uses ease-standard where the transform uses ease-enter; map one onto the other. */
private fun wipeEase(enterProgress: Float): Float {
    // Invert ease-enter to recover time, then apply ease-standard.
    var lo = 0f; var hi = 1f
    repeat(20) { val mid = (lo + hi) / 2; if (ArcMotion.Ease.enter.transform(mid) < enterProgress) lo = mid else hi = mid }
    return ArcMotion.Ease.standard.transform((lo + hi) / 2)
}

private fun Int.toDpLocal(): Dp = this.dp
