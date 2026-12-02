package arc.compose.motion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** CSS `mask-image` with a gradient: draws the content, then keeps it only where [brush] is opaque. */
fun Modifier.gradientMask(brush: (width: Float, height: Float) -> Brush): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent { drawContent(); drawRect(brush(size.width, size.height), blendMode = BlendMode.DstIn) }

/**
 * Padding with matching negative margins, as Arc uses to give masks and blur room without changing layout: the element
 * draws into a larger box but reports its original size.
 */
fun Modifier.bleed(start: Dp = 0.dp, top: Dp = 0.dp, end: Dp = 0.dp, bottom: Dp = 0.dp): Modifier = layout { m, c ->
    val s = start.roundToPx(); val t = top.roundToPx(); val e = end.roundToPx(); val b = bottom.roundToPx()
    val p = m.measure(c.copy(maxWidth = if (c.hasBoundedWidth) c.maxWidth + s + e else c.maxWidth, minWidth = 0, minHeight = 0))
    layout((p.width - s - e).coerceAtLeast(0), (p.height - t - b).coerceAtLeast(0)) { p.place(-s, -t) }
}

/** Motion's `useInView(ref, { once, amount })`: true once at least [amount] of the element is inside the window. */
@Composable
fun Modifier.inView(once: Boolean = true, amount: Float = .45f, onChange: (Boolean) -> Unit): Modifier {
    val window = LocalWindowInfo.current
    var seen by remember { mutableStateOf(false) }
    return onGloballyPositioned { coords ->
        val b = coords.boundsInWindow()
        val full = coords.size.height.toFloat().coerceAtLeast(1f)
        val win = Rect(0f, 0f, window.containerSize.width.toFloat(), window.containerSize.height.toFloat())
        val visible = (minOf(b.bottom, win.bottom) - maxOf(b.top, win.top)).coerceAtLeast(0f) / full >= amount && b.width > 0f
        if (visible && !seen) { seen = true; onChange(true) }
        else if (!visible && seen && !once) { seen = false; onChange(false) }
    }
}

internal fun Float.px() = roundToInt()
