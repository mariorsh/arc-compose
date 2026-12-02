package arc.compose.color

import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * CSS Color 4 colour math, so tokens can be written exactly as the web source writes them.
 * `oklch(33% 0 0)` becomes `oklch(.33f, 0f, 0f)`; `color-mix(in oklab, a 10%, b)` becomes `mixOklab(a, b, .1f)`.
 */
fun oklch(l: Float, c: Float, h: Float, alpha: Float = 1f): Color {
    val hr = h * PI.toFloat() / 180f
    return oklab(l, c * cos(hr), c * sin(hr), alpha)
}

fun oklab(l: Float, a: Float, b: Float, alpha: Float = 1f): Color {
    val l_ = l + 0.3963377774f * a + 0.2158037573f * b
    val m_ = l - 0.1055613458f * a - 0.0638541728f * b
    val s_ = l - 0.0894841775f * a - 1.2914855480f * b
    val ll = l_ * l_ * l_
    val mm = m_ * m_ * m_
    val ss = s_ * s_ * s_
    val r = 4.0767416621f * ll - 3.3077115913f * mm + 0.2309699292f * ss
    val g = -1.2684380046f * ll + 2.6097574011f * mm - 0.3413193965f * ss
    val bl = -0.0041960863f * ll - 0.7034186147f * mm + 1.7076147010f * ss
    return Color(encode(r), encode(g), encode(bl), alpha.coerceIn(0f, 1f))
}

/** Hex as CSS writes it: `#7747ff`. */
fun hex(value: String, alpha: Float = 1f): Color {
    val v = value.removePrefix("#").toLong(16)
    return Color(((v shr 16) and 0xff).toInt(), ((v shr 8) and 0xff).toInt(), (v and 0xff).toInt(), (alpha * 255f + .5f).toInt())
}

/** `color-mix(in oklab, a <amountA>, b)`, with premultiplied alpha like the browser, so mixing with transparent only fades. */
fun mixOklab(a: Color, b: Color, amountA: Float): Color {
    val la = toOklab(a)
    val lb = toOklab(b)
    val t = amountA.coerceIn(0f, 1f)
    val alpha = a.alpha * t + b.alpha * (1 - t)
    if (alpha <= 0f) return Color.Transparent
    fun ch(i: Int) = (la[i] * a.alpha * t + lb[i] * b.alpha * (1 - t)) / alpha
    return oklab(ch(0), ch(1), ch(2), alpha)
}

/** `oklch(... / alpha)` on an existing colour. */
fun Color.withAlpha(alpha: Float): Color = copy(alpha = alpha)

internal fun toOklab(color: Color): FloatArray {
    val r = decode(color.red)
    val g = decode(color.green)
    val b = decode(color.blue)
    val l = cbrt(0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b)
    val m = cbrt(0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b)
    val s = cbrt(0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b)
    return floatArrayOf(
        0.2104542553f * l + 0.7936177850f * m - 0.0040720468f * s,
        1.9779984951f * l - 2.4285922050f * m + 0.4505937099f * s,
        0.0259040371f * l + 0.7827717662f * m - 0.8086757660f * s,
    )
}

private fun encode(linear: Float): Float {
    val c = linear.coerceIn(0f, 1f)
    return if (c <= 0.0031308f) 12.92f * c else 1.055f * c.toDouble().pow(1 / 2.4).toFloat() - 0.055f
}

private fun decode(srgb: Float): Float =
    if (srgb <= 0.04045f) srgb / 12.92f else ((srgb + 0.055f) / 1.055f).toDouble().pow(2.4).toFloat()
