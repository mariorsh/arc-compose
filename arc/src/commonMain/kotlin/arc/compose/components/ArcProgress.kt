package arc.compose.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.presence
import arc.compose.motion.delayed
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import kotlin.math.roundToInt

/**
 * Port of registry/components/progress. One smooth spring drives both the fill and the counted label, so the number always
 * matches the bar; the fill slides in from the left, so its rounded end keeps its shape. At 100% a check settles in.
 */
@Composable
fun ArcProgress(value: Float, modifier: Modifier = Modifier, max: Float = 100f, label: String? = null, showValue: Boolean = false) {
    val colors = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val safeMax = if (max > 0f) max else 100f
    val percentage = ((value.coerceIn(0f, safeMax) / safeMax) * 100f).roundToInt()
    val complete = percentage >= 100
    val progress = remember { Animatable(percentage.toFloat()) }
    LaunchedEffect(percentage, reduced) {
        if (reduced) progress.snapTo(percentage.toFloat()) else progress.animateTo(percentage.toFloat(), ArcMotion.Spring.smooth.spec())
    }
    val fill by animateColorAsState(
        if (complete) colors.success else colors.accent,
        if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.standard, delayMs = if (complete) 200 else 0),
    )
    val text = ArcTheme.fonts.body(ArcTextSize.sm)
    val em = with(LocalDensity.current) { text.fontSize.toDp() }
    Column(modifier.fillMaxWidth().semantics {
        contentDescription = label ?: "Progress"
        progressBarRangeInfo = ProgressBarRangeInfo(value.coerceIn(0f, safeMax), 0f..safeMax)
        stateDescription = "$percentage%"
    }) {
        if (label != null || showValue) {
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f)) {
                    if (label != null) AnimatedContent(
                        label,
                        transitionSpec = { EnterTransition.None togetherWith ExitTransition.None using SizeTransform(clip = false) { _, _ -> snap() } },
                    ) { l ->
                        val m = if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(tween(ArcMotion.Duration.instant)), MotionSpecs.all(tween(ArcMotion.Duration.instant)))
                        else presence(
                            MotionFrame(alpha = 0f, y = em * .3f, blur = ArcMotion.Blur.soft.dp), MotionFrame(alpha = 0f, y = em * -.3f, blur = ArcMotion.Blur.subtle.dp),
                            MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast)),
                        )
                        ArcText(l, m, style = text, color = colors.textSecondary)
                    }
                }
                if (showValue) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    AnimatedVisibility(complete, enter = EnterTransition.None, exit = ExitTransition.None) {
                        val m = if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(tween(ArcMotion.Duration.instant)), MotionSpecs.all(tween(ArcMotion.Duration.instant)))
                        else presence(
                            MotionFrame(alpha = 0f, scale = .6f, blur = ArcMotion.Blur.subtle.dp), MotionFrame(alpha = 0f, scale = .6f, blur = ArcMotion.Blur.subtle.dp),
                            // Motion's `delay: .24` on the whole enter: completion lands as the fill arrives.
                            MotionSpecs.all(delayed(240, ArcMotion.Spring.snappy.spec())),
                            MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast)),
                        )
                        ArcIconView(ArcIcon.Check, m, size = 14.dp, color = colors.success, strokeWidth = 1.75f)
                    }
                    // A hidden "100%" reserves the widest count, so the check never shifts as the number gains a digit.
                    val tabular = text.copy(fontFeatureSettings = "tnum")
                    Box(contentAlignment = Alignment.CenterEnd) {
                        ArcText("100%", Modifier.graphicsLayer { alpha = 0f }.layout { m, c -> val p = m.measure(c); layout(p.width, 0) { } }, style = tabular)
                        ArcText("${progress.value.coerceIn(0f, 100f).roundToInt()}%", style = tabular, color = colors.textMuted)
                    }
                }
            }
        }
        val pill = RoundedCornerShape(99.dp)
        Box(Modifier.fillMaxWidth().height(7.dp).clip(pill).background(colors.surfaceMuted).border(1.dp, colors.border, pill).padding(1.dp).clip(pill)) {
            Box(Modifier.fillMaxSize().graphicsLayer { translationX = (progress.value.coerceIn(0f, 100f) - 100f) / 100f * size.width }.background(fill, pill))
        }
    }
}

/**
 * Port of registry/components/skeleton: blocks pulse 1 → .52 → 1 over 1.8s, each a beat (90ms) after the one above it,
 * eleven times, then rest. With [content], the placeholder crossfades into it and the height springs between them.
 */
@Composable
fun ArcSkeleton(
    modifier: Modifier = Modifier,
    lines: Int = 3,
    avatar: Boolean = false,
    loading: Boolean = true,
    content: (@Composable () -> Unit)? = null,
) {
    val reduced = ArcTheme.reducedMotion
    val placeholder = @Composable { m: Modifier -> SkeletonBlocks(m, lines.coerceIn(1, 6), avatar) }
    if (content == null) { placeholder(modifier); return }
    AnimatedContent(
        loading, modifier,
        transitionSpec = {
            EnterTransition.None togetherWith ExitTransition.None using SizeTransform(clip = true) { _, _ -> if (reduced) snap() else ArcMotion.Spring.smooth.spec() }
        },
    ) { isLoading ->
        val m = if (isLoading) presence(
            MotionFrame(alpha = 0f), MotionFrame(alpha = 0f),
            MotionSpecs.all(ArcMotion.tween(if (reduced) ArcMotion.Duration.instant else ArcMotion.Duration.fast)), MotionSpecs.all(tween(if (reduced) ArcMotion.Duration.instant else ArcMotion.Duration.fast)),
        ) else presence(
            if (reduced) MotionFrame(alpha = 0f) else MotionFrame(alpha = 0f, y = 4.dp), MotionFrame(alpha = 0f),
            MotionSpecs.all(ArcMotion.tween(if (reduced) ArcMotion.Duration.instant else ArcMotion.Duration.standard, ArcMotion.Ease.enter)),
            MotionSpecs.all(tween(if (reduced) ArcMotion.Duration.instant else ArcMotion.Duration.fast)),
        )
        Box(m) { if (isLoading) placeholder(Modifier) else content() }
    }
}

@Composable
private fun SkeletonBlocks(modifier: Modifier, count: Int, avatar: Boolean) {
    val colors = ArcTheme.colors
    val block = mixOklab(colors.borderStrong, colors.surface, .38f)
    val shape = RoundedCornerShape(ArcRadius.control)
    Row(modifier.fillMaxWidth().semantics { contentDescription = "Loading content" }, horizontalArrangement = Arrangement.spacedBy(ArcSpace.s4)) {
        if (avatar) Box(Modifier.size(44.dp).pulse(0).background(block, CircleShape))
        Column(Modifier.weight(1f).padding(top = ArcSpace.s1), verticalArrangement = Arrangement.spacedBy(ArcSpace.s3)) {
            for (i in 0 until count) {
                val first = i == 0
                val last = i == count - 1 && count > 1
                Box(Modifier.fillMaxWidth(if (first) .48f else if (last) .72f else 1f).height(if (first) ArcSpace.s4 else ArcSpace.s3).pulse(i + if (avatar) 1 else 0).background(block, shape))
            }
        }
    }
}

/** `animation: skeleton-pulse 1.8s ease-in-out calc(index * 90ms) 11 both`. */
@Composable
private fun Modifier.pulse(index: Int): Modifier {
    if (ArcTheme.reducedMotion) return this
    val anim = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        arc.compose.motion.frameDelay(index * 90L)
        repeat(11) {
            anim.animateTo(1f, keyframes {
                durationMillis = 1800
                1f at 0 using ArcMotion.Ease.inOut
                .52f at 900 using ArcMotion.Ease.inOut
            })
        }
    }
    return graphicsLayer { alpha = anim.value }
}
