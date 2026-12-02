package arc.compose.components.text

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.presence
import arc.compose.motion.springWidth
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow

private fun amountIn(text: String) = Regex("""-?\d+(?:\.\d+)?""").find(text.replace(",", ""))?.value?.toDoubleOrNull() ?: Double.NaN

/** Copy that holds a number enters from the side it moved toward: larger rises from below, smaller drops from above. */
@Composable
internal fun DirectionalSwap(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) {
    val reduced = ArcTheme.reducedMotion
    val em = with(LocalDensity.current) { style.fontSize.toDp() }
    var shown by remember { mutableStateOf(text) }
    var direction by remember { mutableStateOf(1) }
    if (shown != text) { direction = if (amountIn(text) < amountIn(shown)) -1 else 1; shown = text }
    PopSwap(text, modifier) { t ->
        val d = direction
        val m = if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(tween(ArcMotion.Duration.instant)), MotionSpecs.all(tween(ArcMotion.Duration.instant)))
        else presence(
            MotionFrame(alpha = 0f, y = em * (.3f * d), blur = ArcMotion.Blur.soft.dp), MotionFrame(alpha = 0f, y = em * (-.3f * d), blur = ArcMotion.Blur.subtle.dp),
            MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast)),
        )
        ArcText(t, m, style = style, color = color, maxLines = maxLines)
    }
}

/** Port of registry/components/metric-card: a label, an odometer value and context, with a signed change pill that reads its direction in colour. */
@Composable
fun ArcMetricCard(label: String, value: Double, context: String, modifier: Modifier = Modifier, suffix: String = "", change: String? = null) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val narrow = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } <= 380.dp
    val shape = RoundedCornerShape(ArcRadius.surface)
    val body = ArcTheme.fonts.body(ArcTextSize.sm)
    Column(
        modifier.boxShadow(ArcTheme.shadows.resting, shape).background(c.surface, shape).border(1.dp, c.border, shape)
            .padding((if (narrow) ArcSpace.s4 else ArcSpace.s6) + 1.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(bottom = if (narrow) ArcSpace.s6 else ArcSpace.s8), horizontalArrangement = Arrangement.spacedBy(ArcSpace.s3), verticalAlignment = if (narrow) Alignment.Top else Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { DirectionalSwap(label, body, c.textSecondary) }
            var last by remember { mutableStateOf(change ?: "") }
            if (change != null) last = change
            AnimatedVisibility(change != null, enter = EnterTransition.None, exit = ExitTransition.None) {
                val m = if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.Instant, MotionSpecs.Instant)
                else presence(MotionFrame(alpha = 0f, scale = .96f), MotionFrame(alpha = 0f, scale = .96f), MotionSpecs.all(ArcMotion.Spring.snappy.spec()), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast)))
                val trend = if (last.startsWith("+")) 1 else if (last.startsWith("-") || last.startsWith("−")) -1 else 0
                val tone = when (trend) { 1 -> c.success; -1 -> c.danger; else -> c.textSecondary }
                Box(
                    m.background(if (trend == 0) Color.Transparent else mixOklab(tone, Color.Transparent, .11f), ArcRadius.pill)
                        .border(1.dp, if (trend == 0) c.border else Color.Transparent, ArcRadius.pill).padding(horizontal = 9.dp, vertical = 4.dp),
                ) { Box(Modifier.springWidth(ArcMotion.Spring.morph.spec(), !reduced)) { DirectionalSwap(last, body.copy(fontFeatureSettings = "tnum"), tone, maxLines = 1) } }
            }
        }
        ArcAnimatedCounter(value, suffix = suffix, animateOnView = true)
        Box(Modifier.padding(top = ArcSpace.s4)) { DirectionalSwap(context, body, c.textMuted) }
    }
}
