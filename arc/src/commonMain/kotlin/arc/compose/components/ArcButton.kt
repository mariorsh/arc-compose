package arc.compose.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.theme.ArcColors
import arc.compose.theme.ArcControlHeight
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.LocalArcContentColor
import arc.compose.theme.LocalArcTextStyle
import arc.compose.theme.boxShadow
import kotlinx.coroutines.launch

enum class ArcButtonVariant { Primary, Secondary, Ghost, Danger }
enum class ArcButtonSize(internal val height: Dp, internal val paddingX: Dp) {
    Sm(ArcControlHeight.sm, ArcSpace.s3), Md(ArcControlHeight.md, ArcSpace.s4), Lg(ArcControlHeight.lg, ArcSpace.s5)
}

private class Look(val content: Color, val background: Color, val border: Color, val opacity: Float, val shadow: Float)

private fun look(c: ArcColors, variant: ArcButtonVariant, disabled: Boolean, hovered: Boolean, pressed: Boolean): Look = when (variant) {
    ArcButtonVariant.Primary -> when {
        disabled -> Look(c.background, c.foreground, c.foreground, .52f, 0f)
        pressed -> Look(c.background, c.foreground, c.foreground, .84f, if (hovered) 1f else 0f)
        hovered -> Look(c.background, c.foreground, c.foreground, .91f, 1f)
        else -> Look(c.background, c.foreground, c.foreground, 1f, 0f)
    }
    ArcButtonVariant.Secondary -> when {
        disabled -> Look(c.textMuted, c.surfaceMuted, c.border, 1f, 0f)
        pressed || hovered -> Look(c.foreground, c.surfaceMuted, c.border, 1f, if (hovered) 1f else 0f)
        else -> Look(c.foreground, c.surface, c.border, 1f, 0f)
    }
    ArcButtonVariant.Ghost -> when {
        disabled -> Look(c.textMuted, Color.Transparent, Color.Transparent, 1f, 0f)
        pressed || hovered -> Look(c.foreground, c.surfaceMuted, Color.Transparent, 1f, 0f)
        else -> Look(c.textSecondary, Color.Transparent, Color.Transparent, 1f, 0f)
    }
    ArcButtonVariant.Danger -> when {
        disabled -> Look(mixOklab(c.danger, c.surfaceMuted, .55f), c.surfaceMuted, c.border, 1f, 0f)
        pressed || hovered -> Look(c.danger, c.surfaceMuted, c.danger, 1f, 0f)
        else -> Look(c.danger, c.surface, c.border, 1f, 0f)
    }
}

/**
 * Port of registry/components/button.
 *
 * - Press: scales to .97 (.96 for icon buttons, .985 past 220dp) in 120ms, springs back on the snappy spring.
 * - [state] change: the new label rises 2dp as it fades in while the old one fades out faster, and the label slot
 *   springs to the new width on the morph spring (icon-only labels scale in from .85 instead).
 * - [loading]: the label fades out and a spinner scales in; the button keeps focus but swallows presses.
 */
@Composable
fun <S> ArcButton(
    state: S,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ArcButtonVariant = ArcButtonVariant.Primary,
    size: ArcButtonSize = ArcButtonSize.Md,
    enabled: Boolean = true,
    loading: Boolean = false,
    isIconOnly: (S) -> Boolean = { false },
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.(S) -> Unit,
) = ArcButtonCore(state, onClick, modifier, variant, size, enabled, loading, isIconOnly, interactionSource, content = content)

/** The button with the knobs other components restyle it through (ThemeSwitch's hover border, its 38dp square). */
@Composable
internal fun <S> ArcButtonCore(
    state: S,
    onClick: () -> Unit,
    modifier: Modifier,
    variant: ArcButtonVariant,
    size: ArcButtonSize,
    enabled: Boolean,
    loading: Boolean,
    isIconOnly: (S) -> Boolean,
    interactionSource: MutableInteractionSource?,
    hoverBorder: Color? = null,
    hoverShadow: Boolean = true,
    radius: Dp = ArcRadius.control,
    square: Dp? = null,
    content: @Composable RowScope.(S) -> Unit,
) {
    val colors = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val inert = !enabled || loading
    val shape = RoundedCornerShape(radius)

    val target = look(colors, variant, !enabled, hovered && enabled, pressed && enabled).let {
        if (hovered && enabled && (hoverBorder != null || !hoverShadow)) Look(it.content, it.background, hoverBorder ?: it.border, it.opacity, if (hoverShadow) it.shadow else 0f) else it
    }
    val fast = ArcMotion.tween<Color>(ArcMotion.Duration.fast)
    val contentColor by animateColorAsState(target.content, if (reduced) snap() else fast)
    val background by animateColorAsState(target.background, if (reduced) snap() else fast)
    val border by animateColorAsState(target.border, if (reduced) snap() else fast)
    val opacity by animateFloatAsState(target.opacity, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    val shadowAlpha by animateFloatAsState(target.shadow, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    val labelAlpha by animateFloatAsState(if (loading) 0f else 1f, ArcMotion.tween(if (reduced) ArcMotion.Duration.instant else ArcMotion.Duration.fast, if (reduced) LinearEasing else ArcMotion.Ease.standard))

    // Icon buttons press a little deeper, wide buttons a little less, so every size reads as the same push.
    var widthPx by remember { mutableIntStateOf(0) }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(source, reduced, inert) {
        source.interactions.collect { interaction: Interaction ->
            if (reduced || inert) return@collect
            when (interaction) {
                is PressInteraction.Press -> {
                    val w = with(density) { widthPx.toDp() }
                    val to = if (w > 220.dp) .985f else if (w > 0.dp && w <= 48.dp) .96f else .97f
                    launch { scale.animateTo(to, ArcMotion.tween(ArcMotion.Duration.instant)) }
                }
                is PressInteraction.Release, is PressInteraction.Cancel ->
                    launch { scale.animateTo(1f, ArcMotion.Spring.snappy.spec()) }
            }
        }
    }

    val textStyle = ArcTheme.fonts.control(ArcTextSize.sm, FontWeight.Medium)
    val clipAllowance = with(density) { ArcSpace.s3.toPx() }

    Box(
        modifier
            .onSizeChanged { widthPx = it.width }
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value; alpha = opacity }
            .boxShadow(ArcTheme.shadows.resting.scaled(shadowAlpha), shape)
            .background(background, shape)
            .border(1.dp, border, shape)
            .hoverable(source, enabled)
            .clickable(source, indication = null, enabled = enabled, role = Role.Button) { if (!loading) onClick() }
            .then(if (square != null) Modifier.size(square) else Modifier.defaultMinSize(minHeight = size.height)
                // CSS padding sits inside the 1px border.
                .padding(horizontal = size.paddingX + 1.dp)),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalArcContentColor provides contentColor, LocalArcTextStyle provides textStyle) {
            AnimatedContent(
                targetState = state,
                modifier = Modifier
                    .graphicsLayer { alpha = labelAlpha }
                    // clip-path: inset(-50% -12px) — the label may overflow the springing slot by 12dp on each side.
                    .drawWithContent {
                        val box = this.size
                        clipRect(-clipAllowance, -box.height / 2, box.width + clipAllowance, box.height * 1.5f) { this@drawWithContent.drawContent() }
                    },
                contentAlignment = Alignment.Center,
                transitionSpec = { labelTransition(reduced, isIconOnly(targetState), density.run { 2.dp.roundToPx() }) },
                label = "ArcButtonLabel",
            ) { phase ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ArcSpace.s2)) { content(phase) }
            }
            AnimatedVisibility(
                visible = loading,
                enter = if (reduced) fadeIn(tween(ArcMotion.Duration.instant)) else
                    fadeIn(ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.enter)) + scaleIn(ArcMotion.Spring.snappy.spec(), initialScale = .6f),
                exit = if (reduced) fadeOut(tween(ArcMotion.Duration.instant)) else
                    fadeOut(ArcMotion.tween(100)) + scaleOut(ArcMotion.tween(100), targetScale = .8f),
            ) { Spinner(contentColor, reduced) }
        }
    }
}

private fun <S> AnimatedContentTransitionScope<S>.labelTransition(reduced: Boolean, icon: Boolean, risePx: Int): ContentTransform {
    val sizeSpec = SizeTransform(clip = false) { _, _ -> if (reduced) snap() else ArcMotion.Spring.morph.spec(IntSize(1, 1)) }
    return when {
        reduced -> fadeIn(tween(ArcMotion.Duration.instant)) togetherWith fadeOut(tween(ArcMotion.Duration.instant))
        icon -> (fadeIn(ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.enter)) + scaleIn(ArcMotion.Spring.snappy.spec(), initialScale = .85f)) togetherWith
            fadeOut(ArcMotion.tween(100))
        else -> (fadeIn(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)) + slideInVertically(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)) { risePx }) togetherWith
            fadeOut(ArcMotion.tween(100))
    } using sizeSpec
}

/** A 16dp ring with one side open (CSS border with border-right transparent), turning every 700ms. */
@Composable
private fun Spinner(color: Color, reduced: Boolean) {
    val rotation = if (reduced) 0f else {
        val t = rememberInfiniteTransition("spinner")
        t.animateFloat(0f, 360f, infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Restart), "turn").value
    }
    Canvas(Modifier.size(ArcSpace.s4).graphicsLayer { rotationZ = rotation }) {
        val stroke = 1.5.dp.toPx()
        drawArc(color, startAngle = 45f, sweepAngle = 270f, useCenter = false,
            topLeft = androidx.compose.ui.geometry.Offset(stroke / 2, stroke / 2),
            size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke), style = Stroke(stroke))
    }
}

/** A text button, with an optional leading icon. Changing [text] morphs the label. */
@Composable
fun ArcButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ArcButtonVariant = ArcButtonVariant.Primary,
    size: ArcButtonSize = ArcButtonSize.Md,
    enabled: Boolean = true,
    loading: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
) = ArcButton(text, onClick, modifier, variant, size, enabled, loading) { label ->
    leading?.invoke()
    ArcText(label, maxLines = 1)
}
