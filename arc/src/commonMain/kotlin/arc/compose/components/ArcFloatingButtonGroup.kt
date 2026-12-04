package arc.compose.components

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import arc.compose.color.animateCssColorAsState
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.LocalArcReducedMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.SpringValue
import arc.compose.motion.presence
import arc.compose.overlay.ArcSide
import arc.compose.overlay.ArcTooltip
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow

enum class ArcFloatingButtonGroupVariant { Muted, Floating }
enum class ArcFloatingButtonGroupOrientation { Horizontal, Vertical }

enum class ArcFloatingButtonGroupSize(val height: Dp, val pad: Dp, val gap: Dp, val padX: Dp, val outer: Dp, val text: TextUnit) {
    Sm(30.dp, 3.dp, 3.dp, 10.dp, ArcRadius.control - 3.dp, ArcTextSize.xs),
    Md(36.dp, 4.dp, 4.dp, 12.dp, ArcRadius.control, ArcTextSize.sm),
}

sealed interface ArcFloatingButtonGroupItem

/**
 * One action. [iconOnly] moves the label into a tooltip; [pressed] marks a mode that is on (a quiet tint while on);
 * [shortcut] is a hint in the tooltip; [reserveLabels] are other labels it can switch to, so a change never resizes it.
 */
@Immutable
data class ArcFloatingButtonGroupAction(
    val id: String,
    val label: String,
    val icon: ArcIcon? = null,
    val iconOnly: Boolean? = null,
    val onSelect: (() -> Unit)? = null,
    val disabled: Boolean = false,
    val pressed: Boolean? = null,
    val shortcut: String? = null,
    val reserveLabels: List<String> = emptyList(),
) : ArcFloatingButtonGroupItem

@Immutable
data class ArcFloatingButtonGroupSeparator(val id: String? = null) : ArcFloatingButtonGroupItem

/**
 * Separate soft buttons in a quiet tray. One shared highlight morphs, in position and size, to whichever button the
 * pointer is on, fades when the pointer leaves the tray, and settles darker in place while a button is pressed.
 */
@Composable
fun ArcFloatingButtonGroup(
    items: List<ArcFloatingButtonGroupItem>,
    label: String,
    modifier: Modifier = Modifier,
    variant: ArcFloatingButtonGroupVariant = ArcFloatingButtonGroupVariant.Muted,
    size: ArcFloatingButtonGroupSize = ArcFloatingButtonGroupSize.Md,
    orientation: ArcFloatingButtonGroupOrientation = ArcFloatingButtonGroupOrientation.Horizontal,
    iconOnly: Boolean = false,
    tooltipSide: ArcSide? = null,
    onAction: ((String) -> Unit)? = null,
) {
    val c = ArcTheme.colors
    val reduced = LocalArcReducedMotion.current
    val scope = rememberCoroutineScope()
    val dark = c.isDark
    val vertical = orientation == ArcFloatingButtonGroupOrientation.Vertical
    val side = tooltipSide ?: if (vertical) ArcSide.Right else ArcSide.Top

    val actions = items.filterIsInstance<ArcFloatingButtonGroupAction>()
    val byId = actions.associateBy { it.id }
    var hoverId by remember { mutableStateOf<String?>(null) }
    var pressing by remember { mutableStateOf(false) }
    fun enabled(id: String?) = id != null && byId[id]?.disabled == false
    val activeId = if (enabled(hoverId)) hoverId else null

    /* The highlight lives in spring values, so moving it never recomposes the buttons. */
    val rects = remember { mutableStateMapOf<String, Rect>() }
    val hx = remember { SpringValue(0f) }
    val hy = remember { SpringValue(0f) }
    val hw = remember { SpringValue(0f) }
    val hh = remember { SpringValue(0f) }
    val ho = remember { SpringValue(0f) }
    val hs = remember { SpringValue(1f) }
    val traveling = remember { booleanArrayOf(false) }
    val pressingNow by rememberUpdatedState(pressing)

    val target = activeId?.let { rects[it] }
    LaunchedEffect(activeId, target) {
        if (activeId == null || target == null) {
            ho.animateTo(scope, 0f, tween(if (reduced) ArcMotion.Duration.instant else ArcMotion.Duration.standard, easing = ArcMotion.Ease.standard))
            return@LaunchedEffect
        }
        val visible = ho.value > .15f
        val travel = !reduced && visible
        if (travel) {
            traveling[0] = true
            val spec = ArcMotion.Spring.morph.spec<Float>()
            hx.animateTo(scope, target.left, spec); hy.animateTo(scope, target.top, spec)
            hw.animateTo(scope, target.width, spec); hh.animateTo(scope, target.height, spec)
        } else {
            traveling[0] = false
            hx.jump(target.left); hy.jump(target.top); hw.jump(target.width); hh.jump(target.height)
            if (!visible && !reduced) { hs.jump(.94f); hs.animateTo(scope, if (pressingNow) .965f else 1f, ArcMotion.Spring.snappy.spec()) }
        }
        if (ho.value != 1f) ho.animateTo(scope, 1f, tween(if (reduced) ArcMotion.Duration.instant else ArcMotion.Duration.fast, easing = ArcMotion.Ease.standard))
    }
    LaunchedEffect(pressing, activeId) {
        if (reduced) hs.jump(if (pressing && activeId != null) .965f else 1f)
        else hs.animateTo(scope, if (pressing && activeId != null) .965f else 1f, ArcMotion.Spring.snappy.spec())
    }

    val highlightBase = mixOklab(c.foreground, Color.Transparent, if (dark) .09f else .07f)
    val highlightPress = mixOklab(c.foreground, Color.Transparent, if (dark) .15f else .12f)
    val highlightColor by animateCssColorAsState(
        if (pressing && activeId != null) highlightPress else highlightBase,
        tween(if (pressing && activeId != null) ArcMotion.Duration.instant else ArcMotion.Duration.fast, easing = ArcMotion.Ease.standard),
    )
    val onTint = mixOklab(c.controlOn, Color.Transparent, if (dark) .16f else .12f)
    val radius = size.outer - size.pad - 1.dp
    val trayShape = RoundedCornerShape(size.outer)
    val floating = variant == ArcFloatingButtonGroupVariant.Floating
    val trayBg = if (floating) c.surfaceRaised else mixOklab(c.foreground, Color.Transparent, if (dark) .06f else .045f)
    val trayEdge = if (floating) c.border else mixOklab(c.foreground, Color.Transparent, if (dark) .05f else .03f)
    val trayCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }

    val trayModifier = modifier
        .then(if (floating) Modifier.boxShadow(ArcTheme.shadows.floating, trayShape) else Modifier)
        .background(trayBg, trayShape)
        .border(1.dp, trayEdge, trayShape)
        .onPlaced { trayCoords[0] = it }
        .semantics { contentDescription = label }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val e = awaitPointerEvent(PointerEventPass.Initial)
                    if (e.type == PointerEventType.Exit) { hoverId = null; pressing = false }
                }
            }
        }
        .drawBehind {
            // Pressed-mode tints first, then the one moving highlight above them; the content draws on top.
            val r = CornerRadius(radius.toPx())
            actions.forEach { a -> if (a.pressed == true) rects[a.id]?.let { drawRoundRect(onTint, it.topLeft, it.size, r) } }
            if (ho.value > 0f) {
                val s = hs.value
                val tl = Offset(hx.value, hy.value)
                val sz = Size(hw.value, hh.value)
                scale(s, s, pivot = Offset(tl.x + sz.width / 2, tl.y + sz.height / 2)) {
                    drawRoundRect(highlightColor.copy(alpha = highlightColor.alpha * ho.value), tl, sz, r)
                }
            }
        }
        .padding(1.dp + size.pad)

    @Composable
    fun Items() {
        items.forEachIndexed { position, item ->
            when (item) {
                is ArcFloatingButtonGroupSeparator -> key(item.id ?: "separator-$position") {
                    val rule = mixOklab(c.foreground, Color.Transparent, .12f)
                    if (vertical) Box(Modifier.fillMaxWidth().padding(vertical = 2.dp), contentAlignment = Alignment.Center) { Box(Modifier.width(size.height * .5f).height(1.dp).background(rule, RoundedCornerShape(1.dp))) }
                    else Box(Modifier.padding(horizontal = 2.dp).width(1.dp).height(size.height * .5f).background(rule, RoundedCornerShape(1.dp)))
                }
                is ArcFloatingButtonGroupAction -> key(item.id) {
                    val itemIconOnly = item.icon != null && (item.iconOnly ?: iconOnly)
                    val content: @Composable (Modifier) -> Unit = { tipModifier ->
                        FloatingItem(
                            item, itemIconOnly, size, vertical, active = activeId == item.id, reduced = reduced,
                            modifier = tipModifier,
                            onRect = { rects[item.id] = it },
                            trayCoords = { trayCoords[0] },
                            onHover = { hoverId = item.id },
                            onPressChange = { down -> if (down) { hoverId = item.id; pressing = true } else pressing = false },
                            onClick = { item.onSelect?.invoke(); onAction?.invoke(item.id) },
                        )
                    }
                    if (itemIconOnly || item.shortcut != null) ArcTooltip(item.label, side = side, shortcut = item.shortcut) { m -> content(m) }
                    else content(Modifier)
                }
            }
        }
    }

    if (vertical) Column(trayModifier.width(IntrinsicSize.Max).widthIn(min = size.height), verticalArrangement = Arrangement.spacedBy(size.gap)) { Items() }
    else Row(trayModifier, horizontalArrangement = Arrangement.spacedBy(size.gap), verticalAlignment = Alignment.CenterVertically) { Items() }
}

@Composable
private fun FloatingItem(
    item: ArcFloatingButtonGroupAction,
    iconOnly: Boolean,
    size: ArcFloatingButtonGroupSize,
    vertical: Boolean,
    active: Boolean,
    reduced: Boolean,
    modifier: Modifier,
    onRect: (Rect) -> Unit,
    trayCoords: () -> LayoutCoordinates?,
    onHover: () -> Unit,
    onPressChange: (Boolean) -> Unit,
    onClick: () -> Unit,
) {
    val c = ArcTheme.colors
    val ink by animateCssColorAsState(
        when {
            item.disabled -> c.textMuted
            active || item.pressed == true -> c.foreground
            else -> c.textSecondary
        },
        if (reduced) tween(ArcMotion.Duration.instant) else ArcMotion.tween(ArcMotion.Duration.fast),
    )
    val font = ArcTheme.fonts.control(size.text, FontWeight.Medium)
    val latestHover by rememberUpdatedState(onHover)
    val latestPress by rememberUpdatedState(onPressChange)
    val latestClick by rememberUpdatedState(onClick)
    val padStart = if (iconOnly) 0.dp else if (item.icon != null) size.padX - 2.dp else size.padX
    val padEnd = if (iconOnly) 0.dp else size.padX

    Box(
        modifier
            .then(if (iconOnly) Modifier.size(size.height) else Modifier.height(size.height).widthIn(min = size.height))
            .then(if (vertical && !iconOnly) Modifier.fillMaxWidth() else Modifier)
            .onPlaced { coords ->
                val tray = trayCoords() ?: return@onPlaced
                if (!tray.isAttached || !coords.isAttached) return@onPlaced
                val p = tray.localPositionOf(coords, Offset.Zero)
                onRect(Rect(p, Size(coords.size.width.toFloat(), coords.size.height.toFloat())))
            }
            .alpha(if (item.disabled) .5f else 1f)
            .semantics { role = Role.Button; contentDescription = item.label }
            .pointerInput(item.disabled) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        val ch = e.changes.firstOrNull() ?: continue
                        if ((e.type == PointerEventType.Move || e.type == PointerEventType.Enter) && ch.type != PointerType.Touch) latestHover()
                        if (e.type == PointerEventType.Exit) latestPress(false)
                    }
                }
            }
            .pointerInput(item.disabled) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (item.disabled) return@awaitEachGesture
                    latestPress(true)
                    val up = waitForUpOrCancellation(PointerEventPass.Initial)
                    latestPress(false)
                    if (up != null) latestClick()
                }
            }
            .padding(start = padStart, end = padEnd),
        contentAlignment = if (vertical && !iconOnly) Alignment.CenterStart else Alignment.Center,
    ) {
        // Ghosts of every label hold the slot at the widest one, so a label change never resizes anything.
        val ghosts = if (iconOnly) emptyList() else (listOf(item.label) + item.reserveLabels).distinct()
        ghosts.forEach { text ->
            Row(Modifier.alpha(0f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (item.icon != null) Box(Modifier.size(16.dp))
                ArcText(text, style = font, maxLines = 1)
            }
        }
        PopSwap(item.label, alignment = if (vertical && !iconOnly) Alignment.CenterStart else Alignment.Center) { text ->
            val m = presence(
                MotionFrame(alpha = 0f, y = if (reduced) 0.dp else 4.dp, blur = if (reduced) 0.dp else ArcMotion.Blur.soft.dp),
                MotionFrame(alpha = 0f, y = if (reduced) 0.dp else (-3).dp, blur = if (reduced) 0.dp else ArcMotion.Blur.soft.dp),
                MotionSpecs.all(tween(if (reduced) ArcMotion.Duration.instant else ArcMotion.Duration.standard, easing = ArcMotion.Ease.enter)),
                MotionSpecs.all(tween(if (reduced) ArcMotion.Duration.instant else ArcMotion.Duration.fast, easing = ArcMotion.Ease.standard)),
            )
            Row(m, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (item.icon != null) ArcIconView(item.icon, size = 16.dp, color = ink, strokeWidth = 1.75f)
                if (!iconOnly) ArcText(text, style = font, color = ink, maxLines = 1)
            }
        }
    }
}
