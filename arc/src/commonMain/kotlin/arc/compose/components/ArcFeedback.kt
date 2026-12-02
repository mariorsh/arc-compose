package arc.compose.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import arc.compose.components.fields.GhostIconButton
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.PopSwap
import arc.compose.motion.iconSwap
import arc.compose.motion.motionFrame
import arc.compose.motion.textSwap
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow

enum class ArcAlertTone { Info, Success, Warning, Danger }

/**
 * Port of registry/components/alert. A new tone morphs its icon in place, title and description swap with the shared text
 * swap, the copy column springs to its new height, and showing or hiding collapses the height with the fade.
 */
@Composable
fun ArcAlert(
    title: String,
    modifier: Modifier = Modifier,
    tone: ArcAlertTone = ArcAlertTone.Info,
    description: String? = null,
    open: Boolean = true,
    onDismiss: (() -> Unit)? = null,
) {
    val reduced = ArcTheme.reducedMotion
    AnimatedVisibility(
        open, modifier,
        enter = if (reduced) fadeIn(snap()) else expandVertically(ArcMotion.Spring.smooth.spec(IntSize(1, 1)), Alignment.Top) + fadeIn(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)),
        exit = if (reduced) fadeOut(snap()) else shrinkVertically(ArcMotion.Spring.smooth.spec(IntSize(1, 1)), Alignment.Top) + fadeOut(ArcMotion.tween(ArcMotion.Duration.fast)),
    ) { AlertBox(title, tone, description, onDismiss) }
}

@Composable
private fun AlertBox(title: String, tone: ArcAlertTone, description: String?, onDismiss: (() -> Unit)?) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val shape = RoundedCornerShape(ArcRadius.control)
    val iconColor = when (tone) { ArcAlertTone.Info -> c.info; ArcAlertTone.Success -> c.success; ArcAlertTone.Warning -> c.warning; ArcAlertTone.Danger -> c.danger }
    val density = LocalDensity.current
    // A newly shown alert gives the icon a small settle.
    val settle = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { settle.animateTo(1f, ArcMotion.Spring.snappy.spec()) }
    Row(
        Modifier.fillMaxWidth().boxShadow(ArcTheme.shadows.resting, shape).background(c.surface, shape).border(1.dp, c.border, shape)
            .padding(ArcSpace.s4 + 1.dp).semantics { liveRegion = if (tone == ArcAlertTone.Danger) LiveRegionMode.Assertive else LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(ArcSpace.s3),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier.padding(top = 1.dp).size(18.dp).motionFrame({ val s = settle.value; MotionFrame(alpha = s, scale = .6f + .4f * s, blur = (2f * (1f - s)).coerceAtLeast(0f).dp) }),
            contentAlignment = Alignment.Center,
        ) {
            PopSwap(tone, alignment = Alignment.Center) { t ->
                val glyph = when (t) { ArcAlertTone.Info -> ArcIcon.Info; ArcAlertTone.Success -> ArcIcon.Check; ArcAlertTone.Warning -> ArcIcon.TriangleAlert; ArcAlertTone.Danger -> ArcIcon.CircleX }
                ArcIconView(glyph, iconSwap(reduced), size = 18.dp, color = iconColor)
            }
        }
        Column(Modifier.weight(1f).animateContentSize(if (reduced) snap() else ArcMotion.Spring.smooth.spec(IntSize(1, 1)))) {
            val titleStyle = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium)
            PopSwap(title) { t -> ArcText(t, textSwap(with(density) { titleStyle.fontSize.toDp() }, reduced), style = titleStyle, color = c.foreground) }
            val descStyle = ArcTheme.fonts.body(ArcTextSize.xs)
            PopSwap(description) { d ->
                if (d != null) ArcText(d, textSwap(with(density) { descStyle.fontSize.toDp() }, reduced).padding(top = ArcSpace.s1), style = descStyle, color = c.textSecondary)
            }
        }
        if (onDismiss != null) GhostIconButton(
            ArcIcon.X, 28.dp, 16.dp, "Dismiss: $title", .96f,
            modifier = Modifier.layout { m, cs -> val p = m.measure(cs); val dy = 5.dp.roundToPx(); layout(p.width - 6.dp.roundToPx(), p.height - 2 * dy) { p.place(0, -dy) } },
            pill = true, strokeWidth = 1.75f, onClick = onDismiss,
        )
    }
}

/**
 * Port of registry/components/empty-state. The icon settles in once when the state first appears; later changes crossfade in
 * place while the copy rises in and the column springs to its new height. Centred copy wraps into balanced lines.
 */
@Composable
fun ArcEmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    icon: ArcIcon = ArcIcon.Folder,
    action: (@Composable () -> Unit)? = null,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val viewport = with(density) { LocalWindowInfo.current.containerSize.width.toDp() }
    // padding: clamp(32px, 8vw, 48px) 20px
    val padY = (viewport * .08f).coerceIn(ArcSpace.s8, ArcSpace.s12)
    val settle = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { settle.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.considered, ArcMotion.Ease.enter)) }
    Column(modifier.fillMaxWidth().padding(vertical = padY, horizontal = ArcSpace.s5), horizontalAlignment = Alignment.CenterHorizontally) {
        val shape = RoundedCornerShape(ArcRadius.panel)
        Box(
            Modifier.graphicsLayer { alpha = settle.value; val s = .92f + .08f * settle.value; scaleX = s; scaleY = s }
                .size(ArcSpace.s12).background(c.surfaceMuted, shape).border(1.dp, c.border, shape),
            contentAlignment = Alignment.Center,
        ) { PopSwap(icon, alignment = Alignment.Center) { i -> ArcIconView(i, iconSwap(reduced), size = 24.dp, color = c.textSecondary, strokeWidth = 1.5f) } }
        Column(Modifier.fillMaxWidth().animateContentSize(if (reduced) snap() else ArcMotion.Spring.smooth.spec(IntSize(1, 1))), horizontalAlignment = Alignment.CenterHorizontally) {
            val h3 = ArcTheme.fonts.body(ArcTextSize.base, FontWeight.Medium).copy(textAlign = TextAlign.Center, lineBreak = LineBreak.Heading)
            PopSwap(title, Modifier.padding(top = ArcSpace.s5), Alignment.TopCenter) { t -> ArcText(t, textSwap(with(density) { h3.fontSize.toDp() }, reduced), style = h3, color = c.foreground) }
            val p = ArcTheme.fonts.body(ArcTextSize.sm).copy(textAlign = TextAlign.Center, lineBreak = LineBreak.Heading)
            PopSwap(description, Modifier.padding(top = ArcSpace.s2).widthIn(max = 288.dp), Alignment.TopCenter) { d -> ArcText(d, textSwap(with(density) { p.fontSize.toDp() }, reduced), style = p, color = c.textSecondary) }
        }
        if (action != null) Row(Modifier.padding(top = ArcSpace.s5), horizontalArrangement = Arrangement.spacedBy(ArcSpace.s3, Alignment.CenterHorizontally)) { action() }
    }
}
