package arc.compose.overlay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import arc.compose.motion.ArcMotion
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** An anchor for floating panels: put [modifier] on the trigger. */
class AnchorState {
    var coordinates: LayoutCoordinates? by mutableStateOf(null)
    val modifier: Modifier = Modifier.onGloballyPositioned { coordinates = it }
}

@Composable
fun rememberAnchor() = remember { AnchorState() }

/**
 * CSS-transition presence for a floating panel: values animate from wherever they are, so closing mid-open or reopening
 * mid-close reverses smoothly. [from] is where an opening panel starts; [to] is where a closing panel ends.
 */
class FloatingMotion {
    val alpha = Animatable(0f)
    val x = Animatable(0f)
    val y = Animatable(0f)
    val scale = Animatable(1f)
    var mounted by mutableStateOf(false)
}

class FloatingFrame(val alpha: Float, val x: Float, val y: Float, val scale: Float)

@Composable
fun rememberFloatingMotion(
    open: Boolean,
    from: FloatingFrame,
    to: FloatingFrame,
    openAlpha: AnimationSpec<Float>,
    openTransform: AnimationSpec<Float>,
    close: AnimationSpec<Float>,
    reduced: Boolean,
): FloatingMotion {
    val m = remember { FloatingMotion() }
    LaunchedEffect(open, reduced) {
        if (open) {
            if (!m.mounted) {
                // @starting-style: the first frame of an opening panel.
                m.alpha.snapTo(0f); m.x.snapTo(if (reduced) 0f else from.x); m.y.snapTo(if (reduced) 0f else from.y); m.scale.snapTo(if (reduced) 1f else from.scale)
                m.mounted = true
            }
            coroutineScope {
                launch { m.alpha.animateTo(1f, if (reduced) ArcMotion.tween(ArcMotion.Duration.instant) else openAlpha) }
                if (!reduced) {
                    launch { m.x.animateTo(0f, openTransform) }; launch { m.y.animateTo(0f, openTransform) }; launch { m.scale.animateTo(1f, openTransform) }
                }
            }
        } else if (m.mounted) {
            coroutineScope {
                launch { m.alpha.animateTo(0f, if (reduced) ArcMotion.tween(ArcMotion.Duration.instant) else close) }
                if (!reduced) { launch { m.x.animateTo(to.x, close) }; launch { m.y.animateTo(to.y, close) }; launch { m.scale.animateTo(to.scale, close) } }
            }
            m.mounted = false
        }
    }
    return m
}

/**
 * A panel positioned against [anchor] in the overlay host with Radix's placement rules. [content] gets the side it
 * landed on (after a flip), so its motion can start toward the trigger.
 */
@Composable
fun FloatingPanel(
    anchor: AnchorState,
    side: ArcSide,
    align: ArcAlign,
    sideOffset: Dp,
    collisionPadding: Dp,
    z: Float = 80f,
    content: @Composable (placedSide: ArcSide, origin: TransformOrigin) -> Unit,
) {
    val host = LocalOverlayHost.current
    val density = LocalDensity.current
    var side2 by remember { mutableStateOf(side) }
    var origin by remember { mutableStateOf(TransformOrigin.Center) }
    Portal(z) {
        Box(Modifier.layout { m, c ->
            val p = m.measure(c.copy(minWidth = 0, minHeight = 0))
            val anchorRect = host?.boundsOf(anchor.coordinates) ?: Rect.Zero
            val placed = place(anchorRect, IntSize(p.width, p.height), IntSize(c.maxWidth, c.maxHeight), side, align,
                with(density) { sideOffset.roundToPx() }, with(density) { collisionPadding.roundToPx() })
            side2 = placed.side; origin = placed.origin
            layout(c.maxWidth, c.maxHeight) { p.place(placed.offset) }
        }) { content(side2, origin) }
    }
}

/** Port of registry/components/popover: a raised panel that starts 5dp toward its trigger and settles on the CSS spring; it leaves faster. */
@Composable
fun ArcPopover(
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    anchor: AnchorState,
    modifier: Modifier = Modifier,
    side: ArcSide = ArcSide.Bottom,
    align: ArcAlign = ArcAlign.Start,
    sideOffset: Dp = 6.dp,
    collisionPadding: Dp = 10.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    var placedSide by remember { mutableStateOf(side) }
    val d = with(density) { 5.dp.toPx() }
    val (fx, fy) = when (placedSide) { ArcSide.Bottom -> 0f to -d; ArcSide.Top -> 0f to d; ArcSide.Left -> d to 0f; ArcSide.Right -> -d to 0f }
    val motion = rememberFloatingMotion(
        open, FloatingFrame(0f, fx, fy, .97f), FloatingFrame(0f, fx * .5f, fy * .5f, .98f),
        ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.enter), tween(ArcMotion.Duration.spring, easing = ArcMotion.Ease.spring),
        ArcMotion.tween(ArcMotion.Duration.fast), reduced,
    )
    if (!motion.mounted && !open) return
    val host = LocalOverlayHost.current
    var panel by remember { mutableStateOf<LayoutCoordinates?>(null) }
    if (open) DismissOnOutsidePress({ listOfNotNull(host?.boundsOf(panel), host?.boundsOf(anchor.coordinates)) }) { onOpenChange(false) }
    val shape = RoundedCornerShape(ArcRadius.panel)
    FloatingPanel(anchor, side, align, sideOffset, collisionPadding) { s, origin ->
        placedSide = s
        Column(
            modifier.onGloballyPositioned { panel = it }
                .graphicsLayer { alpha = motion.alpha.value; translationX = motion.x.value; translationY = motion.y.value; scaleX = motion.scale.value; scaleY = motion.scale.value; transformOrigin = origin }
                .widthIn(min = 192.dp, max = 352.dp)
                .boxShadow(ArcTheme.shadows.floating, shape).background(c.surfaceRaised, shape).border(1.dp, c.border, shape)
                .padding(16.dp + 1.dp),
            content = content,
        )
    }
}
