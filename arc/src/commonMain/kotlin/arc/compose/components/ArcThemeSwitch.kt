package arc.compose.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.presence
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTheme

enum class ArcThemeSwitchVariant { Reveal, Eclipse, Split, Rise }

/**
 * Port of registry/components/theme-switch: a secondary button whose sun and moon turn the same way (clockwise into dark,
 * back out of it), so the swap reads as one rotation. Each variant nudges the icon the way its page transition travels;
 * running that transition is up to [onThemeChange].
 */
@Composable
fun ArcThemeSwitch(
    dark: Boolean,
    onThemeChange: (dark: Boolean, variant: ArcThemeSwitchVariant) -> Unit,
    modifier: Modifier = Modifier,
    variant: ArcThemeSwitchVariant = ArcThemeSwitchVariant.Reveal,
    label: String? = null,
    iconOnly: Boolean = false,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val nudgeSpec = if (reduced) snap<Float>() else tween(ArcMotion.Duration.spring, easing = ArcMotion.Ease.spring)
    val nudgeScale by animateFloatAsState(if (dark && variant == ArcThemeSwitchVariant.Reveal) 1.08f else 1f, nudgeSpec)
    val nudgeX by animateFloatAsState(if (!dark) 0f else when (variant) { ArcThemeSwitchVariant.Eclipse -> -2f; ArcThemeSwitchVariant.Split -> 1f; else -> 0f }, nudgeSpec)
    val nudgeY by animateFloatAsState(if (dark && variant == ArcThemeSwitchVariant.Rise) -2f else 0f, nudgeSpec)
    ArcButtonCore(
        state = Unit, onClick = { onThemeChange(!dark, variant) },
        modifier = modifier.semantics {
            contentDescription = label ?: "Switch to ${if (dark) "light" else "dark"} mode"
            stateDescription = if (dark) "On" else "Off"
        },
        variant = ArcButtonVariant.Secondary, size = ArcButtonSize.Sm, enabled = true, loading = false,
        isIconOnly = { iconOnly }, interactionSource = null,
        hoverBorder = if (iconOnly) null else c.borderStrong,
        hoverShadow = !iconOnly,
        radius = if (iconOnly) 12.dp else arc.compose.theme.ArcRadius.control,
        square = if (iconOnly) 38.dp else null,
    ) {
        Box(
            Modifier.size(20.dp).graphicsLayer {
                scaleX = nudgeScale; scaleY = nudgeScale
                translationX = nudgeX.dp.toPx(); translationY = nudgeY.dp.toPx()
            },
            contentAlignment = Alignment.Center,
        ) {
            PopSwap(dark, alignment = Alignment.Center) { isDark ->
                val angle = if (isDark) -30f else 30f
                val m = if (reduced) presence(
                    MotionFrame(alpha = 0f), MotionFrame(alpha = 0f),
                    MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)),
                ) else presence(
                    MotionFrame(alpha = 0f, scale = .7f, rotate = angle, blur = ArcMotion.Blur.subtle.dp),
                    MotionFrame(alpha = 0f, scale = .7f, rotate = angle, blur = ArcMotion.Blur.subtle.dp),
                    MotionSpecs(ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.enter), ArcMotion.Spring.snappy.spec(), ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.enter)),
                    MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.standard)),
                )
                Box(m.size(18.dp), contentAlignment = Alignment.Center) {
                    ArcIconView(if (isDark) ArcIcon.Moon else ArcIcon.Sun, size = 16.dp, strokeWidth = 1.75f)
                }
            }
        }
        if (!iconOnly) ArcText("Switch theme", maxLines = 1)
    }
}
