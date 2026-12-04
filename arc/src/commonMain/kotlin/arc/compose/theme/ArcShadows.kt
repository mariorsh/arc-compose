package arc.compose.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import arc.compose.color.oklch

/** One CSS box-shadow layer: `x y blur spread color`. */
@Immutable
data class ShadowLayer(val y: Dp, val blur: Dp, val color: Color, val spread: Dp = 0.dp, val x: Dp = 0.dp)

/** A full CSS box-shadow list. Layers paint in CSS order: the first one listed is on top. */
@Immutable
data class ArcShadow(val layers: List<ShadowLayer>) {
    fun scaled(alpha: Float) = ArcShadow(layers.map { it.copy(color = it.color.copy(alpha = it.color.alpha * alpha)) })
    companion object { val None = ArcShadow(emptyList()) }
}

@Immutable
data class ArcShadows(val resting: ArcShadow, val raised: ArcShadow, val floating: ArcShadow, val controlThumb: ArcShadow)

private fun black(a: Float) = oklch(0f, 0f, 0f, a)

val ArcLightShadows = ArcShadows(
    resting = ArcShadow(listOf(ShadowLayer(1.dp, 2.dp, black(.035f)))),
    raised = ArcShadow(listOf(ShadowLayer(6.dp, 18.dp, black(.065f)), ShadowLayer(1.dp, 3.dp, black(.035f)))),
    floating = ArcShadow(listOf(ShadowLayer(20.dp, 48.dp, black(.105f)), ShadowLayer(3.dp, 10.dp, black(.045f)))),
    controlThumb = ArcShadow(listOf(ShadowLayer(0.dp, 0.dp, black(.07f), spread = .5.dp), ShadowLayer(1.dp, 2.dp, black(.14f)), ShadowLayer(2.dp, 6.dp, black(.06f)))),
)

val ArcDarkShadows = ArcShadows(
    resting = ArcShadow(listOf(ShadowLayer(1.dp, 2.dp, black(.18f)))),
    raised = ArcShadow(listOf(ShadowLayer(8.dp, 22.dp, black(.22f)))),
    floating = ArcShadow(listOf(ShadowLayer(22.dp, 55.dp, black(.34f)))),
    controlThumb = ArcShadow(listOf(ShadowLayer(0.dp, 0.dp, black(.3f), spread = .5.dp), ShadowLayer(1.dp, 2.dp, black(.35f)), ShadowLayer(2.dp, 6.dp, black(.2f)))),
)

/** Paints a CSS box-shadow list behind the element. */
fun Modifier.boxShadow(shadow: ArcShadow, shape: Shape): Modifier =
    shadow.layers.asReversed().fold(this) { m, l ->
        if (l.color.alpha <= 0f) m
        else m.dropShadow(shape, Shadow(radius = l.blur, color = l.color, spread = l.spread, offset = DpOffset(l.x, l.y)))
    }

/** CSS box-shadow interpolation: the shorter list is padded with transparent zero layers, then each layer lerps. */
fun lerpShadow(a: ArcShadow, b: ArcShadow, t: Float): ArcShadow {
    if (t <= 0f) return a
    if (t >= 1f) return b
    val n = maxOf(a.layers.size, b.layers.size)
    val zero = ShadowLayer(0.dp, 0.dp, Color.Transparent)
    fun l(x: Dp, y: Dp) = x + (y - x) * t
    return ArcShadow(List(n) { i ->
        val p = a.layers.getOrElse(i) { zero.copy(color = b.layers[i].color.copy(alpha = 0f)) }
        val q = b.layers.getOrElse(i) { zero.copy(color = a.layers[i].color.copy(alpha = 0f)) }
        ShadowLayer(l(p.y, q.y), l(p.blur, q.blur), androidx.compose.ui.graphics.lerp(p.color, q.color, t), l(p.spread, q.spread), l(p.x, q.x))
    })
}
