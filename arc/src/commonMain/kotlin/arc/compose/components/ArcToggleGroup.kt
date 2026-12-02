package arc.compose.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.PressSpec
import arc.compose.motion.rememberPressScale
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.LocalArcContentColor
import kotlinx.coroutines.launch

/** One toggle: a text label, an icon, or both. [label] is the accessible name, required for icon-only items. */
@Immutable
data class ArcToggleOption(
    val value: String,
    val text: String? = null,
    val icon: ArcIcon? = null,
    val label: String? = null,
    val disabled: Boolean = false,
)

enum class ArcToggleGroupSize(val height: Dp, val padding: Dp, val icon: Dp) { Sm(28.dp, 8.dp, 14.dp), Md(36.dp, 10.dp, 16.dp) }

private val GroupPad = 3.dp
private val GroupGap = 2.dp
private val ItemRadius = ArcRadius.control - GroupPad

/**
 * Port of registry/components/toggle-group, single mode: one pressed fill glides from option to option on the morph
 * spring. Choosing the pressed option again keeps it, like a radio group.
 */
@Composable
fun ArcToggleGroup(
    options: List<ArcToggleOption>,
    value: String?,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    size: ArcToggleGroupSize = ArcToggleGroupSize.Md,
    disabled: Boolean = false,
) {
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val slots = remember { mutableStateMapOf<String, Pair<Float, Float>>() }
    val left = remember { Animatable(0f) }
    val width = remember { Animatable(0f) }
    var placed by remember { mutableStateOf(false) }
    val target = value?.let { slots[it] }
    LaunchedEffect(value, target, reduced) {
        val slot = target ?: run { placed = false; return@LaunchedEffect }
        if (!placed || reduced) { left.snapTo(slot.first); width.snapTo(slot.second); placed = true }
        else {
            launch { left.animateTo(slot.first, ArcMotion.Spring.morph.spec(.1f)) }
            launch { width.animateTo(slot.second, ArcMotion.Spring.morph.spec(.1f)) }
        }
    }
    val fill = toggleFill()
    GroupShell(modifier, disabled) {
        Box {
            if (placed && target != null) {
                Box(
                    Modifier
                        .graphicsLayer { translationX = left.value }
                        .height(size.height)
                        .width(with(density) { width.value.toDp() })
                        .background(fill, RoundedCornerShape(ItemRadius)),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(GroupGap)) {
                options.forEach { option ->
                    ToggleItem(
                        option, on = option.value == value, size = size, disabled = disabled || option.disabled,
                        radio = true, modifier = Modifier.onPlaced { slots[option.value] = it.positionInParent().x to it.size.width.toFloat() },
                    ) { if (option.value != value) onValueChange(option.value) }
                }
            }
        }
    }
}

/**
 * Port of registry/components/toggle-group, multiple mode: every option toggles on its own, each fill fades and settles
 * in place, and neighbours that are both on join into one shape across the gap.
 */
@Composable
fun ArcToggleGroupMultiple(
    options: List<ArcToggleOption>,
    values: List<String>,
    onValuesChange: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    size: ArcToggleGroupSize = ArcToggleGroupSize.Md,
    disabled: Boolean = false,
) {
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val fill = toggleFill()
    GroupShell(modifier, disabled) {
        Row(horizontalArrangement = Arrangement.spacedBy(GroupGap)) {
            options.forEachIndexed { i, option ->
                val on = option.value in values
                val joinRight = on && options.getOrNull(i + 1)?.value?.let { it in values } == true
                val joinLeft = on && options.getOrNull(i - 1)?.value?.let { it in values } == true
                val std = if (reduced) tween<Float>(ArcMotion.Duration.instant) else ArcMotion.tween(ArcMotion.Duration.standard)
                val alpha by animateFloatAsState(if (on) 1f else 0f, if (reduced) tween(ArcMotion.Duration.instant) else ArcMotion.tween(ArcMotion.Duration.fast))
                val scale by animateFloatAsState(if (on || reduced) 1f else .86f, if (reduced) snap() else tween(360, easing = ArcMotion.Ease.spring))
                val extend by animateFloatAsState(if (joinRight) 1f else 0f, std)
                val rightR by animateFloatAsState(if (joinRight) 0f else 1f, std)
                val leftR by animateFloatAsState(if (joinLeft) 0f else 1f, std)
                val fillModifier = Modifier.drawBehind {
                    if (alpha <= 0f) return@drawBehind
                    val r = with(density) { ItemRadius.toPx() }
                    val ext = extend * with(density) { GroupGap.toPx() }
                    val w = this.size.width + ext; val hh = this.size.height
                    // CSS transforms scale around the element's own box, which grows with `right`.
                    scale(scale, scale, pivot = androidx.compose.ui.geometry.Offset(w / 2f, hh / 2f)) {
                        val path = Path().apply {
                            addRoundRect(RoundRect(0f, 0f, w, hh, CornerRadius(r * leftR), CornerRadius(r * rightR), CornerRadius(r * rightR), CornerRadius(r * leftR)))
                        }
                        drawPath(path, fill, alpha = alpha)
                    }
                }
                ToggleItem(option, on = on, size = size, disabled = disabled || option.disabled, radio = false, modifier = Modifier, fill = fillModifier) {
                    onValuesChange(if (on) values - option.value else values + option.value)
                }
            }
        }
    }
}

/** `--tg-fill`: the pressed tint, a little stronger in dark mode. */
@Composable
private fun toggleFill(): Color {
    val c = ArcTheme.colors
    return mixOklab(c.controlOn, c.surface, if (c.isDark) .14f else .11f)
}

@Composable
private fun GroupShell(modifier: Modifier, disabled: Boolean, content: @Composable () -> Unit) {
    val c = ArcTheme.colors
    val shape = RoundedCornerShape(ArcRadius.control)
    Box(
        modifier
            .alpha(if (disabled) .52f else 1f)
            .border(1.dp, c.border, shape)
            .background(c.surface, shape)
            .padding(1.dp + GroupPad),
    ) { content() }
}

@Composable
private fun ToggleItem(
    option: ArcToggleOption,
    on: Boolean,
    size: ArcToggleGroupSize,
    disabled: Boolean,
    radio: Boolean,
    modifier: Modifier,
    fill: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val hover = hovered && !disabled
    val fast = if (reduced) tween<Color>(ArcMotion.Duration.instant) else ArcMotion.tween(ArcMotion.Duration.fast)
    val color by animateColorAsState(if (on || hover) c.foreground else c.textSecondary, fast)
    val bg by animateColorAsState(if (hover && !on) c.surfaceMuted else c.surfaceMuted.copy(alpha = 0f), fast)
    val press by rememberPressScale(source, PressSpec(.92f, ArcMotion.tween(90), tween(320, easing = ArcMotion.Ease.spring)), enabled = !disabled)
    val shape = RoundedCornerShape(ItemRadius)
    Box(
        modifier
            .alpha(if (disabled) .45f else 1f)
            .height(size.height)
            .widthIn(min = size.height)
            .background(bg, shape)
            .then(fill)
            .hoverable(source, enabled = !disabled)
            .clickable(source, indication = null, enabled = !disabled, role = if (radio) Role.RadioButton else Role.Checkbox, onClick = onClick)
            .semantics { selected = on; option.label?.let { contentDescription = it } }
            .padding(horizontal = size.padding),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.graphicsLayer { scaleX = press; scaleY = press },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CompositionLocalProvider(LocalArcContentColor provides color) {
                option.icon?.let { ArcIconView(it, size = size.icon, color = color, strokeWidth = 1.75f) }
                option.text?.let {
                    val fs = if (size == ArcToggleGroupSize.Sm) ArcTextSize.xs else ArcTextSize.sm
                    ArcText(it, style = ArcTheme.fonts.control(fs, FontWeight.Medium).copy(lineHeight = 1.em), color = color, maxLines = 1)
                }
            }
        }
    }
}
