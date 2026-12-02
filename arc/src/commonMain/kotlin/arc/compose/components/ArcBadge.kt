package arc.compose.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.PopSwap
import arc.compose.motion.iconSwap
import arc.compose.motion.textSwap
import arc.compose.motion.springWidth
import arc.compose.theme.ArcColors
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import kotlin.math.roundToInt

enum class ArcBadgeTone { Neutral, Success, Info, Warning, Danger }
enum class ArcBadgeColor { Teal, Sky, Orchid, Violet, Rose, Amber }
enum class ArcBadgeSize(internal val height: Dp, internal val radius: Dp, internal val pad: Dp, internal val gap: Dp, internal val icon: Dp, internal val dot: Dp, internal val font: TextUnit) {
    Sm(20.dp, 5.dp, 8.dp, 4.dp, 12.dp, 5.dp, 11.sp), Md(24.dp, 6.dp, 10.dp, 5.dp, 14.dp, 6.dp, 12.sp), Lg(28.dp, 7.dp, 12.dp, 6.dp, 16.dp, 7.dp, 14.sp),
}

/** Inter's cap height (OS/2 sCapHeight / unitsPerEm). */
internal const val InterCapHeight = .7275390625f

/**
 * CSS `text-box: trim-both cap alphabetic`: the box spans cap height to baseline, so centring it centres the letters
 * optically at any size.
 */
internal fun Modifier.trimToCaps(fontSizePx: Float): Modifier = layout { measurable, constraints ->
    val p = measurable.measure(constraints)
    val baseline = p[FirstBaseline]
    val cap = (InterCapHeight * fontSizePx)
    layout(p.width, cap.roundToInt()) { p.place(0, (cap - baseline).roundToInt()) }
}

private fun tone(c: ArcColors, tone: ArcBadgeTone, color: ArcBadgeColor?): Color = when (color) {
    ArcBadgeColor.Teal -> c.toneTeal; ArcBadgeColor.Sky -> c.toneSky; ArcBadgeColor.Orchid -> c.toneOrchid
    ArcBadgeColor.Violet -> c.toneViolet; ArcBadgeColor.Rose -> c.toneRose; ArcBadgeColor.Amber -> c.toneAmber
    null -> when (tone) { ArcBadgeTone.Neutral -> c.textSecondary; ArcBadgeTone.Info -> c.info; ArcBadgeTone.Success -> c.success; ArcBadgeTone.Warning -> c.warning; ArcBadgeTone.Danger -> c.danger }
}

/**
 * Port of registry/components/badge. Every tone tints the surface with the same formula (oklab mixes), and a new label
 * or icon swaps in place while the width springs to the new size.
 */
@Composable
fun ArcBadge(
    text: String,
    modifier: Modifier = Modifier,
    tone: ArcBadgeTone = ArcBadgeTone.Neutral,
    size: ArcBadgeSize = ArcBadgeSize.Md,
    icon: ArcIcon? = null,
    dot: Boolean = false,
    color: ArcBadgeColor? = null,
    outline: Boolean = false,
    pill: Boolean = false,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val t = tone(c, tone, color)
    val ink = if (c.isDark) .94f else if (tone == ArcBadgeTone.Warning && color == null || color == ArcBadgeColor.Amber) .76f else .84f
    val spec = if (reduced) ArcMotion.tween<Color>(ArcMotion.Duration.instant) else ArcMotion.tween(ArcMotion.Duration.standard)
    val background by animateColorAsState(mixOklab(t, c.surface, if (c.isDark) .12f else .10f), spec)
    val foreground by animateColorAsState(mixOklab(t, c.foreground, ink), spec)
    // The dot and icon take the new tone at once: only the badge's own colours transition in the CSS.
    val mark = mixOklab(t, c.foreground, .88f)
    val border by animateColorAsState(if (outline) mixOklab(t, c.border, if (c.isDark) .22f else .14f) else Color.Transparent, spec)
    val shape = if (pill) ArcRadius.pill else RoundedCornerShape(size.radius)
    val startPad = size.pad - if (icon != null) 2.dp else if (dot) 1.dp else 0.dp
    val style = TextStyle(
        fontFamily = ArcTheme.fonts.bodyFamily(size.font), fontSize = size.font, fontWeight = FontWeight.Medium, letterSpacing = (-.005).em,
        lineHeight = 1.em, fontFeatureSettings = "tnum", color = foreground,
    )
    val fontPx = with(LocalDensity.current) { size.font.toPx() }
    val em = with(LocalDensity.current) { size.font.toDp() }
    Box(
        modifier.defaultMinSize(minHeight = size.height).clip(shape).background(background, shape).border(1.dp, border, shape)
            // CSS padding sits inside the 1px border.
            .padding(start = startPad + 1.dp, end = size.pad + 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            // The width springs to a new label; nothing clips but the badge's own edge.
            Modifier.springWidth(ArcMotion.Spring.morph.spec(), enabled = !reduced),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(size.gap),
        ) {
            if (icon == null && dot) Box(Modifier.size(size.dot).background(mark, CircleShape))
            if (icon != null) PopSwap(icon, alignment = Alignment.Center) { i -> ArcIconView(i, iconSwap(reduced), size = size.icon, color = mark) }
            PopSwap(text, alignment = Alignment.CenterStart) { label -> ArcText(label, Modifier.trimToCaps(fontPx).then(textSwap(em, reduced)), style = style, maxLines = 1) }
        }
    }
}
