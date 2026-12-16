package arc.compose.overlay

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.delayed
import arc.compose.motion.motionFrame
import arc.compose.motion.bleed
import arc.compose.motion.presence
import arc.compose.motion.springWidth
import arc.compose.motion.textSwap
import arc.compose.theme.ArcControlHeight
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow
import kotlinx.coroutines.launch

/** Radix triggers open on pointerdown for a mouse and on click for touch and pen. */
internal fun Modifier.radixTrigger(onToggle: () -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown()
        if (down.type == PointerType.Mouse) onToggle()
        else if (waitForUpOrCancellation() != null) onToggle()
    }
}

data class ArcMenuItem(
    val label: String,
    val onSelect: () -> Unit = {},
    val icon: ArcIcon? = null,
    val destructive: Boolean = false,
    val disabled: Boolean = false,
    val separatorBefore: Boolean = false,
)

/**
 * Port of registry/components/dropdown-menu. The menu grows from the trigger edge (offset toward it, scaled from the
 * anchor point) while its items fade in a beat apart; one highlight glides between items under the pointer on the snappy
 * spring. A new trigger label rises in while the trigger width springs to it.
 */
@Composable
fun ArcDropdownMenu(label: String, items: List<ArcMenuItem>, modifier: Modifier = Modifier, icon: ArcIcon? = null) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    var open by remember { mutableStateOf(false) }
    val anchor = rememberAnchor()
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val shape = RoundedCornerShape(ArcRadius.control)
    val bg by animateColorAsState(if (open || hovered) c.surfaceMuted else c.surface, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.instant))
    val border by animateColorAsState(if (open || hovered) c.borderStrong else c.border, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    val shadow by animateFloatAsState(if (hovered && !open) 1f else 0f, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    val chevron by animateFloatAsState(if (open) 180f else 0f, if (reduced) snap() else tween(ArcMotion.Duration.spring, easing = ArcMotion.Ease.spring))
    val style = ArcTheme.fonts.control(ArcTextSize.sm, FontWeight.Medium)
    Row(
        modifier.then(anchor.modifier).defaultMinSize(minHeight = ArcControlHeight.sm)
            .boxShadow(ArcTheme.shadows.resting.scaled(shadow), shape).background(bg, shape).border(1.dp, border, shape)
            .hoverable(source).radixTrigger { open = !open }.semantics { role = Role.DropdownList }
            .padding(horizontal = ArcSpace.s3 + 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ArcSpace.s2),
    ) {
        if (icon != null) ArcIconView(icon, size = 16.dp, color = c.textSecondary)
        Box(Modifier.springWidth(ArcMotion.Spring.morph.spec(), !reduced)) {
            PopSwap(label) { t -> ArcText(t, textSwap(with(density) { style.fontSize.toDp() }, reduced), style = style, color = c.foreground, maxLines = 1) }
        }
        ArcIconView(ArcIcon.ChevronDown, Modifier.graphicsLayer { rotationZ = chevron }, size = 15.dp, color = c.textMuted, strokeWidth = 1.8f)
    }
    MenuPanel(open, { open = it }, anchor, items, reduced)
}

/**
 * Dropdown panel anchored to a trigger the caller draws. Put [anchor]'s modifier on the trigger and toggle [open] from it.
 * The panel opens and closes with the same presence motion as [ArcDropdownMenu]'s own trigger, flips to stay on screen,
 * and closes on an outside press (the trigger itself excluded, so its own toggle wins) or when an item is chosen.
 */
@Composable
fun ArcDropdownMenu(
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    anchor: AnchorState,
    items: List<ArcMenuItem>,
    sideOffset: androidx.compose.ui.unit.Dp = 6.dp,
    align: ArcAlign = ArcAlign.End,
    minWidth: androidx.compose.ui.unit.Dp = 192.dp,
) = MenuPanel(open, onOpenChange, anchor, items, ArcTheme.reducedMotion, sideOffset, align, minWidth = minWidth)

@Composable
internal fun MenuPanel(open: Boolean, setOpen: (Boolean) -> Unit, anchor: AnchorState, items: List<ArcMenuItem>, reduced: Boolean, sideOffset: androidx.compose.ui.unit.Dp = 6.dp,
    align: ArcAlign = ArcAlign.End, alignShift: androidx.compose.ui.unit.Dp = 0.dp, minWidth: androidx.compose.ui.unit.Dp = 192.dp) {
    val c = ArcTheme.colors
    val density = LocalDensity.current
    var placedSide by remember { mutableStateOf(ArcSide.Bottom) }
    val d = with(density) { 5.dp.toPx() }
    val (fx, fy) = when (placedSide) { ArcSide.Bottom -> 0f to -d; ArcSide.Top -> 0f to d; ArcSide.Left -> d to 0f; ArcSide.Right -> -d to 0f }
    val motion = rememberFloatingMotion(
        open, FloatingFrame(0f, fx, fy, .97f), FloatingFrame(0f, fx * .5f, fy * .5f, .985f),
        ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.enter), tween(ArcMotion.Duration.spring, easing = ArcMotion.Ease.spring), ArcMotion.tween(130), reduced,
    )
    if (!motion.mounted && !open) return
    val host = LocalOverlayHost.current
    var panel by remember { mutableStateOf<LayoutCoordinates?>(null) }
    if (open) DismissOnOutsidePress({ listOfNotNull(host?.boundsOf(panel), host?.boundsOf(anchor.coordinates)) }) { setOpen(false) }
    val shape = RoundedCornerShape(ArcRadius.panel)
    val itemShape = RoundedCornerShape(ArcRadius.panel - 6.dp)
    // The highlight: glides between items under the pointer, jumps on first appearance.
    val rows = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }
    var hoveredIndex by remember { mutableStateOf<Int?>(null) }
    val hy = remember { Animatable(0f) }
    val hh = remember { Animatable(0f) }
    val ha = remember { Animatable(0f) }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(hoveredIndex) {
        val r = hoveredIndex?.let { rows[it] }
        if (r == null) { kotlinx.coroutines.delay(70); ha.animateTo(0f, tween(if (reduced) 0 else 80)); shown = false; return@LaunchedEffect }
        if (!shown || reduced) { hy.snapTo(r.first); hh.snapTo(r.second) } else { launch { hy.animateTo(r.first, ArcMotion.Spring.snappy.spec()) }; launch { hh.animateTo(r.second, ArcMotion.Spring.snappy.spec()) } }
        shown = true
        ha.animateTo(1f, tween(if (reduced) 0 else 80))
    }
    FloatingPanel(anchor, ArcSide.Bottom, align, sideOffset, 12.dp, z = 60f) { s, origin ->
        val shift = with(density) { alignShift.toPx() } * if (align == ArcAlign.Start) -1f else 1f
        placedSide = s
        Box(
            Modifier.onGloballyPositioned { panel = it }
                .graphicsLayer { alpha = motion.alpha.value; translationX = motion.x.value + shift; translationY = motion.y.value; scaleX = motion.scale.value; scaleY = motion.scale.value; transformOrigin = origin }
                .widthIn(min = minWidth).boxShadow(ArcTheme.shadows.floating, shape).background(c.surfaceRaised, shape).border(1.dp, c.border, shape).padding(5.dp + 1.dp),
        ) {
            val danger = hoveredIndex?.let { items.getOrNull(it)?.destructive } == true
            Box(Modifier.matchParentSize()) {
                Box(Modifier.fillMaxWidth().offset { IntOffset(0, hy.value.toInt()) }.height(with(density) { hh.value.toDp() }).graphicsLayer { alpha = ha.value }
                    .background(if (danger) mixOklab(c.danger, c.surface, .08f) else c.surfaceMuted, itemShape))
            }
            Column(Modifier.width(androidx.compose.foundation.layout.IntrinsicSize.Max)) {
                items.forEachIndexed { i, item ->
                    key(item.label) {
                        if (item.separatorBefore) Box(Modifier.padding(vertical = ArcSpace.s1).bleed(start = 4.dp, end = 4.dp).fillMaxWidth().height(1.dp).background(c.borderSubtle))
                        MenuRow(item, i, reduced, Modifier.onPlaced { rows[i] = it.positionInParent().y to it.size.height.toFloat() }, onHover = { h -> hoveredIndex = if (h) i else if (hoveredIndex == i) null else hoveredIndex }) {
                            item.onSelect(); setOpen(false)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuRow(item: ArcMenuItem, index: Int, reduced: Boolean, modifier: Modifier, onHover: (Boolean) -> Unit, onSelect: () -> Unit) {
    val c = ArcTheme.colors
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    LaunchedEffect(hovered) { if (!item.disabled) onHover(hovered) }
    // Items start 2dp toward the trigger and fade in, each a beat after the one above.
    val appear = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, delayed(minOf(index, 4) * 35, ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter))) }
    val color = if (item.destructive) c.danger else c.foreground
    Row(
        modifier.fillMaxWidth().defaultMinSize(minHeight = 36.dp)
            .motionFrame({ MotionFrame(alpha = appear.value * if (item.disabled) .45f else 1f, y = (-2f * (1f - appear.value)).dp) })
            .hoverable(source, !item.disabled)
            .then(if (item.disabled) Modifier else Modifier.radixTriggerUp(onSelect))
            .semantics { role = Role.Button }
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (item.icon != null) Box(Modifier.width(17.dp)) { ArcIconView(item.icon, size = 16.dp, color = if (item.destructive) c.danger else c.textSecondary) }
        ArcText(item.label, style = ArcTheme.fonts.body(ArcTextSize.sm), color = color, maxLines = 1)
    }
}

/** Menu items select on release, for every pointer type. */
private fun Modifier.radixTriggerUp(onSelect: () -> Unit) = pointerInput(Unit) {
    awaitEachGesture { awaitFirstDown(); if (waitForUpOrCancellation() != null) onSelect() }
}

data class ArcSelectOption(val value: String, val label: String, val disabled: Boolean = false)

/**
 * Port of registry/components/select. The shown value rolls the way the list moved (a later option rises from below);
 * the list grows from the trigger edge at the trigger's width, and the check settles in a beat after it opens.
 */
@Composable
fun ArcSelect(
    label: String,
    options: List<ArcSelectOption>,
    value: String?,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Select an option",
    description: String? = null,
    enabled: Boolean = true,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    var open by remember { mutableStateOf(false) }
    val anchor = rememberAnchor()
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val index = options.indexOfFirst { it.value == value }
    var previous by remember { mutableStateOf(index) }
    var direction by remember { mutableStateOf(1) }
    if (previous != index) { direction = if (index > previous) 1 else -1; previous = index }
    val shape = RoundedCornerShape(ArcRadius.control)
    val active = (hovered && enabled) || open
    val bg by animateColorAsState(if (active) c.surfaceMuted else c.surface, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    val border by animateColorAsState(if (active) c.borderStrong else c.border, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    val chevron by animateFloatAsState(if (open) 180f else 0f, if (reduced) snap() else tween(ArcMotion.Duration.spring, easing = ArcMotion.Ease.spring))
    val style = ArcTheme.fonts.control(ArcTextSize.sm, FontWeight.Normal)
    val em = with(density) { style.fontSize.toDp() }
    var triggerWidth by remember { mutableStateOf(0) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ArcSpace.s2)) {
        ArcText(label, style = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium), color = c.foreground)
        Row(
            Modifier.fillMaxWidth().then(anchor.modifier).onGloballyPositioned { triggerWidth = it.size.width }
                .graphicsLayer { alpha = if (enabled) 1f else .5f }.defaultMinSize(minHeight = ArcControlHeight.md)
                .background(bg, shape).border(1.dp, border, shape).hoverable(source, enabled)
                .then(if (enabled) Modifier.radixTrigger { open = !open } else Modifier).semantics { role = Role.DropdownList }
                .padding(horizontal = ArcSpace.s3 + 1.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ArcSpace.s3),
        ) {
            Box(Modifier.weight(1f)) {
                PopSwap(value) { v ->
                    val d = direction
                    val m = if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(tween(ArcMotion.Duration.instant)), MotionSpecs.all(tween(ArcMotion.Duration.instant)))
                    else presence(
                        MotionFrame(alpha = 0f, y = em * (.35f * d), blur = ArcMotion.Blur.soft.dp), MotionFrame(alpha = 0f, y = em * (-.3f * d), blur = ArcMotion.Blur.subtle.dp),
                        MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast)),
                    )
                    val text = options.firstOrNull { it.value == v }?.label
                    ArcText(text ?: placeholder, m, style = style, color = if (text == null) c.textMuted else c.foreground, maxLines = 1)
                }
            }
            ArcIconView(ArcIcon.ChevronDown, Modifier.graphicsLayer { rotationZ = chevron }, size = 16.dp, color = c.textMuted, strokeWidth = 1.75f)
        }
        if (description != null) ArcText(description, style = ArcTheme.fonts.body(ArcTextSize.xs), color = c.textMuted)
    }
    SelectPanel(open, { open = it }, anchor, options, value, triggerWidth, reduced) { onValueChange(it); open = false }
}

@Composable
private fun SelectPanel(open: Boolean, setOpen: (Boolean) -> Unit, anchor: AnchorState, options: List<ArcSelectOption>, value: String?, triggerWidth: Int, reduced: Boolean, onPick: (String) -> Unit) {
    val c = ArcTheme.colors
    val density = LocalDensity.current
    var placedSide by remember { mutableStateOf(ArcSide.Bottom) }
    val d = with(density) { 6.dp.toPx() }
    val fy = if (placedSide == ArcSide.Top) d else -d
    val motion = rememberFloatingMotion(
        open, FloatingFrame(0f, 0f, fy, .97f), FloatingFrame(0f, 0f, fy / 2, .98f),
        ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter), ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter), ArcMotion.tween(ArcMotion.Duration.instant), reduced,
    )
    if (!motion.mounted && !open) return
    val host = LocalOverlayHost.current
    var panel by remember { mutableStateOf<LayoutCoordinates?>(null) }
    if (open) DismissOnOutsidePress({ listOfNotNull(host?.boundsOf(panel), host?.boundsOf(anchor.coordinates)) }) { setOpen(false) }
    val shape = RoundedCornerShape(ArcRadius.control + 2.dp)
    FloatingPanel(anchor, ArcSide.Bottom, ArcAlign.Start, 4.dp, 12.dp, z = 100f) { s, origin ->
        placedSide = s
        Column(
            Modifier.onGloballyPositioned { panel = it }
                .graphicsLayer { alpha = motion.alpha.value; translationY = motion.y.value; scaleX = motion.scale.value; scaleY = motion.scale.value; transformOrigin = origin }
                .width(with(density) { triggerWidth.toDp() }).heightIn(max = 320.dp)
                .boxShadow(ArcTheme.shadows.floating, shape).background(c.surfaceRaised, shape).border(1.dp, c.border, shape)
                .padding(6.dp + 1.dp).padding(vertical = 2.dp).verticalScroll(rememberScrollState()),
        ) {
            options.forEach { o -> key(o.value) { SelectRow(o, o.value == value, reduced) { onPick(o.value) } } }
        }
    }
}

@Composable
private fun SelectRow(option: ArcSelectOption, selected: Boolean, reduced: Boolean, onPick: () -> Unit) {
    val c = ArcTheme.colors
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val bg by animateColorAsState(if (hovered && !option.disabled) c.surfaceMuted else c.surfaceMuted.copy(alpha = 0f), if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.instant))
    val shape = RoundedCornerShape(ArcRadius.control - 4.dp)
    Box(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = 36.dp).graphicsLayer { alpha = if (option.disabled) .45f else 1f }
            .background(bg, shape).hoverable(source, !option.disabled).then(if (option.disabled) Modifier else Modifier.radixTriggerUp(onPick))
            .semantics { role = Role.Button }.padding(start = 11.dp, end = 34.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        ArcText(option.label, style = ArcTheme.fonts.body(ArcTextSize.sm), color = c.foreground, maxLines = 1)
        if (selected) {
            val appear = remember { Animatable(if (reduced) 1f else 0f) }
            LaunchedEffect(Unit) { appear.animateTo(1f, delayed(40, ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter))) }
            // right: 10px, inside the 34px end padding.
            Box(Modifier.align(Alignment.CenterEnd).offset(x = 34.dp - 10.dp)) {
                ArcIconView(ArcIcon.Check, Modifier.motionFrame({ MotionFrame(alpha = appear.value, scale = .6f + .4f * appear.value, blur = (2f * (1f - appear.value)).dp) }), size = 16.dp, color = c.foreground, strokeWidth = 1.75f)
            }
        }
    }
}

