package arc.compose.components

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import arc.compose.color.animateCssColorAsState
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.PressSpec
import arc.compose.motion.presence
import arc.compose.motion.rememberPressScale
import arc.compose.overlay.ArcAlign
import arc.compose.overlay.ArcMenuItem
import arc.compose.overlay.MenuPanel
import arc.compose.overlay.radixTrigger
import arc.compose.overlay.rememberAnchor
import arc.compose.theme.ArcControlHeight
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.LocalArcContentColor
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** One segment. [reserve] lists every other label it can show, so a change crossfades without resizing. */
@Immutable
data class ArcButtonGroupItem(
    val id: String,
    val label: String,
    val icon: ArcIcon? = null,
    val reserve: List<String> = emptyList(),
    val iconOnly: Boolean = false,
    val disabled: Boolean = false,
    /** Visible content in place of the label, such as a live value. The label stays the accessible name. */
    val content: (@Composable () -> Unit)? = null,
    val onSelect: () -> Unit = {},
)

/** The trailing chevron segment's actions. [label] names the chevron, such as "More actions". */
@Immutable
data class ArcButtonGroupMenu(val label: String, val items: List<ArcMenuItem>)

enum class ArcButtonGroupVariant { Outline, Solid }
enum class ArcButtonGroupSize(internal val height: Dp, internal val padX: Dp, internal val dividerInset: Dp, internal val gap: Dp) {
    Sm(ArcControlHeight.sm, 12.dp, 9.dp, 6.dp), Md(ArcControlHeight.md, 14.dp, 11.dp, 8.dp),
}
enum class ArcButtonGroupOrientation { Horizontal, Vertical }

private const val MENU = "button-group-menu"
private val Inset = 3.dp

/**
 * Port of registry/components/button-group: related actions joined into one surface with a shared border, hairline
 * dividers and no gaps. One soft highlight glides between segments under the pointer (or the finger while pressing) on
 * the snappy spring, and the dividers beside it fade so it reads as one shape. The pressed segment's content dips in
 * place; a changed label crossfades in a fixed slot (reserved labels) or springs the slot to its width.
 */
@Composable
fun ArcButtonGroup(
    items: List<ArcButtonGroupItem>,
    label: String,
    modifier: Modifier = Modifier,
    menu: ArcButtonGroupMenu? = null,
    variant: ArcButtonGroupVariant = ArcButtonGroupVariant.Outline,
    size: ArcButtonGroupSize = ArcButtonGroupSize.Md,
    orientation: ArcButtonGroupOrientation = ArcButtonGroupOrientation.Horizontal,
    collapseLabels: Boolean = true,
    disabled: Boolean = false,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val vertical = orientation == ArcButtonGroupOrientation.Vertical
    val solid = variant == ArcButtonGroupVariant.Solid
    val ink = if (solid) c.background else c.foreground
    val divider = if (solid) mixOklab(c.background, c.foreground, .20f) else c.border
    val highlight = if (solid) mixOklab(c.background, c.foreground, .13f) else c.surfaceMuted
    val highlightPressed = if (solid) mixOklab(c.background, c.foreground, .22f) else mixOklab(c.borderStrong, c.surfaceMuted, .30f)
    val mutedInk = if (solid) mixOklab(c.background, c.foreground, .72f) else c.textSecondary
    val dividerInset = if (vertical) 10.dp else size.dividerInset

    val rects = remember { mutableStateMapOf<String, Rect>() }
    var hover by remember { mutableStateOf<String?>(null) }
    var pressed by remember { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    val active = hover ?: pressed ?: (if (menuOpen) MENU else null)
    val keys = items.map { it.id } + listOfNotNull(menu?.let { MENU })
    val activeIndex = active?.let { keys.indexOf(it) } ?: -1
    val inert = { key: String -> disabled || items.firstOrNull { it.id == key }?.disabled == true }

    // The travelling highlight: appears in place, then only moves between segments travel.
    val hx = remember { Animatable(0f) }; val hy = remember { Animatable(0f) }
    val hw = remember { Animatable(0f) }; val hh = remember { Animatable(0f) }
    val ha = remember { Animatable(0f) }
    val shown = remember { arrayOfNulls<String>(1) }
    val scope = rememberCoroutineScope()
    val target = active?.takeIf { !inert(it) }?.let { rects[it] }
    LaunchedEffect(active, target, reduced) {
        val fade = if (reduced) tween<Float>(ArcMotion.Duration.instant) else ArcMotion.tween(ArcMotion.Duration.fast)
        val values = listOf(hx, hy, hw, hh)
        val box = target?.let { listOf(it.left, it.top, it.width, it.height) }
        when {
            box == null -> { if (shown[0] != null) scope.launch { ha.animateTo(0f, fade) }; shown[0] = null }
            shown[0] == null || reduced -> {
                values.forEachIndexed { i, v -> scope.launch { v.snapTo(box[i]) } }
                scope.launch { ha.animateTo(1f, fade) }
                shown[0] = active
            }
            shown[0] != active -> {
                values.forEachIndexed { i, v -> scope.launch { v.animateTo(box[i], ArcMotion.Spring.snappy.spec()) } }
                scope.launch { ha.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.fast)) }
                shown[0] = active
            }
            // The segment resized under the highlight (a label morph): stay locked to it.
            else -> values.forEachIndexed { i, v ->
                if (kotlin.math.abs(v.targetValue - box[i]) < .01f) return@forEachIndexed
                scope.launch { if (v.isRunning) v.animateTo(box[i], ArcMotion.Spring.snappy.spec()) else v.snapTo(box[i]) }
            }
        }
    }
    val isPressedHighlight = pressed != null && pressed == active
    val highlightColor by animateCssColorAsState(
        if (isPressedHighlight) highlightPressed else highlight,
        if (reduced) snap() else ArcMotion.tween(if (isPressedHighlight) ArcMotion.Duration.instant else ArcMotion.Duration.fast),
    )

    // Labels collapse to icons when the row overflows, and come back once the full row fits again.
    var compact by remember { mutableStateOf(false) }
    val fullWidth = remember { floatArrayOf(0f, 0f) }
    val collapsible = collapseLabels && !vertical && items.any { it.icon != null && !it.iconOnly && it.content == null }

    // How far each segment's content spills past its end while a slot springs: the group's scrollWidth sees it.
    val spill = remember { mutableMapOf<String, Float>() }
    val shape = RoundedCornerShape(ArcRadius.control)
    val anchor = rememberAnchor()
    val hit = { p: Offset -> rects.entries.firstOrNull { it.value.contains(p) }?.key?.takeIf { !inert(it) } }

    val segments: @Composable () -> Unit = {
        items.forEachIndexed { i, item ->
            Segment(
                item, i, quiet = activeIndex >= 0 && (i == activeIndex || i == activeIndex + 1), size, vertical, compact,
                groupDisabled = disabled, divider = divider, dividerInset = dividerInset, ink = ink, reduced = reduced, spill = spill,
                modifier = Modifier.onPlaced { rects[item.id] = Rect(it.positionInParent(), Size(it.size.width.toFloat(), it.size.height.toFloat())) },
            )
        }
        if (menu != null) {
            val i = items.size
            val color by animateCssColorAsState(if (menuOpen) ink else mutedInk, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
            val turn by animateFloatAsState(if (menuOpen) 180f else 0f, if (reduced) snap() else tween(ArcMotion.Duration.spring, easing = ArcMotion.Ease.spring))
            val quietNow = activeIndex >= 0 && (i == activeIndex || i == activeIndex + 1)
            Box(
                Modifier.onPlaced { rects[MENU] = Rect(it.positionInParent(), Size(it.size.width.toFloat(), it.size.height.toFloat())) }
                    .then(if (vertical) Modifier.fillMaxWidth() else Modifier.width(size.height - 6.dp))
                    .height(size.height - 2.dp)
                    .divider(i > 0, quietNow, vertical, divider, dividerInset, reduced)
                    .then(anchor.modifier)
                    .then(if (disabled) Modifier else Modifier.radixTrigger { menuOpen = !menuOpen })
                    .semantics { contentDescription = menu.label; role = Role.Button },
                contentAlignment = Alignment.Center,
            ) { ArcIconView(ArcIcon.ChevronDown, Modifier.graphicsLayer { rotationZ = turn }, size = 16.dp, color = color, strokeWidth = 1.75f) }
        }
    }

    Box(
        modifier
            .alpha(if (disabled) .52f else 1f)
            .border(1.dp, if (solid) c.foreground else c.border, shape)
            .background(if (solid) c.foreground else c.surface, shape)
            .padding(1.dp)
            .semantics { contentDescription = label },
    ) {
        val content = Modifier
            .drawBehind {
                if (ha.value <= 0f) return@drawBehind
                val inset = Inset.toPx()
                val r = (ArcRadius.control - Inset - 1.dp).toPx()
                drawRoundRect(
                    highlightColor, Offset(hx.value + inset, hy.value + inset),
                    Size((hw.value - 2 * inset).coerceAtLeast(0f), (hh.value - 2 * inset).coerceAtLeast(0f)), CornerRadius(r), alpha = ha.value,
                )
            }
            .pointerInput(disabled) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        val ch = e.changes.firstOrNull() ?: continue
                        when (e.type) {
                            PointerEventType.Enter, PointerEventType.Move -> if (ch.type != PointerType.Touch) hover = hit(ch.position)
                            PointerEventType.Exit -> hover = null
                            PointerEventType.Press -> if (ch.type != PointerType.Mouse || e.buttons.isPrimaryPressed) pressed = hit(ch.position)
                            PointerEventType.Release -> pressed = null
                        }
                    }
                }
            }
        CompositionLocalProvider(LocalArcContentColor provides ink) {
            if (vertical) Column(content.width(IntrinsicSize.Max)) { segments() }
            else Layout(segments, content) { measurables, constraints ->
                val ps = measurables.map { it.measure(Constraints(maxHeight = constraints.maxHeight)) }
                val w = ps.sumOf { it.width }
                val available = constraints.maxWidth
                if (collapsible) {
                    var scroll = 0f; var x = 0f
                    ps.forEachIndexed { i, p -> scroll = maxOf(scroll, x + p.width + (spill[keys.getOrNull(i)] ?: 0f)); x += p.width }
                    val client = minOf(w, available)
                    if (!compact && scroll > client + 1) { fullWidth[0] = scroll + 2f; fullWidth[1] = available.toFloat(); compact = true }
                    else if (compact && available > fullWidth[1] && available >= fullWidth[0]) compact = false
                }
                val h = ps.maxOfOrNull { it.height } ?: 0
                layout(w.coerceAtMost(available), h) { var x = 0; ps.forEach { it.place(x, 0); x += it.width } }
            }
        }
    }
    if (menu != null) MenuPanel(menuOpen, { menuOpen = it }, anchor, menu.items, reduced, sideOffset = 6.dp, align = if (vertical) ArcAlign.Start else ArcAlign.End, alignShift = 1.dp, minWidth = 208.dp)
}

/** `.segment + .segment::before`: a hairline at the leading edge that fades where the highlight arrives. */
@Composable
private fun Modifier.divider(show: Boolean, quiet: Boolean, vertical: Boolean, color: Color, inset: Dp, reduced: Boolean): Modifier {
    if (!show) return this
    val a by animateFloatAsState(if (quiet) 0f else 1f, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    return drawWithContent {
        drawContent()
        if (a <= 0f) return@drawWithContent
        val px = 1.dp.toPx(); val half = .5.dp.toPx(); val ins = inset.toPx()
        if (vertical) drawRect(color, Offset(ins, -half), Size(this.size.width - 2 * ins, px), alpha = a)
        else drawRect(color, Offset(-half, ins), Size(px, this.size.height - 2 * ins), alpha = a)
    }
}

@Composable
private fun Segment(
    item: ArcButtonGroupItem,
    index: Int,
    quiet: Boolean,
    size: ArcButtonGroupSize,
    vertical: Boolean,
    compact: Boolean,
    groupDisabled: Boolean,
    divider: Color,
    dividerInset: Dp,
    ink: Color,
    reduced: Boolean,
    spill: MutableMap<String, Float>,
    modifier: Modifier,
) {
    val off = item.disabled || groupDisabled
    val source = remember { MutableInteractionSource() }
    val press by rememberPressScale(source, PressSpec.css(if (item.iconOnly) .9f else .97f, ArcMotion.Duration.instant), enabled = !off && !reduced)
    val collapsed = compact && item.icon != null && !item.iconOnly && item.content == null
    val square = item.iconOnly || collapsed
    val h = size.height - 2.dp
    Box(
        modifier
            .then(if (vertical) Modifier.fillMaxWidth() else Modifier)
            .then(if (square && !vertical) Modifier.width(h) else Modifier.widthIn(min = h))
            .height(h)
            .divider(index > 0, quiet, vertical, divider, dividerInset, reduced)
            .clickable(source, indication = null, enabled = !off, role = Role.Button, onClick = item.onSelect)
            .semantics { contentDescription = item.label }
            .then(if (square) Modifier else Modifier.padding(horizontal = size.padX)),
        contentAlignment = if (vertical && !square) Alignment.CenterStart else Alignment.Center,
    ) {
        Box(Modifier.graphicsLayer { scaleX = press; scaleY = press; alpha = if (item.disabled && !groupDisabled) .4f else 1f }) {
            SegmentContent(item, size, collapsed, ink, reduced) { over -> spill[item.id] = over }
        }
    }
}

/**
 * Every reserved label sits invisibly in the same cell, so the segment is as wide as its widest state and a new label
 * rises in from a soft blur while the old one lifts away. A label nobody reserved springs the slot to its width.
 */
@Composable
private fun SegmentContent(item: ArcButtonGroupItem, size: ArcButtonGroupSize, collapsed: Boolean, ink: Color, reduced: Boolean, onSpill: (Float) -> Unit) {
    val style = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium).copy(lineHeight = 1.em)
    val showLabel = !item.iconOnly && item.content == null && !collapsed
    // Collapsing hides the label without changing the key, as the web hides it with CSS.
    val key = "${item.icon?.name ?: ""}|${if (item.content != null) "\u0000content" else if (item.iconOnly) "" else item.label}"
    val sizers = if (!showLabel) emptyList() else (listOf(item.label) + item.reserve).distinct()
    @Composable fun Phase(text: String?, icon: ArcIcon?, mod: Modifier = Modifier) {
        Row(mod, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(size.gap)) {
            if (icon != null) ArcIconView(icon, size = 16.dp, color = ink, strokeWidth = 1.75f)
            if (item.content != null) item.content.invoke()
            else if (text != null && showLabel) ArcText(text, style = style, color = ink, maxLines = 1)
        }
    }
    MorphSlot(key, reduced, onSpill) {
        Box(contentAlignment = Alignment.Center) {
            sizers.forEach { t ->
                Row(Modifier.alpha(0f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(size.gap)) {
                    if (item.icon != null) Box(Modifier.size(16.dp))
                    ArcText(t, style = style, color = Color.Transparent, maxLines = 1)
                }
            }
            data class Shown(val key: String, val label: String?, val icon: ArcIcon?)
            PopSwap(Shown(key, item.label, item.icon), alignment = Alignment.Center, contentKey = { it.key }) { s ->
                val enter = if (reduced) MotionSpecs.all(tween(ArcMotion.Duration.instant)) else MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter))
                val exit = if (reduced) MotionSpecs.all(tween(ArcMotion.Duration.instant)) else MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast))
                val blur = if (reduced) 0.dp else ArcMotion.Blur.soft.dp
                Phase(
                    s.label, s.icon,
                    presence(
                        MotionFrame(alpha = 0f, y = if (reduced) 0.dp else 4.dp, blur = blur),
                        MotionFrame(alpha = 0f, y = if (reduced) 0.dp else (-3).dp, blur = blur),
                        enter, exit,
                    ),
                )
            }
        }
    }
}

/** Springs the slot to its content's width on the morph spring when [key] changes; other resizes jump. Clips while it moves. */
@Composable
private fun MorphSlot(key: String, reduced: Boolean, onSpill: (Float) -> Unit, content: @Composable () -> Unit) {
    val width = remember { Animatable(-1f) }
    val last = remember { arrayOf(key) }
    val armed = remember { booleanArrayOf(false) }
    if (last[0] != key) { last[0] = key; armed[0] = true }
    LaunchedEffect(key) { kotlinx.coroutines.delay(700); armed[0] = false }
    var morphing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Box(
        Modifier
            .layout { m, c ->
                val p = m.measure(c.copy(minWidth = 0))
                val t = p.width.toFloat()
                if (width.value < 0f || reduced || !armed[0]) {
                    if (width.targetValue != t || width.value < 0f) scope.launch { width.snapTo(t) }
                } else if (width.targetValue != t) {
                    morphing = true
                    scope.launch { width.animateTo(t, ArcMotion.Spring.morph.spec()); morphing = false }
                }
                val w = if (width.value < 0f) p.width else width.value.roundToInt()
                onSpill(((p.width - w) / 2f).coerceAtLeast(0f))
                layout(w, p.height) { p.place((w - p.width) / 2, 0) }
            }
            .drawWithContent {
                if (!morphing) drawContent()
                else {
                    val pad = 12.dp.toPx()
                    clipRect(-pad, -this.size.height / 2, this.size.width + pad, this.size.height * 1.5f) { this@drawWithContent.drawContent() }
                }
            },
    ) { content() }
}
