package arc.compose.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import arc.compose.motion.ArcMotion
import arc.compose.motion.ArcSpring
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow
import kotlin.time.TimeMark
import kotlin.time.TimeSource

private val TrackWidth = 42.dp
private val TrackHeight = 24.dp
private val TrackPadding = 3.dp
private val ThumbSize = 18.dp
/** Track inner width (42 − 6 padding) minus the 18dp thumb. */
private val Travel = 18.dp
/** How far the thumb widens toward the other side while pressed. */
private val Stretch = 5.dp
/** Critically damped: the thumb lands on its end without overshooting the state it reports. */
private val Glide = ArcSpring.visual(.3f)

/**
 * Port of registry/components/switch. The thumb travels on a critically damped spring, stretches toward the other side
 * while held, and gives a brief 1 → 1.16 → 1 squash when the value changes without a press.
 */
@Composable
fun ArcSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    label: String? = null,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
) {
    val colors = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val hovered by source.collectIsHoveredAsState()

    // A press already stretched the thumb, so its release should not add a second stretch on top.
    val lastToggleByPress = remember { arrayOfNulls<TimeMark>(1) }
    val scaleX = remember { Animatable(1f) }
    val shown = remember { booleanArrayOf(checked) }
    LaunchedEffect(checked, reduced) {
        if (shown[0] == checked) return@LaunchedEffect
        shown[0] = checked
        val fromPress = lastToggleByPress[0]?.let { it.elapsedNow().inWholeMilliseconds < 250 } ?: false
        if (reduced || fromPress) return@LaunchedEffect
        scaleX.snapTo(1f)
        scaleX.animateTo(1f, keyframes {
            durationMillis = 340
            1f at 0 using ArcMotion.Ease.motionEaseOut
            1.16f at 136 using ArcMotion.Ease.motionEaseInOut
        })
    }

    val extra = if (pressed && !reduced && enabled) Stretch else 0.dp
    val thumbWidth by animateDpAsState(ThumbSize + extra, if (reduced) snap() else ArcMotion.Spring.snappy.spec(.01.dp))
    val thumbX by animateDpAsState(if (checked) Travel - extra else 0.dp, if (reduced) snap() else Glide.spec(.01.dp))
    val trackColor by animateColorAsState(
        if (hovered && !checked && enabled) colors.controlTrackHover else colors.controlTrack,
        if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast),
    )
    val onAlpha by animateFloatAsState(if (checked) 1f else 0f, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.standard))
    val thumbColor by animateColorAsState(
        if (checked) colors.controlThumbOn else colors.controlThumb,
        if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.standard),
    )
    val shadow = ArcTheme.shadows.controlThumb

    Row(
        modifier
            .alpha(if (enabled) 1f else .5f)
            .defaultMinSize(minHeight = 44.dp)
            .hoverable(source, enabled)
            .toggleable(
                value = checked,
                enabled = enabled && onCheckedChange != null,
                role = Role.Switch,
                interactionSource = source,
                indication = null,
            ) { next ->
                lastToggleByPress[0] = TimeSource.Monotonic.markNow()
                onCheckedChange?.invoke(next)
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ArcSpace.s3),
    ) {
        Box(Modifier.size(TrackWidth, TrackHeight).background(trackColor, ArcRadius.pill)) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = onAlpha }.background(colors.controlOn, ArcRadius.pill))
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = TrackPadding + thumbX)
                    .width(thumbWidth)
                    .height(ThumbSize)
                    .graphicsLayer { this.scaleX = scaleX.value }
                    .boxShadow(shadow, ArcRadius.pill)
                    .background(thumbColor, ArcRadius.pill),
            )
        }
        if (label != null) ArcText(label, style = ArcTheme.fonts.control(ArcTextSize.sm, androidx.compose.ui.text.font.FontWeight.Normal), color = colors.foreground)
    }
}
