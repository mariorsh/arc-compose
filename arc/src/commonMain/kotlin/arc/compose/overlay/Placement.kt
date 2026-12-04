package arc.compose.overlay

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

enum class ArcSide { Top, Bottom, Left, Right }
enum class ArcAlign { Start, Center, End }

/** Where a floating panel lands and which side it ended on (after a flip), as Radix/Floating UI computes it. */
class Placement(val offset: IntOffset, val side: ArcSide, val origin: TransformOrigin)

/**
 * Radix's placement: [side] of the anchor with [sideOffset], aligned [align], flipped to the other side when it does not fit,
 * then shifted to stay [collisionPadding] inside the viewport. The transform origin points back at the anchor.
 */
fun place(anchor: Rect, panel: IntSize, viewport: IntSize, side: ArcSide, align: ArcAlign, sideOffset: Int, collisionPadding: Int): Placement {
    fun fits(s: ArcSide) = when (s) {
        ArcSide.Bottom -> anchor.bottom + sideOffset + panel.height <= viewport.height - collisionPadding
        ArcSide.Top -> anchor.top - sideOffset - panel.height >= collisionPadding
        ArcSide.Right -> anchor.right + sideOffset + panel.width <= viewport.width - collisionPadding
        ArcSide.Left -> anchor.left - sideOffset - panel.width >= collisionPadding
    }
    val opposite = mapOf(ArcSide.Top to ArcSide.Bottom, ArcSide.Bottom to ArcSide.Top, ArcSide.Left to ArcSide.Right, ArcSide.Right to ArcSide.Left)
    // How far a side spills past the padded viewport; Floating UI's bestFit takes the smaller spill when neither side fits.
    fun overflow(s: ArcSide) = when (s) {
        ArcSide.Bottom -> anchor.bottom + sideOffset + panel.height - (viewport.height - collisionPadding)
        ArcSide.Top -> collisionPadding - (anchor.top - sideOffset - panel.height)
        ArcSide.Right -> anchor.right + sideOffset + panel.width - (viewport.width - collisionPadding)
        ArcSide.Left -> collisionPadding - (anchor.left - sideOffset - panel.width)
    }.coerceAtLeast(0f)
    val other = opposite.getValue(side)
    val s = when {
        fits(side) -> side
        fits(other) -> other
        overflow(other) < overflow(side) -> other
        else -> side
    }
    val vertical = s == ArcSide.Top || s == ArcSide.Bottom
    var x: Float; var y: Float
    if (vertical) {
        y = if (s == ArcSide.Bottom) anchor.bottom + sideOffset else anchor.top - sideOffset - panel.height
        x = when (align) { ArcAlign.Start -> anchor.left; ArcAlign.Center -> anchor.center.x - panel.width / 2f; ArcAlign.End -> anchor.right - panel.width }
        x = x.coerceIn(collisionPadding.toFloat(), (viewport.width - collisionPadding - panel.width).toFloat().coerceAtLeast(collisionPadding.toFloat()))
    } else {
        x = if (s == ArcSide.Right) anchor.right + sideOffset else anchor.left - sideOffset - panel.width
        y = when (align) { ArcAlign.Start -> anchor.top; ArcAlign.Center -> anchor.center.y - panel.height / 2f; ArcAlign.End -> anchor.bottom - panel.height }
        y = y.coerceIn(collisionPadding.toFloat(), (viewport.height - collisionPadding - panel.height).toFloat().coerceAtLeast(collisionPadding.toFloat()))
    }
    // --radix-*-content-transform-origin: the anchor's point on the panel edge facing it.
    val ox = if (vertical) ((anchor.center.x - x) / panel.width).coerceIn(0f, 1f) else if (s == ArcSide.Right) 0f else 1f
    val oy = if (vertical) (if (s == ArcSide.Bottom) 0f else 1f) else ((anchor.center.y - y) / panel.height).coerceIn(0f, 1f)
    val originX = if (vertical) when (align) { ArcAlign.Start -> 0f; ArcAlign.Center -> .5f; ArcAlign.End -> 1f }.let { if (panel.width > 0) ((anchor.left + anchor.width * when (align) { ArcAlign.Start -> 0f; ArcAlign.Center -> .5f; ArcAlign.End -> 1f } - x) / panel.width).coerceIn(0f, 1f) else it } else ox
    return Placement(IntOffset(x.toInt(), y.toInt()), s, TransformOrigin(originX, oy))
}
