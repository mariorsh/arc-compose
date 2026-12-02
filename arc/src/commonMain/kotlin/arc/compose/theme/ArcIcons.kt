package arc.compose.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** A few Lucide glyphs (ISC licence) drawn the way lucide-react draws them: 24 grid, stroke 2, round caps and joins. */
enum class ArcIcon(internal val build: Path.() -> Unit) {
    Check({ moveTo(20f, 6f); lineTo(9f, 17f); lineTo(4f, 12f) }),
    Plus({ moveTo(5f, 12f); lineTo(19f, 12f); moveTo(12f, 5f); lineTo(12f, 19f) }),
    ArrowRight({ moveTo(5f, 12f); lineTo(19f, 12f); moveTo(12f, 5f); lineTo(19f, 12f); lineTo(12f, 19f) }),
    Copy({
        // rect x=8 y=8 w=14 h=14 rx=2 and the back sheet path
        moveTo(10f, 8f); lineTo(20f, 8f); quadraticTo(22f, 8f, 22f, 10f); lineTo(22f, 20f); quadraticTo(22f, 22f, 20f, 22f)
        lineTo(10f, 22f); quadraticTo(8f, 22f, 8f, 20f); lineTo(8f, 10f); quadraticTo(8f, 8f, 10f, 8f); close()
        moveTo(4f, 16f); cubicTo(2.9f, 16f, 2f, 15.1f, 2f, 14f); lineTo(2f, 4f); cubicTo(2f, 2.9f, 2.9f, 2f, 4f, 2f)
        lineTo(14f, 2f); cubicTo(15.1f, 2f, 16f, 2.9f, 16f, 4f)
    }),
}

@Composable
fun ArcIconView(icon: ArcIcon, modifier: Modifier = Modifier, size: Dp = 16.dp, color: Color = Color.Unspecified, strokeWidth: Float = 2f) {
    val tint = if (color.isSpecified) color else LocalArcContentColor.current.takeIf { it.isSpecified } ?: ArcTheme.colors.foreground
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension / 24f
        scale(s, s, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            drawPath(Path().apply(icon.build), tint, style = Stroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
