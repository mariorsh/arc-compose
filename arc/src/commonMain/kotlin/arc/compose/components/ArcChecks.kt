package arc.compose.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.PressSpec
import arc.compose.motion.rememberPressScale
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import kotlinx.coroutines.launch

/** Checked, unchecked or indeterminate, as Radix's CheckedState. */
enum class ArcCheckState { Unchecked, Checked, Indeterminate }

/**
 * Port of registry/components/checkbox. The fill springs in from .6, and the check and the dash share three points,
 * so the mark morphs between them instead of swapping. Only the square answers a press.
 */
@Composable
fun ArcCheckbox(
    state: ArcCheckState,
    onStateChange: ((ArcCheckState) -> Unit)?,
    modifier: Modifier = Modifier,
    label: String? = null,
    description: String? = null,
    enabled: Boolean = true,
) {
    val colors = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val on = state != ArcCheckState.Unchecked
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val press by rememberPressScale(source, PressSpec.css(.95f, ArcMotion.Duration.instant), enabled)
    val fade = ArcMotion.tween<Float>(if (on) ArcMotion.Duration.instant else ArcMotion.Duration.fast)
    val fillAlpha by animateFloatAsState(if (on) 1f else 0f, if (reduced) snap() else fade)
    val fillScale by animateFloatAsState(if (on) 1f else .6f, if (reduced) snap() else ArcMotion.Spring.snappy.spec())
    val markLength by animateFloatAsState(if (on) 1f else 0f, if (reduced) snap() else ArcMotion.Spring.snappy.spec())
    val markAlpha by animateFloatAsState(if (on) 1f else 0f, if (reduced) snap() else fade)
    val morph by animateFloatAsState(if (state == ArcCheckState.Indeterminate) 1f else 0f, if (reduced) snap() else ArcMotion.Spring.morph.spec())
    val border by animateColorAsState(
        when { on -> colors.controlOn; hovered && enabled -> colors.textMuted; else -> colors.borderStrong },
        if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast),
    )
    val box = RoundedCornerShape(5.dp)
    val toggle = Modifier.triStateToggleable(
        state = when (state) { ArcCheckState.Checked -> ToggleableState.On; ArcCheckState.Unchecked -> ToggleableState.Off; else -> ToggleableState.Indeterminate },
        enabled = enabled && onStateChange != null, role = Role.Checkbox, interactionSource = source, indication = null,
    ) { onStateChange?.invoke(if (state == ArcCheckState.Checked) ArcCheckState.Unchecked else ArcCheckState.Checked) }

    Row(modifier.alpha(if (enabled) 1f else .5f).hoverable(source, enabled).then(toggle), verticalAlignment = Alignment.Top) {
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(18.dp).graphicsLayer { scaleX = press; scaleY = press }.background(colors.surface, box).border(1.dp, border, box)) {
                Box(Modifier.size(18.dp).graphicsLayer { alpha = fillAlpha; scaleX = fillScale; scaleY = fillScale }.background(colors.controlOn, box))
                val glyph = colors.controlGlyph
                Canvas(Modifier.size(18.dp)) {
                    if (markAlpha <= 0f || markLength <= 0f) return@Canvas
                    val s = size.width / 18f
                    // Check: 4.25,9.25 → 7.25,12.25 → 13.75,5.75. Dash: 4.75,9 → 9,9 → 13.25,9.
                    fun l(a: Float, b: Float) = a + (b - a) * morph
                    val path = Path().apply {
                        moveTo(l(4.25f, 4.75f), l(9.25f, 9f)); lineTo(l(7.25f, 9f), l(12.25f, 9f)); lineTo(l(13.75f, 13.25f), l(5.75f, 9f))
                    }
                    val measure = PathMeasure().apply { setPath(path, false) }
                    val part = Path()
                    measure.getSegment(0f, measure.length * markLength.coerceIn(0f, 1f), part, true)
                    scale(s, s, pivot = Offset.Zero) {
                        drawPath(part, glyph, alpha = markAlpha.coerceIn(0f, 1f), style = Stroke(1.75f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            }
        }
        if (label != null || description != null) {
            Column(Modifier.padding(start = 1.dp, top = (44.dp - 19.6.dp) / 2), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (label != null) ArcText(label, style = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium), color = colors.foreground)
                if (description != null) ArcText(description, style = ArcTheme.fonts.body(ArcTextSize.xs), color = colors.textMuted)
            }
        }
    }
}

data class ArcRadioOption(val value: String, val label: String, val description: String? = null)

/**
 * Port of registry/components/radio-group. One highlight travels to the chosen row on the morph spring while the new dot
 * springs in and the old one shrinks away. Rows answer a press with colour; the mark dips and springs back.
 */
@Composable
fun ArcRadioGroup(label: String, options: List<ArcRadioOption>, value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val colors = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val rows = remember { mutableStateMapOf<String, Pair<Float, Float>>() }
    val y = remember { Animatable(0f) }
    val h = remember { Animatable(0f) }
    var placed by remember { mutableStateOf(false) }
    val target = rows[value]
    LaunchedEffect(value, target) {
        val t = target ?: return@LaunchedEffect
        if (!placed || reduced) { y.snapTo(t.first); h.snapTo(t.second); placed = true }
        else { launch { y.animateTo(t.first, ArcMotion.Spring.morph.spec()) }; launch { h.animateTo(t.second, ArcMotion.Spring.morph.spec()) } }
    }
    val shape = RoundedCornerShape(ArcRadius.control)
    val sources = remember(options) { options.associate { it.value to MutableInteractionSource() } }
    Column(modifier) {
        ArcText(label, Modifier.padding(bottom = ArcSpace.s2), style = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium))
        // Three layers, as in the CSS stacking: row borders and fills, then the travelling highlight, then the rows' marks and text.
        Box {
            Box(Modifier.matchParentSize()) {
                options.forEach { option ->
                    val r = rows[option.value] ?: return@forEach
                    RowSurface(sources.getValue(option.value), Modifier.fillMaxWidth().offset { androidx.compose.ui.unit.IntOffset(0, r.first.toInt()) }.height(with(density) { r.second.toDp() }))
                }
            }
            if (placed && target != null) Box(
                Modifier.fillMaxWidth().offset { androidx.compose.ui.unit.IntOffset(0, y.value.toInt()) }.height(with(density) { h.value.toDp() })
                    .background(mixOklab(colors.controlOn, Color.Transparent, .05f), shape).border(1.dp, colors.controlOn, shape),
            )
            Column(verticalArrangement = Arrangement.spacedBy(ArcSpace.s2)) {
                options.forEach { option ->
                    RadioRow(option, option.value == value, sources.getValue(option.value), onSelect = { onValueChange(option.value) },
                        modifier = Modifier.onPlaced { rows[option.value] = it.positionInParent().y to it.size.height.toFloat() })
                }
            }
        }
    }
}

@Composable
private fun RowSurface(source: MutableInteractionSource, modifier: Modifier) {
    val colors = ArcTheme.colors
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val shape = RoundedCornerShape(ArcRadius.control)
    val bg by animateColorAsState(if (hovered || pressed) colors.surfaceMuted else colors.surfaceMuted.copy(alpha = 0f), if (ArcTheme.reducedMotion) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    Box(modifier.background(bg, shape).border(1.dp, colors.border, shape))
}

@Composable
private fun RadioRow(option: ArcRadioOption, checked: Boolean, source: MutableInteractionSource, onSelect: () -> Unit, modifier: Modifier) {
    val colors = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val pressed by source.collectIsPressedAsState()
    val markPress by rememberPressScale(source, PressSpec.css(.88f))
    val markBorder by animateColorAsState(if (checked) colors.controlOn else colors.borderStrong, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    val markFill by animateColorAsState(if (checked) colors.controlOn else colors.controlOn.copy(alpha = 0f), if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    val dotScale by animateFloatAsState(if (checked) 1f else .4f, if (reduced) snap() else ArcMotion.Spring.snappy.spec())
    val dotAlpha by animateFloatAsState(if (checked) 1f else 0f, if (reduced) snap() else tween(if (checked) ArcMotion.Duration.fast else ArcMotion.Duration.instant))
    val preview by animateFloatAsState(if (pressed && !checked) .22f else 0f, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.instant))
    val labelColor by animateColorAsState(if (checked) colors.foreground else colors.textSecondary, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.standard))
    Row(
        modifier.fillMaxWidth().hoverable(source).selectable(checked, interactionSource = source, indication = null, role = Role.RadioButton, onClick = onSelect)
            .padding(ArcSpace.s3 + 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ArcSpace.s3),
    ) {
        Box(Modifier.size(17.dp).graphicsLayer { scaleX = markPress; scaleY = markPress }.background(markFill, CircleShape).border(1.dp, markBorder, CircleShape), contentAlignment = Alignment.Center) {
            Box(Modifier.size(7.dp).graphicsLayer { alpha = preview }.background(colors.foreground, CircleShape))
            Box(Modifier.size(7.dp).graphicsLayer { alpha = dotAlpha; scaleX = dotScale; scaleY = dotScale }.background(if (checked) colors.controlGlyph else colors.foreground, CircleShape))
        }
        Column {
            ArcText(option.label, style = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium), color = labelColor)
            if (option.description != null) ArcText(option.description, Modifier.padding(top = 2.dp), style = ArcTheme.fonts.body(ArcTextSize.xs), color = colors.textMuted)
        }
    }
}
