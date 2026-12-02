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
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.PopSwap
import arc.compose.motion.PressSpec
import arc.compose.motion.delayed
import arc.compose.motion.iconSwap
import arc.compose.motion.motionFrame
import arc.compose.motion.rememberPressScale
import arc.compose.motion.springWidth
import arc.compose.overlay.ArcMenuItem
import arc.compose.overlay.MenuPanel
import arc.compose.overlay.radixTrigger
import arc.compose.overlay.rememberAnchor
import arc.compose.theme.ArcControlHeight
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private class MGlyph(val id: String, val char: Char, val order: Int, appeared: Boolean) {
    /** Created at the glyph's first measured position. */
    var x: Animatable<Float, *>? = null
    val enter = Animatable(if (appeared) 1f else 0f)
    val exit = Animatable(0f)
    var leaving by mutableStateOf(false)
}

/**
 * The split button's label morph: shared leading and trailing characters keep their identity (2 or more), so
 * "Copy page" → "Copied" only replaces the changed letters, which rise 5dp from a blur a beat apart while the kept ones
 * glide on the morph spring.
 */
@Composable
internal fun GlyphMorph(text: String, style: TextStyle, color: Color) {
    val reduced = ArcTheme.reducedMotion
    // Fractional advances, as the browser lays inline-blocks out; whole-pixel glyph boxes would add up.
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val advance = { ch: Char -> measurer.measure(if (ch == ' ') "\u00a0" else ch.toString(), style).getLineRight(0) }
    val scope = rememberCoroutineScope()
    val glyphs = remember { mutableStateListOf<MGlyph>().apply { text.forEachIndexed { i, ch -> add(MGlyph("0:$i", ch, i, appeared = true)) } } }
    var shown by remember { mutableStateOf(text) }
    var seq by remember { mutableStateOf(0) }
    if (shown != text) {
        val prev = shown; val next = text
        var start = 0; var end = 0
        while (start < prev.length && start < next.length && prev[start] == next[start]) start++
        while (end < prev.length - start && end < next.length - start && prev[prev.length - 1 - end] == next[next.length - 1 - end]) end++
        if (start < 2) start = 0; if (end < 2) end = 0
        seq++
        val live = glyphs.filter { !it.leaving }
        val keepHead = live.take(start); val keepTail = live.takeLast(end)
        live.filter { it !in keepHead && it !in keepTail }.forEach { it.leaving = true }
        val fresh = next.substring(start, next.length - end).mapIndexed { i, ch -> MGlyph("$seq:$i", ch, i, appeared = reduced) }
        glyphs.removeAll { !it.leaving }; glyphs.addAll(keepHead + fresh + keepTail)
        shown = text
    }
    Layout(content = {
        glyphs.forEach { g ->
            key(g.id) {
                LaunchedEffect(g.leaving) {
                    if (g.leaving) { if (!reduced) g.exit.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.fast)); glyphs.remove(g) }
                    else if (g.enter.value < 1f) g.enter.animateTo(1f, delayed(minOf(g.order * ArcMotion.Stagger.char, 100), ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)))
                }
                ArcText(if (g.char == ' ') "\u00a0" else g.char.toString(), Modifier.motionFrame({
                    if (g.leaving) MotionFrame(alpha = 1f - g.exit.value, y = (-4f * g.exit.value).dp, blur = (2f * g.exit.value).dp)
                    else MotionFrame(alpha = g.enter.value, y = (5f * (1f - g.enter.value)).dp, blur = (4f * (1f - g.enter.value)).dp)
                }), style = style, color = color, maxLines = 1)
            }
        }
    }) { measurables, _ ->
        val ps = measurables.map { it.measure(Constraints()) }
        var x = 0f
        glyphs.forEachIndexed { i, g ->
            if (g.leaving) return@forEachIndexed
            val t = x; x += advance(g.char)
            val a = g.x
            if (a == null) g.x = Animatable(t)
            else if (reduced) scope.launch { a.snapTo(t) }
            else if (a.targetValue != t) scope.launch { a.animateTo(t, ArcMotion.Spring.morph.spec()) }
        }
        val h = ps.maxOfOrNull { it.height } ?: 0
        layout(x.roundToInt(), h) { ps.forEachIndexed { i, p -> p.place(glyphs[i].x?.value?.roundToInt() ?: 0, 0) } }
    }
}

/**
 * Port of registry/components/split-button: one pill, two actions. The whole pill presses in for the main action; the
 * menu half answers in colour only and opens the dropdown. A new label or icon morphs while the slot springs to its width.
 */
@Composable
fun ArcSplitButton(
    label: String,
    actions: List<ArcMenuItem>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ArcIcon? = null,
    secondary: Boolean = false,
    enabled: Boolean = true,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    var open by remember { mutableStateOf(false) }
    val anchor = rememberAnchor()
    val main = remember { MutableInteractionSource() }
    val more = remember { MutableInteractionSource() }
    val press by rememberPressScale(main, PressSpec.css(.97f, ArcMotion.Duration.instant), enabled)
    @Composable fun half(source: MutableInteractionSource, isOpen: Boolean): Color {
        val hovered by source.collectIsHoveredAsState(); val pressed by source.collectIsPressedAsState()
        val target = when {
            !enabled -> if (secondary) c.surface else c.foreground
            pressed || isOpen -> if (secondary) mixOklab(c.surfaceMuted, c.border, .45f) else mixOklab(c.foreground, c.background, .80f)
            hovered -> if (secondary) c.surfaceMuted else mixOklab(c.foreground, c.background, .88f)
            else -> if (secondary) c.surface else c.foreground
        }
        return animateColorAsState(target, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast)).value
    }
    val mainBg = half(main, false)
    val moreBg = half(more, open)
    val fg = if (secondary) c.foreground else c.background
    val chevron by animateFloatAsState(if (open) 180f else 0f, if (reduced) snap() else tween(ArcMotion.Duration.spring, easing = ArcMotion.Ease.spring))
    val radius = if (secondary) 999.dp else ArcRadius.control
    val outer = RoundedCornerShape(radius)
    val inner = radius - 1.dp
    val height = if (secondary) ArcControlHeight.sm else ArcControlHeight.md
    Row(
        modifier.graphicsLayer { scaleX = press; scaleY = press; alpha = if (enabled) 1f else .52f }
            .background(if (secondary) c.surface else c.foreground, outer).border(1.dp, if (secondary) c.border else c.foreground, outer).padding(1.dp),
    ) {
        Box(
            Modifier.defaultMinSize(minWidth = if (secondary) 142.dp else 0.dp).height(height - 2.dp)
                .background(mainBg, RoundedCornerShape(topStart = inner, bottomStart = inner)).hoverable(main, enabled)
                .clickable(main, indication = null, enabled = enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = label }
                .padding(horizontal = if (secondary) ArcSpace.s3 else ArcSpace.s4),
            contentAlignment = Alignment.Center,
        ) {
            // The content leads from the start edge while the slot springs.
            Row(Modifier.springWidth(ArcMotion.Spring.morph.spec(), !reduced, centered = false), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ArcSpace.s2)) {
                if (icon != null) PopSwap(icon, alignment = Alignment.Center) { i -> ArcIconView(i, iconSwap(reduced), size = 16.dp, color = fg) }
                GlyphMorph(label, ArcTheme.fonts.control(if (secondary) ArcTextSize.xs else ArcTextSize.sm, FontWeight.Medium), fg)
            }
        }
        Box(
            Modifier.width(if (secondary) 32.dp else 38.dp).height(height - 2.dp)
                .background(moreBg, RoundedCornerShape(topEnd = inner, bottomEnd = inner))
                // border-left: the divider sits over the half's own fill.
                .drawBehind { drawLine(if (secondary) c.borderSubtle else mixOklab(c.background, c.foreground, .18f), Offset(.5.dp.toPx(), 0f), Offset(.5.dp.toPx(), size.height), 1.dp.toPx()) }.then(anchor.modifier).hoverable(more, enabled)
                .then(if (enabled) Modifier.radixTrigger { open = !open } else Modifier).semantics { contentDescription = "$label more actions" },
            contentAlignment = Alignment.Center,
        ) { ArcIconView(ArcIcon.ChevronDown, Modifier.graphicsLayer { rotationZ = chevron }, size = 16.dp, color = fg, strokeWidth = 1.75f) }
    }
    MenuPanel(open, { open = it }, anchor, actions, reduced, sideOffset = 4.dp)
}
