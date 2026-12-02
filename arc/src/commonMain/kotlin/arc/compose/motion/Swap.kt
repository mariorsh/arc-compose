package arc.compose.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Arc's shared swap language for text: in from 0.3em below with a soft blur, out 0.3em up, faster. */
@Composable
fun AnimatedVisibilityScope.textSwap(em: Dp, reduced: Boolean): Modifier =
    if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(tween(ArcMotion.Duration.instant)), MotionSpecs.all(tween(ArcMotion.Duration.instant)))
    else presence(
        MotionFrame(alpha = 0f, y = em * .3f, blur = ArcMotion.Blur.soft.dp),
        MotionFrame(alpha = 0f, y = em * -.3f, blur = ArcMotion.Blur.subtle.dp),
        MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)),
        MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast)),
    )

/** And for icons: scale in from .6 on the snappy spring, out to .6, faster. */
@Composable
fun AnimatedVisibilityScope.iconSwap(reduced: Boolean): Modifier =
    if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(tween(ArcMotion.Duration.instant)), MotionSpecs.all(tween(ArcMotion.Duration.instant)))
    else presence(
        MotionFrame(alpha = 0f, scale = .6f, blur = ArcMotion.Blur.subtle.dp),
        MotionFrame(alpha = 0f, scale = .6f, blur = ArcMotion.Blur.subtle.dp),
        MotionSpecs.all(ArcMotion.Spring.snappy.spec()),
        MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast)),
    )

/** `<AnimatePresence mode="popLayout" initial={false}>` keyed by [target]: the old content leaves in place, out of layout. */
@Composable
fun <T> PopSwap(
    target: T, modifier: Modifier = Modifier, alignment: Alignment = Alignment.TopStart,
    /** What decides a swap; the default is the whole target. Outgoing content keeps the target it was shown with. */
    contentKey: (T) -> Any? = { it },
    content: @Composable AnimatedVisibilityScope.(T) -> Unit,
) {
    AnimatedContent(
        target, modifier,
        transitionSpec = { EnterTransition.None togetherWith ExitTransition.None using SizeTransform(clip = false) { _, _ -> snap() } },
        contentAlignment = alignment,
        label = "PopSwap",
        contentKey = contentKey,
    ) { content(it) }
}
