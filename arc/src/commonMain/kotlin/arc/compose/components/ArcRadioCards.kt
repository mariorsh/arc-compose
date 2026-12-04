package arc.compose.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selectableGroup
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import arc.compose.color.animateCssColorAsState
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.SpringValue
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.LocalArcContentColor
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class ArcRadioCardOption(
    val value: String,
    val label: String,
    /** One or two short lines under the label. */
    val description: String? = null,
    /** A price, estimate, or other value. Sits at the end of a list row, or under the text in a grid card. */
    val meta: String? = null,
    /** Plain decorative 18dp icon beside the label; it takes the card's icon color from LocalArcContentColor. */
    val icon: (@Composable () -> Unit)? = null,
    val disabled: Boolean = false,
    /** Short reason shown in place of the description when the option is disabled. */
    val disabledReason: String? = null,
)

enum class ArcRadioCardsLayout { Grid, List }

/** The one ring's box, in px inside the group. */
private class RingBox { var x = 0f; var y = 0f; var w = 0f; var h = 0f }

/**
 * Selectable option cards for choices that need more than a label: plans, shipping speeds, regions. One selection ring glides
 * from card to card on a spring, so the eye follows the change. Behaves as a radio group: arrow keys move and select.
 */
@Composable
fun ArcRadioCards(
    options: List<ArcRadioCardOption>,
    modifier: Modifier = Modifier,
    value: String? = null,
    /** Set true when [value] is controlled, so a null value means nothing is selected. */
    controlled: Boolean = value != null,
    defaultValue: String? = null,
    onValueChange: (String) -> Unit = {},
    layout: ArcRadioCardsLayout = ArcRadioCardsLayout.Grid,
    /** Narrowest a grid column may get before the grid drops a column. */
    minColumnWidth: Dp = 180.dp,
    disabled: Boolean = false,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val scope = rememberCoroutineScope()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var internal by remember { mutableStateOf(defaultValue) }
    val selected = if (controlled) value else internal
    val selectedIndex = options.indexOfFirst { it.value == selected }
    fun usable(o: ArcRadioCardOption) = !disabled && !o.disabled
    val tabStop = if (selectedIndex >= 0 && usable(options[selectedIndex])) selectedIndex else options.indexOfFirst(::usable)
    fun select(next: String) {
        if (next == selected) return
        if (!controlled) internal = next
        onValueChange(next)
    }
    val focusers = remember(options.size) { List(options.size) { FocusRequester() } }

    // The ring: springs to the selected card's box. At rest it follows layout changes exactly.
    val rx = remember { SpringValue(0f) }; val ry = remember { SpringValue(0f) }
    val rw = remember { SpringValue(0f) }; val rh = remember { SpringValue(0f) }
    val ro = remember { Animatable(0f) }
    val ring = remember { object { var placed = false; var index = -2; val box = RingBox() } }
    val glide = ArcMotion.Spring.morph.spec(.5f)

    fun place(box: RingBox?, index: Int) {
        val spring = index != ring.index
        ring.index = index
        if (box == null) { ring.placed = false; scope.launch { ro.snapTo(0f) }; return }
        val moved = abs(box.x - ring.box.x) > .01f || abs(box.y - ring.box.y) > .01f || abs(box.w - ring.box.w) > .01f || abs(box.h - ring.box.h) > .01f
        if (!spring && !moved && ring.placed) return
        ring.box.x = box.x; ring.box.y = box.y; ring.box.w = box.w; ring.box.h = box.h
        if (!spring || !ring.placed || reduced) {
            rx.jump(box.x); ry.jump(box.y); rw.jump(box.w); rh.jump(box.h)
            if (!ring.placed && !reduced && spring) scope.launch { ro.snapTo(0f); ro.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.standard)) }
            else scope.launch { ro.snapTo(1f) }
            ring.placed = true
            return
        }
        rx.animateTo(scope, box.x, glide); ry.animateTo(scope, box.y, glide); rw.animateTo(scope, box.w, glide); rh.animateTo(scope, box.h, glide)
        scope.launch { ro.snapTo(1f) }
    }

    val grid = layout == ArcRadioCardsLayout.Grid
    Layout(
        content = {
            options.forEachIndexed { index, option ->
                key(option.value) {
                    val off = !usable(option)
                    RadioCard(
                        option, index == selectedIndex, off, grid, reduced, index == tabStop, focusers[index],
                        onSelect = { if (!off) select(option.value) },
                        onKey = { k ->
                            val step = when (k) { Key.DirectionRight -> if (rtl) -1 else 1; Key.DirectionDown -> 1; Key.DirectionLeft -> if (rtl) 1 else -1; Key.DirectionUp -> -1; else -> 0 }
                            if (step == 0 && k != Key.MoveHome && k != Key.MoveEnd) return@RadioCard false
                            val count = options.size
                            var at = when (k) { Key.MoveHome -> -1; Key.MoveEnd -> count; else -> index }
                            val dir = when (k) { Key.MoveHome -> 1; Key.MoveEnd -> -1; else -> step }
                            repeat(count) {
                                at = (at + dir + count) % count
                                if (usable(options[at])) { runCatching { focusers[at].requestFocus() }; select(options[at].value); return@RadioCard true }
                            }
                            true
                        },
                    )
                }
            }
        },
        modifier = modifier.semantics { selectableGroup() }.drawWithContent {
            drawContent()
            val o = ro.value
            if (o > 0f && ring.placed) {
                val bw = 1.5.dp.toPx()
                drawRoundRect(
                    c.controlOn.copy(alpha = c.controlOn.alpha * o), Offset(rx.value + bw / 2, ry.value + bw / 2),
                    Size(max(0f, rw.value - bw), max(0f, rh.value - bw)), CornerRadius(20.dp.toPx() - bw / 2), style = Stroke(bw),
                )
            }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val gap = (if (grid) 10.dp else 8.dp).roundToPx().toFloat()
        val columns = if (grid) max(1, ((width + gap) / (min(width.toFloat(), minColumnWidth.toPx()) + gap)).toInt()) else 1
        // Columns share the width as CSS grid tracks do: fractional, with each card snapped to whole pixels.
        val colW = (width - gap * (columns - 1)) / columns
        val xs = FloatArray(columns) { it * (colW + gap) }
        val rows = (measurables.size + columns - 1) / columns
        val heights = IntArray(rows)
        measurables.forEachIndexed { i, m ->
            val col = i % columns
            val w = (xs[col] + colW).roundToInt() - xs[col].roundToInt()
            heights[i / columns] = max(heights[i / columns], m.maxIntrinsicHeight(w))
        }
        var top = 0f
        val ys = FloatArray(rows) { r -> top.also { top += heights[r] + gap } }
        val placeables = measurables.mapIndexed { i, m ->
            val col = i % columns
            val w = (xs[col] + colW).roundToInt() - xs[col].roundToInt()
            m.measure(Constraints.fixed(w, heights[i / columns]))
        }
        val total = if (rows == 0) 0 else (ys[rows - 1] + heights[rows - 1]).roundToInt()
        val box = if (selectedIndex < 0 || selectedIndex >= placeables.size) null else RingBox().apply {
            val col = selectedIndex % columns
            x = xs[col].roundToInt().toFloat().let { if (rtl) width - it - placeables[selectedIndex].width else it }
            y = ys[selectedIndex / columns].roundToInt().toFloat()
            w = placeables[selectedIndex].width.toFloat(); h = placeables[selectedIndex].height.toFloat()
        }
        place(box, selectedIndex)
        layout(width, total) {
            placeables.forEachIndexed { i, p -> p.placeRelative(xs[i % columns].roundToInt(), ys[i / columns].roundToInt()) }
        }
    }
}

@Composable
private fun RadioCard(
    option: ArcRadioCardOption, checked: Boolean, off: Boolean, grid: Boolean, reduced: Boolean, tabStop: Boolean,
    focusRequester: FocusRequester, onSelect: () -> Unit, onKey: (Key) -> Boolean,
) {
    val c = ArcTheme.colors
    val fonts = ArcTheme.fonts
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    var pressed by remember { mutableStateOf(false) }
    var focusVisible by remember { mutableStateOf(false) }
    val fast: AnimationSpec<Float> = if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.standard)
    val idle = !checked && !off
    val bg by animateCssColorAsState(
        when {
            off -> c.surfaceMuted
            checked -> mixOklab(c.controlOn, c.surface, .04f)
            pressed || focusVisible -> c.surfaceMuted
            else -> c.surface
        }, fast,
    )
    val border by animateCssColorAsState(if (idle && (hovered || focusVisible)) c.borderStrong else c.border, fast)
    val ringColor by animateCssColorAsState(when { checked -> c.controlOn; off -> c.border; else -> c.borderStrong }, fast)
    val fill by animateCssColorAsState(if (checked) c.controlOn else c.controlOn.copy(alpha = 0f), fast)
    val iconColor by animateCssColorAsState(if (checked) c.foreground else c.textSecondary, fast)
    val dot = remember { Animatable(if (checked) 1f else 0f) }
    LaunchedEffect(checked) { if (reduced) dot.snapTo(if (checked) 1f else 0f) else dot.animateTo(if (checked) 1f else 0f, ArcMotion.Spring.snappy.spec(.001f)) }

    val indicator = @Composable {
        Box(
            Modifier.size(18.dp).drawBehind {
                val bw = 1.5.dp.toPx()
                drawCircle(fill)
                drawCircle(ringColor, size.minDimension / 2 - bw / 2, style = Stroke(bw))
                val r = 3.dp.toPx() * dot.value
                if (r > 0f) drawCircle(c.controlGlyph, r)
            },
        )
    }
    val textColor = if (off) c.textMuted else c.foreground
    val body = @Composable {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                option.icon?.let { icon ->
                    Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) { CompositionLocalProvider(LocalArcContentColor provides iconColor) { icon() } }
                    Spacer(Modifier.width(8.dp))
                }
                ArcText(option.label, style = fonts.body(ArcTextSize.sm, FontWeight.Medium), color = textColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val description = if (off && option.disabledReason != null) option.disabledReason else option.description
            if (description != null) ArcText(description, style = fonts.body(ArcTextSize.xs), color = c.textSecondary)
        }
    }
    val meta = option.meta?.let { m ->
        @Composable {
            ArcText(
                m, style = (if (grid) fonts.body(ArcTextSize.lg) else fonts.body(ArcTextSize.sm, FontWeight.Medium)).copy(fontFeatureSettings = "tnum"),
                color = textColor, maxLines = 1,
            )
        }
    }

    Layout(
        content = { indicator(); body(); meta?.invoke() },
        modifier = Modifier
            .semantics { role = Role.RadioButton; selected = checked; if (off) disabled() }
            .focusRequester(focusRequester)
            .onFocusChanged { focusVisible = it.isFocused && !pressed }
            .focusable(enabled = tabStop || checked || !off, interactionSource = src)
            .hoverable(src, enabled = !off)
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (e.key == Key.Spacebar || e.key == Key.Enter) { onSelect(); true } else onKey(e.key)
            }
            .pointerInput(off) {
                detectTapGestures(onPress = { if (!off) { pressed = true; tryAwaitRelease(); pressed = false } }, onTap = { onSelect() })
            }
            .drawBehind {
                val r = CornerRadius(20.dp.toPx()); val bw = 1.dp.toPx()
                drawRoundRect(bg, cornerRadius = r)
                drawRoundRect(border, Offset(bw / 2, bw / 2), Size(size.width - bw, size.height - bw), CornerRadius(20.dp.toPx() - bw / 2), style = Stroke(bw))
            },
    ) { ms, cs ->
        val ind = ms[0]; val bodyM = ms[1]; val metaM = ms.getOrNull(2)
        val bw = 1.dp.roundToPx()
        val padTop = if (grid) 14.dp.roundToPx() else 13.dp.roundToPx()
        val padStart = if (grid) 16.dp.roundToPx() else 14.dp.roundToPx()
        val padEnd = 16.dp.roundToPx()
        val colGap = 12.dp.roundToPx()
        val inner = (cs.maxWidth - 2 * bw - padStart - padEnd).coerceAtLeast(0)
        val ip = ind.measure(Constraints())
        if (grid) {
            // "body indicator" / "meta meta": the body row takes any spare height, so prices share a baseline across a row.
            val bp = bodyM.measure(Constraints(maxWidth = (inner - ip.width - colGap).coerceAtLeast(0)))
            val mp = metaM?.measure(Constraints(maxWidth = inner))
            val rowGap = 4.dp.roundToPx(); val metaTop = 10.dp.roundToPx()
            val row1 = max(bp.height, ip.height + 1.dp.roundToPx())
            val natural = 2 * bw + 2 * padTop + row1 + (mp?.let { rowGap + metaTop + it.height } ?: 0)
            val h = max(natural, cs.minHeight).coerceAtMost(if (cs.hasBoundedHeight) cs.maxHeight else Int.MAX_VALUE)
            layout(cs.maxWidth, h) {
                val x0 = bw + padStart; val y0 = bw + padTop
                bp.placeRelative(x0, y0)
                ip.placeRelative(x0 + inner - ip.width, y0 + 1.dp.roundToPx())
                mp?.placeRelative(x0, h - bw - padTop - mp.height)
            }
        } else {
            // "indicator body meta", centered on one row.
            val mp = metaM?.measure(Constraints(maxWidth = inner))
            val metaSpace = mp?.let { it.width + colGap } ?: 0
            val bp = bodyM.measure(Constraints(maxWidth = (inner - ip.width - colGap - metaSpace).coerceAtLeast(0)))
            val content = maxOf(ip.height, bp.height, mp?.height ?: 0)
            val h = max(2 * bw + 2 * padTop + content, cs.minHeight)
            layout(cs.maxWidth, h) {
                val x0 = bw + padStart; val cy = h / 2f
                ip.placeRelative(x0, (cy - ip.height / 2f).roundToInt())
                bp.placeRelative(x0 + ip.width + colGap, (cy - bp.height / 2f).roundToInt())
                mp?.placeRelative(x0 + inner - mp.width, (cy - mp.height / 2f).roundToInt())
            }
        }
    }
}
