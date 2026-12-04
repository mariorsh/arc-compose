package arc.compose.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import arc.compose.color.animateCssColorAsState
import arc.compose.motion.ArcMotion
import arc.compose.motion.PopSwap
import arc.compose.overlay.DismissOnOutsidePress
import arc.compose.overlay.LocalOverlayHost
import arc.compose.overlay.Portal
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private fun options0(step: Int) = List((1440 + step - 1) / step) { i -> val m = i * step; "${pad2(m / 60)}:${pad2(m % 60)}" }
private fun pad2(v: Int) = v.toString().padStart(2, '0')
private fun toMinutes(v: String): Int { val p = v.split(":").mapNotNull { it.toIntOrNull() }; return if (p.size >= 2) p[0] * 60 + p[1] else 0 }

/**
 * Port of registry/components/time-picker. A field that opens a list of times centred on the current one. The shown time rolls like a
 * clock face: a later time rises from below, an earlier one drops from above.
 */
@Composable
fun ArcTimePicker(
    label: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    defaultValue: String = "09:00",
    onChange: ((String) -> Unit)? = null,
    description: String? = null,
    placeholder: String = "Select a time",
    minuteStep: Int = 15,
    use24h: Boolean = false,
    disabled: Boolean = false,
    defaultOpen: Boolean = false,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val host = LocalOverlayHost.current
    var internal by remember { mutableStateOf(defaultValue) }
    val selected = value ?: internal
    var open by remember { mutableStateOf(false) }
    var active by remember { mutableIntStateOf(-1) }
    LaunchedEffect(Unit) { if (defaultOpen) { val i = options0(minuteStep).indexOf(selected); active = if (i >= 0) i else 0; open = true } }
    val trigger = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var menu by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val dir = remember { arrayOf<Any>(selected, 1) }
    if (dir[0] != selected) { dir[1] = if (toMinutes(selected) >= toMinutes(dir[0] as String)) 1 else -1; dir[0] = selected }
    val direction = dir[1] as Int

    val options = remember(minuteStep) { options0(minuteStep) }
    fun display(raw: String): String {
        val m = toMinutes(raw); val h = m / 60; val mm = m % 60
        return if (use24h) "${pad2(h)}:${pad2(mm)}" else "${if (h % 12 == 0) 12 else h % 12}:${pad2(mm)} ${if (h < 12) "AM" else "PM"}"
    }
    fun choose(next: String) { if (value == null) internal = next; onChange?.invoke(next); open = false }
    fun openMenu() { val i = options.indexOf(selected); active = if (i >= 0) i else 0; open = true }
    if (open) DismissOnOutsidePress({ listOfNotNull(host?.boundsOf(menu), host?.boundsOf(trigger[0])) }) { open = false }

    val body = ArcTheme.fonts.body(ArcTextSize.sm)
    val em = with(density) { body.fontSize.toDp() }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ArcText(label, style = body.copy(fontWeight = FontWeight.Medium), color = c.foreground)
        PickerTrigger(
            ArcIcon.Clock3, open, disabled, display(selected), { if (open) open = false else openMenu() },
            Modifier.onGloballyPositioned { trigger[0] = it }.onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.Escape -> { open = false; true }
                    Key.Enter, Key.Spacebar, Key.NumPadEnter -> { if (open && active >= 0) choose(options[active]) else openMenu(); true }
                    Key.DirectionDown, Key.DirectionUp -> {
                        if (!open) openMenu() else active = (active + (if (e.key == Key.DirectionDown) 1 else -1) + options.size) % options.size
                        true
                    }
                    else -> false
                }
            },
            strokeWidth = 2f,
        ) {
            val style = body.copy(letterSpacing = 0.em, fontFeatureSettings = "tnum")
            PopSwap(selected.ifEmpty { null }, Modifier.weight(1f), Alignment.CenterStart) { v ->
                ArcText(v?.let { display(it) } ?: placeholder, valueRoll(direction, em, reduced, ArcMotion.Duration.fast), style = style,
                    color = if (v != null) c.foreground else c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (description != null) ArcText(description, style = ArcTheme.fonts.body(ArcTextSize.xs), color = c.textMuted)
    }

    val optionPx = with(density) { 36.dp.toPx() }
    // The selected time opens centred, already on the first frame.
    val initialScroll = with(density) { (5.dp.toPx() + active * optionPx - (248.dp.toPx() - optionPx) / 2).roundToInt().coerceAtLeast(0) }
    TimeMenu(open, initialScroll, { trigger[0] }, { menu = it }) { scroll, _ ->
        options.forEachIndexed { i, o ->
            TimeOption(display(o), o == selected, i == active, { if (active != i) active = i }) { choose(o) }
        }
        // Arrow keys keep the highlight in view.
        LaunchedEffect(active, open) {
            if (!open || active < 0) return@LaunchedEffect
            val top = with(density) { 5.dp.toPx() } + active * optionPx
            val view = scroll.viewportSize.toFloat()
            if (view <= 0f) return@LaunchedEffect
            if (top < scroll.value) scroll.scrollTo(top.roundToInt())
            else if (top + optionPx > scroll.value + view) scroll.scrollTo((top + optionPx - view).roundToInt())
        }
    }
}

/** A list menu under a field trigger, as wide as it: fades in, drops 6dp and grows from .97 on the snappy spring; leaves in 120ms. */
@Composable
internal fun TimeMenu(
    open: Boolean, initialScroll: Int, anchor: () -> LayoutCoordinates?, onPanel: (LayoutCoordinates) -> Unit,
    gap: androidx.compose.ui.unit.Dp = 6.dp, maxHeight: androidx.compose.ui.unit.Dp = 248.dp, springHeight: Boolean = false,
    content: @Composable (androidx.compose.foundation.ScrollState, Float) -> Unit,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val host = LocalOverlayHost.current
    val density = LocalDensity.current
    var mounted by remember { mutableStateOf(open) }
    val alpha = remember { Animatable(0f) }
    val y = remember { Animatable(0f) }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(open) {
        if (open) {
            mounted = true
            coroutineScope {
                if (reduced) { y.snapTo(0f); scale.snapTo(1f); alpha.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.instant)); return@coroutineScope }
                if (alpha.value == 0f) { y.snapTo(with(density) { (-6).dp.toPx() }); scale.snapTo(.97f) }
                launch { alpha.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.enter)) }
                launch { y.animateTo(0f, ArcMotion.Spring.snappy.spec()) }
                launch { scale.animateTo(1f, ArcMotion.Spring.snappy.spec()) }
            }
        } else if (mounted) {
            val t = tween<Float>(ArcMotion.Duration.instant, easing = ArcMotion.Ease.standard)
            coroutineScope {
                launch { alpha.animateTo(0f, t) }
                if (!reduced) { launch { y.animateTo(with(density) { (-4).dp.toPx() }, t) }; launch { scale.animateTo(.98f, t) } }
            }
            mounted = false
        }
    }
    if (!mounted) return
    val shape = RoundedCornerShape(ArcRadius.panel)
    val scroll = rememberScrollState(initialScroll)
    Portal(80f) {
        Box(Modifier.layout { m, cs ->
            val a = host?.boundsOf(anchor()) ?: Rect.Zero
            val p = m.measure(Constraints.fixedWidth(a.width.roundToInt().coerceAtLeast(0)))
            layout(cs.maxWidth, cs.maxHeight) { p.place(IntOffset(a.left.roundToInt(), (a.bottom + gap.toPx()).roundToInt())) }
        }) {
            Column(
                Modifier
                    .onGloballyPositioned(onPanel)
                    .graphicsLayer {
                        this.alpha = alpha.value; translationY = y.value; scaleX = scale.value; scaleY = scale.value
                        transformOrigin = TransformOrigin(.5f, 0f)
                    }
                    .boxShadow(ArcTheme.shadows.floating, shape)
                    .background(c.surfaceRaised, shape)
                    .border(1.dp, c.border, shape)
                    .padding(1.dp)
                    .then(if (springHeight) Modifier.springHeight() else Modifier)
                    .heightIn(max = maxHeight)
                    .verticalScroll(scroll)
                    .padding(5.dp),
            ) { content(scroll, with(density) { 36.dp.toPx() }) }
        }
    }
}

@Composable
private fun TimeOption(text: String, selected: Boolean, active: Boolean, onMove: () -> Unit, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val bg by animateCssColorAsState(if (active) c.surfaceMuted else c.surfaceMuted.copy(alpha = 0f), if (ArcTheme.reducedMotion) tween(0) else tween(80, easing = ArcMotion.Ease.standard))
    Row(
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 36.dp)
            .background(bg, RoundedCornerShape(ArcRadius.panel - 5.dp))
            .pointerInput(Unit) { awaitPointerEventScope { while (true) { val e = awaitPointerEvent(); if (e.type == PointerEventType.Move || e.type == PointerEventType.Enter) onMove() } } }
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { onClick() }
            .semantics { this.selected = selected }
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArcText(text, style = ArcTheme.fonts.body(ArcTextSize.sm).copy(letterSpacing = 0.em, fontFeatureSettings = "tnum"), color = c.foreground, maxLines = 1)
        if (selected) Box(Modifier.size(6.dp).background(c.foreground, CircleShape))
    }
}

/** Follows the content's height with the smooth spring, so filtering never snaps the menu. */
@Composable
private fun Modifier.springHeight(): Modifier {
    val reduced = ArcTheme.reducedMotion
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val h = remember { arc.compose.motion.SpringValue(-1f) }
    val last = remember { floatArrayOf(-1f) }
    return this.layout { m, cs ->
        val p = m.measure(cs.copy(minHeight = 0, maxHeight = Constraints.Infinity))
        val target = minOf(p.height, cs.maxHeight).toFloat()
        if (h.value < 0f || reduced) { h.jump(target); last[0] = target }
        else if (target != last[0]) { last[0] = target; h.animateTo(scope, target, ArcMotion.Spring.smooth.spec(.5f)) }
        val hh = h.value.roundToInt()
        layout(p.width, hh) { p.place(0, 0) }
    }.clipToBounds()
}
