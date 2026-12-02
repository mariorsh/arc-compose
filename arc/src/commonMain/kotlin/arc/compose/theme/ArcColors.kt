package arc.compose.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import arc.compose.color.hex
import arc.compose.color.mixOklab
import arc.compose.color.oklch

/** The accent presets of foundation.css (`data-accent`). */
enum class ArcAccent { Neutral, Violet, Blue, Green, Amber, Orange, Coral, Rose }

/** Every colour token of registry/foundation.css. Names follow the CSS custom properties. */
@Immutable
data class ArcColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val surfaceMuted: Color,
    val foreground: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val border: Color,
    val borderSubtle: Color,
    val borderStrong: Color,
    val accent: Color,
    val accentStrong: Color,
    val accentSubtle: Color,
    val accentForeground: Color,
    val controlOn: Color,
    val controlGlyph: Color,
    val controlTrack: Color,
    val controlTrackHover: Color,
    val controlThumb: Color,
    val controlThumbOn: Color,
    val controlFill: Color,
    val toneTeal: Color,
    val toneSky: Color,
    val toneOrchid: Color,
    val toneViolet: Color,
    val toneRose: Color,
    val toneAmber: Color,
    val toneGreen: Color,
    val gradientFrom: Color,
    val gradientTo: Color,
    val gradientForeground: Color,
) {
    val success get() = toneGreen
    val warning get() = toneAmber
    val danger get() = toneRose
    val info get() = toneSky
    /** `--control-on-subtle`: color-mix(in oklab, var(--control-on) 10%, transparent). */
    val controlOnSubtle get() = mixOklab(controlOn, Color.Transparent, .1f)
    /** `--focus-outline` default: color-mix(in oklab, var(--accent-strong) 72%, transparent). */
    val focusOutline get() = mixOklab(accentStrong, Color.Transparent, .72f)
}

private fun n(l: Float) = oklch(l, 0f, 0f)

fun arcLightColors(accent: ArcAccent = ArcAccent.Neutral): ArcColors {
    val neutral0 = n(1f)
    val (a, aStrong, aSubtle, aFg) = when (accent) {
        ArcAccent.Neutral -> listOf(n(.33f), n(.24f), oklch(.33f, 0f, 0f, .1f), neutral0)
        ArcAccent.Violet -> listOf(hex("#7747ff"), hex("#5528ce"), Color(119, 71, 255).copy(alpha = .13f), neutral0)
        ArcAccent.Blue -> listOf(hex("#0562ef"), hex("#074db7"), Color(5, 98, 239).copy(alpha = .12f), neutral0)
        ArcAccent.Green -> listOf(hex("#0db879"), hex("#087c54"), Color(13, 184, 121).copy(alpha = .13f), hex("#102016"))
        ArcAccent.Amber -> listOf(hex("#f3ad20"), hex("#9c6300"), Color(243, 173, 32).copy(alpha = .16f), hex("#20190d"))
        ArcAccent.Orange -> listOf(hex("#f48120"), hex("#aa4700"), Color(244, 129, 32).copy(alpha = .13f), hex("#17130f"))
        ArcAccent.Coral -> listOf(hex("#f15f55"), hex("#b92c27"), Color(241, 95, 85).copy(alpha = .14f), hex("#21110f"))
        ArcAccent.Rose -> listOf(hex("#ed4e9d"), hex("#ae2570"), Color(237, 78, 157).copy(alpha = .14f), hex("#250f1b"))
    }
    val (on, thumbOn, glyph) = when (accent) {
        ArcAccent.Neutral -> Triple(n(.23f), n(1f), n(1f))
        ArcAccent.Violet -> Triple(hex("#7747ff"), Color.White, Color.White)
        ArcAccent.Blue -> Triple(hex("#0562ef"), Color.White, Color.White)
        ArcAccent.Green -> Triple(hex("#10a870"), Color.White, Color.White)
        ArcAccent.Amber -> Triple(hex("#eda11a"), Color.White, hex("#2a1c03"))
        ArcAccent.Orange -> Triple(hex("#f07818"), Color.White, Color.White)
        ArcAccent.Coral -> Triple(hex("#ec564b"), Color.White, Color.White)
        ArcAccent.Rose -> Triple(hex("#e64494"), Color.White, Color.White)
    }
    return ArcColors(
        isDark = false,
        background = neutral0, surface = neutral0, surfaceRaised = neutral0, surfaceMuted = n(.978f),
        foreground = n(.15f), textSecondary = n(.46f), textMuted = n(.59f),
        border = n(.935f), borderSubtle = n(.965f), borderStrong = n(.82f),
        accent = a, accentStrong = aStrong, accentSubtle = aSubtle, accentForeground = aFg,
        controlOn = on, controlGlyph = glyph, controlTrack = n(.895f), controlTrackHover = n(.86f),
        controlThumb = n(1f), controlThumbOn = thumbOn, controlFill = on,
        toneTeal = oklch(.50f, .095f, 182f), toneSky = oklch(.51f, .11f, 240f), toneOrchid = oklch(.52f, .17f, 322f),
        toneViolet = oklch(.51f, .16f, 290f), toneRose = oklch(.53f, .18f, 10f), toneAmber = oklch(.55f, .12f, 68f),
        toneGreen = oklch(.50f, .12f, 162f),
        gradientFrom = oklch(.90f, .045f, 300f), gradientTo = oklch(.92f, .045f, 65f), gradientForeground = oklch(.22f, .01f, 300f),
    )
}

fun arcDarkColors(accent: ArcAccent = ArcAccent.Neutral): ArcColors {
    val background = n(.19f)
    val (a, aStrong, aSubtle) = when (accent) {
        ArcAccent.Neutral -> Triple(n(.80f), n(.91f), oklch(.80f, 0f, 0f, .13f))
        ArcAccent.Violet -> Triple(hex("#a78bff"), hex("#c7b7ff"), Color(119, 71, 255).copy(alpha = .22f))
        ArcAccent.Blue -> Triple(hex("#6ba3ff"), hex("#a4c7ff"), Color(5, 98, 239).copy(alpha = .22f))
        ArcAccent.Green -> Triple(hex("#53dca6"), hex("#93efd0"), Color(13, 184, 121).copy(alpha = .2f))
        ArcAccent.Amber -> Triple(hex("#ffcb62"), hex("#ffe0a1"), Color(243, 173, 32).copy(alpha = .2f))
        ArcAccent.Orange -> Triple(hex("#ffad5e"), hex("#ffd0a0"), Color(244, 129, 32).copy(alpha = .2f))
        ArcAccent.Coral -> Triple(hex("#ff9386"), hex("#ffc1ba"), Color(241, 95, 85).copy(alpha = .2f))
        ArcAccent.Rose -> Triple(hex("#ff8bc5"), hex("#ffc0df"), Color(237, 78, 157).copy(alpha = .2f))
    }
    // The dark theme keeps the light accent foreground except where the dark block overrides it (orange).
    val aFg = when (accent) {
        ArcAccent.Neutral, ArcAccent.Violet, ArcAccent.Blue -> background
        ArcAccent.Green -> hex("#102016")
        ArcAccent.Amber -> hex("#20190d")
        ArcAccent.Orange -> hex("#17130f")
        ArcAccent.Coral -> hex("#21110f")
        ArcAccent.Rose -> hex("#250f1b")
    }
    data class Control(val on: Color, val thumbOn: Color, val glyph: Color, val fill: Color)
    val c = when (accent) {
        ArcAccent.Neutral -> Control(n(.93f), n(.19f), n(.19f), n(.62f))
        ArcAccent.Violet -> Control(hex("#8a66ff"), Color.White, Color.White, hex("#8a66ff"))
        ArcAccent.Blue -> Control(hex("#3b82f6"), Color.White, Color.White, hex("#3b82f6"))
        ArcAccent.Green -> Control(hex("#1fae78"), Color.White, Color.White, hex("#1fae78"))
        ArcAccent.Amber -> Control(hex("#e8a52a"), Color.White, hex("#241803"), hex("#e8a52a"))
        ArcAccent.Orange -> Control(hex("#ef873a"), Color.White, Color.White, hex("#ef873a"))
        ArcAccent.Coral -> Control(hex("#ec6a60"), Color.White, Color.White, hex("#ec6a60"))
        ArcAccent.Rose -> Control(hex("#e457a0"), Color.White, Color.White, hex("#e457a0"))
    }
    return ArcColors(
        isDark = true,
        background = background, surface = n(.215f), surfaceRaised = n(.24f), surfaceMuted = n(.26f),
        foreground = n(.96f), textSecondary = n(.77f), textMuted = n(.64f),
        border = n(.29f), borderSubtle = n(.25f), borderStrong = n(.40f),
        accent = a, accentStrong = aStrong, accentSubtle = aSubtle, accentForeground = aFg,
        controlOn = c.on, controlGlyph = c.glyph, controlTrack = n(.33f), controlTrackHover = n(.37f),
        controlThumb = n(.97f), controlThumbOn = c.thumbOn, controlFill = c.fill,
        toneTeal = oklch(.79f, .13f, 182f), toneSky = oklch(.79f, .095f, 236f), toneOrchid = oklch(.76f, .15f, 322f),
        toneViolet = oklch(.74f, .125f, 290f), toneRose = oklch(.71f, .155f, 8f), toneAmber = oklch(.83f, .12f, 78f),
        toneGreen = oklch(.79f, .14f, 162f),
        gradientFrom = oklch(.38f, .05f, 300f), gradientTo = oklch(.40f, .045f, 60f), gradientForeground = oklch(.96f, .005f, 300f),
    )
}
