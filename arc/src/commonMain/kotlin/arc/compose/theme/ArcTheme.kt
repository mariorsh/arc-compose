package arc.compose.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import arc.compose.motion.LocalArcReducedMotion
import arc.compose.motion.systemPrefersReducedMotion
import arc.compose.resources.Res
import arc.compose.resources.geist_400
import arc.compose.resources.geist_500
import arc.compose.resources.geist_600
import arc.compose.resources.inter_variable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.Font

/** `--space-*`, `--radius-*` and `--control-height-*` (1rem = 16dp). */
object ArcSpace {
    val s1 = 4.dp; val s2 = 8.dp; val s3 = 12.dp; val s4 = 16.dp; val s5 = 20.dp; val s6 = 24.dp
    val s8 = 32.dp; val s10 = 40.dp; val s12 = 48.dp; val s16 = 64.dp; val s20 = 80.dp; val s24 = 96.dp
}

object ArcRadius {
    val control = 18.dp; val panel = 26.dp; val surface = 34.dp
    val pill = RoundedCornerShape(percent = 50)
}

object ArcControlHeight { val sm = 36.dp; val md = 44.dp; val lg = 50.dp }

/** `--text-*` sizes. */
object ArcTextSize {
    val xs = 12.sp; val sm = 14.sp; val base = 16.sp; val lg = 18.sp; val xl = 22.sp
    val xxl = 28.sp; val xxxl = 36.sp; val x4l = 52.sp; val x5l = 72.sp
}

/**
 * Geist for display text and Inter for body text. Inter is the variable font with `font-optical-sizing: auto`, as on the
 * web: every size gets its own optical size (opsz, 14–32) and an exact weight, so digits and letters keep the browser's
 * proportions at 12px and at 28px alike.
 */
@Immutable
class ArcFonts(val display: FontFamily, private val bodyByOpsz: Map<Int, FontFamily>) {
    /** Inter at the optical size the browser picks for [size]. */
    fun bodyFamily(size: TextUnit): FontFamily = bodyByOpsz[size.value.roundToInt().coerceIn(14, 32)] ?: bodyByOpsz.getValue(14)

    /** Body text as the web root sets it: Inter, tracking -.01em, line-height 1.4 with CSS half-leading. */
    fun body(size: TextUnit = ArcTextSize.base, weight: FontWeight = FontWeight.Normal) = TextStyle(
        fontFamily = bodyFamily(size), fontSize = size, fontWeight = weight, letterSpacing = (-.01).em, lineHeight = 1.4.em,
        lineHeightStyle = CssLineHeight, textMotion = BrowserTextMotion,
    )
    /** Text inside a `<button>`: the browser's UA stylesheet resets letter-spacing to normal there, so Arc's buttons,
     *  switches and segments do not inherit the body's -.01em tracking. */
    fun control(size: TextUnit = ArcTextSize.sm, weight: FontWeight = FontWeight.Medium) = body(size, weight).copy(letterSpacing = 0.em)
    /** Display text: Geist, tracking -.03em, line-height 1.1. */
    fun display(size: TextUnit, weight: FontWeight = FontWeight.SemiBold) = TextStyle(
        fontFamily = display, fontSize = size, fontWeight = weight, letterSpacing = (-.03).em, lineHeight = 1.1.em,
        lineHeightStyle = CssLineHeight, textMotion = BrowserTextMotion,
    )
}

/**
 * Browsers lay glyphs out at fractional positions with unhinted advances. Android's default (TextMotion.Static) rounds
 * advances to whole pixels, which makes Inter about 1% narrower there; Animated uses linear metrics and subpixel
 * positioning, like the browser. Skia on desktop and iOS already does this, so it changes nothing there.
 */
val BrowserTextMotion = androidx.compose.ui.text.style.TextMotion.Animated

/** CSS puts half the leading above and half below the line box, and never trims it. */
val CssLineHeight = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

@OptIn(ExperimentalTextApi::class)
@Composable
fun rememberArcFonts(): ArcFonts {
    val display = FontFamily(Font(Res.font.geist_400, FontWeight.Normal), Font(Res.font.geist_500, FontWeight.Medium), Font(Res.font.geist_600, FontWeight.SemiBold))
    val weights = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold)
    val byOpsz = (14..32).associateWith { opsz ->
        FontFamily(weights.map { w ->
            Font(Res.font.inter_variable, w, FontStyle.Normal, FontVariation.Settings(FontVariation.weight(w.weight), FontVariation.Setting("opsz", opsz.toFloat())))
        })
    }
    return remember(display, byOpsz) { ArcFonts(display, byOpsz) }
}

private val LocalArcColors = staticCompositionLocalOf { arcLightColors() }
private val LocalArcShadows = staticCompositionLocalOf { ArcLightShadows }
private val LocalArcFonts = staticCompositionLocalOf { ArcFonts(FontFamily.Default, mapOf(14 to FontFamily.Default)) }

object ArcTheme {
    val colors: ArcColors @Composable @ReadOnlyComposable get() = LocalArcColors.current
    val shadows: ArcShadows @Composable @ReadOnlyComposable get() = LocalArcShadows.current
    val fonts: ArcFonts @Composable @ReadOnlyComposable get() = LocalArcFonts.current
    val reducedMotion: Boolean @Composable @ReadOnlyComposable get() = LocalArcReducedMotion.current
}

@Composable
fun ArcTheme(
    dark: Boolean = false,
    accent: ArcAccent = ArcAccent.Neutral,
    reducedMotion: Boolean = systemPrefersReducedMotion(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalArcColors provides if (dark) arcDarkColors(accent) else arcLightColors(accent),
        LocalArcShadows provides if (dark) ArcDarkShadows else ArcLightShadows,
        LocalArcFonts provides rememberArcFonts(),
        LocalArcReducedMotion provides reducedMotion,
    ) { arc.compose.overlay.OverlayHostProvider(content) }
}

internal val Dp.half: Dp get() = this / 2
