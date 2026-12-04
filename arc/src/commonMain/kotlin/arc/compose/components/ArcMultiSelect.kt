package arc.compose.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import arc.compose.color.animateCssColorAsState
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.PressSpec
import arc.compose.motion.SpringValue
import arc.compose.motion.motionFrame
import arc.compose.motion.presence
import arc.compose.motion.rememberPressScale
import arc.compose.overlay.DismissOnOutsidePress
import arc.compose.overlay.LocalOverlayHost
import arc.compose.theme.ArcControlHeight
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class ArcMultiSelectOption(val value: String, val label: String, val disabled: Boolean = false)

/** A chip's slot: its width opens and collapses on a spring so neighbours travel with it, while the chip grows in from .9 with a soft blur. */
private class ChipMotion(entering: Boolean) {
    val width = SpringValue(if (entering) 0f else 1f)
    val alpha = Animatable(if (entering) 0f else 1f)
    val scale = SpringValue(if (entering) .9f else 1f)
    val blur = Animatable(if (entering) ArcMotion.Blur.soft.toFloat() else 0f)
    var leaving = false
}

/**
 * Port of registry/components/multi-select. Picked options become chips whose slots spring open and closed, an overflow count rolls with
 * the direction it changes, each check draws itself, and a clear button pops in beside the chevron.
 */
@Composable
fun ArcMultiSelect(
    label: String,
    options: List<ArcMultiSelectOption>,
    modifier: Modifier = Modifier,
    value: List<String>? = null,
    defaultValue: List<String> = emptyList(),
    onValueChange: ((List<String>) -> Unit)? = null,
    placeholder: String = "Select options",
    description: String? = null,
    maxVisible: Int = 2,
    disabled: Boolean = false,
    defaultOpen: Boolean = false,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val host = LocalOverlayHost.current
    val scope = rememberCoroutineScope()
    var internal by remember { mutableStateOf(defaultValue) }
    val selected = value ?: internal
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (defaultOpen) open = true }
    var active by remember { mutableIntStateOf(-1) }
    if (!open && active != -1) active = -1
    val trigger = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var menu by remember { mutableStateOf<LayoutCoordinates?>(null) }
    fun labelFor(v: String) = options.find { it.value == v }?.label ?: v
    val visible = selected.take(maxVisible)
    val remaining = maxOf(0, selected.size - visible.size)
    val countDir = remember { intArrayOf(remaining, 1) }
    if (countDir[0] != remaining) { countDir[1] = if (remaining > countDir[0]) 1 else -1; countDir[0] = remaining }

    fun update(next: List<String>) { if (value == null) internal = next; onValueChange?.invoke(next) }
    fun toggle(o: ArcMultiSelectOption) { if (disabled || o.disabled) return; update(if (o.value in selected) selected - o.value else selected + o.value) }
    fun clear() { update(emptyList()); open = false }
    val enabledIdx = options.indices.filter { !options[it].disabled }
    if (open) DismissOnOutsidePress({ listOfNotNull(host?.boundsOf(menu), host?.boundsOf(trigger[0])) }) { open = false }

    // Slots present now, plus the ones still closing. "+more" is one more slot.
    val keys = visible + (if (remaining > 0) listOf("\u0000more") else emptyList())
    val motions = remember { mutableMapOf<String, ChipMotion>() }
    val order = remember { mutableStateListOf<String>().apply { addAll(keys) } }
    val first = remember { booleanArrayOf(true) }
    keys.forEach { k -> val m = motions[k]; if (m == null) motions[k] = ChipMotion(!first[0] && !reduced) else if (m.leaving) { m.leaving = false } }
    // Leaving slots keep their place in the row until they have closed.
    run {
        val merged = mutableListOf<String>()
        var ki = 0
        for (k in order) {
            if (k in keys) { while (ki < keys.size && keys[ki] != k) { if (keys[ki] !in merged) merged.add(keys[ki]); ki++ }; if (k !in merged) merged.add(k); ki++ }
            else if (motions[k] != null) merged.add(k)
        }
        while (ki < keys.size) { if (keys[ki] !in merged) merged.add(keys[ki]); ki++ }
        if (merged != order.toList()) { order.clear(); order.addAll(merged) }
    }
    first[0] = false
    SideEffect {
        order.forEach { k ->
            val m = motions[k] ?: return@forEach
            if (k in keys) {
                if (m.width.value < 1f || m.alpha.value < 1f) {
                    if (reduced) { m.width.jump(1f); scope.launch { m.alpha.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.instant)) } }
                    else if (!m.alpha.isRunning || m.alpha.targetValue != 1f) {
                        m.width.animateTo(scope, 1f, ArcMotion.Spring.smooth.spec(.001f))
                        scope.launch { m.alpha.animateTo(1f, tween(ArcMotion.Duration.fast, easing = ArcMotion.Ease.enter)) }
                        m.scale.animateTo(scope, 1f, ArcMotion.Spring.snappy.spec(.001f))
                        scope.launch { m.blur.animateTo(0f, tween(ArcMotion.Duration.standard, easing = ArcMotion.Ease.enter)) }
                    }
                }
            } else if (!m.leaving) {
                m.leaving = true
                val t = tween<Float>(ArcMotion.Duration.instant, easing = ArcMotion.Ease.standard)
                scope.launch { m.alpha.animateTo(0f, t) }
                if (!reduced) { m.scale.animateTo(scope, .9f, t); scope.launch { m.blur.animateTo(ArcMotion.Blur.subtle.toFloat(), t) } }
                if (reduced) m.width.jump(0f) else m.width.animateTo(scope, 0f, ArcMotion.Spring.smooth.spec(.001f))
                scope.launch {
                    while (m.width.isAnimating || m.alpha.isRunning) androidx.compose.runtime.withFrameNanos { }
                    if (m.leaving) { motions.remove(k); order.remove(k) }
                }
            }
        }
    }

    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val pressed by src.collectIsPressedAsState()
    val lit = !disabled && (hovered || pressed || open)
    val fast = if (reduced) tween<Float>(0) else ArcMotion.tween(ArcMotion.Duration.fast)
    val edge by animateCssColorAsState(if (lit) c.borderStrong else c.border, fast)
    val bg by animateCssColorAsState(if (lit) c.surfaceMuted else c.surface, fast)
    val chipBg by animateCssColorAsState(if (!disabled && (hovered || open)) c.surface else c.surfaceMuted, fast)
    val turn by animateFloatAsState(if (open) 180f else 0f, if (reduced) tween(0) else tween(ArcMotion.Duration.spring, easing = ArcMotion.Ease.spring))
    val shape = RoundedCornerShape(ArcRadius.control)
    val body = ArcTheme.fonts.body(ArcTextSize.sm)
    val xs = ArcTheme.fonts.body(ArcTextSize.xs).copy(letterSpacing = 0.em)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ArcText(label, style = body.copy(fontWeight = FontWeight.Medium), color = c.foreground)
        Box(Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = ArcControlHeight.md)
                    .onGloballyPositioned { trigger[0] = it }
                    .alpha(if (disabled) .5f else 1f)
                    .background(bg, shape)
                    .border(1.dp, edge, shape)
                    .hoverable(src, !disabled)
                    .clickable(src, null, enabled = !disabled, role = Role.Button) { open = !open }
                    .semantics { contentDescription = "$label: ${if (selected.isEmpty()) placeholder else selected.joinToString(", ") { labelFor(it) }}" }
                    .onPreviewKeyEvent { e ->
                        if (disabled || e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (e.key) {
                            Key.Enter, Key.NumPadEnter, Key.Spacebar -> { if (e.key != Key.Spacebar && open && active >= 0) toggle(options[active]) else open = !open; true }
                            Key.Escape -> { open = false; true }
                            Key.DirectionDown, Key.DirectionUp -> {
                                if (enabledIdx.isEmpty()) return@onPreviewKeyEvent false
                                open = true
                                val cur = enabledIdx.indexOf(active); val down = e.key == Key.DirectionDown
                                val next = if (cur < 0) (if (down) 0 else enabledIdx.size - 1) else if (down) (cur + 1) % enabledIdx.size else (cur - 1 + enabledIdx.size) % enabledIdx.size
                                active = enabledIdx[next]; true
                            }
                            else -> false
                        }
                    }
                    .padding(start = 13.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f).defaultMinSize(minHeight = 26.dp).clipToBounds(), contentAlignment = Alignment.CenterStart) {
                    // The placeholder sits outside the flow, so the first chip opens its slot from the leading edge.
                    PopSwap(selected.isEmpty(), Modifier.matchParentSize(), Alignment.CenterStart) { empty ->
                        if (empty) Box(Modifier.fillMaxWidth().then(presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant, ArcMotion.Ease.motionEaseInOut)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant, ArcMotion.Ease.motionEaseInOut)))), contentAlignment = Alignment.CenterStart) {
                            ArcText(placeholder, style = body.copy(letterSpacing = 0.em), color = c.textMuted, maxLines = 1, overflow = TextOverflow.Clip)
                        } else Box(Modifier.fillMaxWidth())
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        order.forEach { k ->
                            key(k) {
                                val m = motions[k] ?: ChipMotion(false)
                                Box(
                                    Modifier
                                        .layout { mm, cs ->
                                            val p = mm.measure(Constraints())
                                            val w = (p.width * m.width.value).roundToInt().coerceAtLeast(0)
                                            layout(w, p.height) { p.place(0, 0) }
                                        }
                                        .clipToBounds()
                                        .graphicsLayer { alpha = m.alpha.value },
                                ) {
                                    Box(
                                        Modifier
                                            .padding(end = 5.dp)
                                            .motionFrame({ MotionFrame(scale = m.scale.value, blur = m.blur.value.dp) })
                                            .widthIn(max = 144.dp)
                                            .background(chipBg, CircleShape)
                                            .border(1.dp, c.borderSubtle, CircleShape)
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                    ) {
                                        if (k == "\u0000more") Row {
                                            ArcText("+", style = xs.copy(fontFeatureSettings = "tnum"), color = c.textSecondary, maxLines = 1)
                                            val em = with(density) { xs.fontSize.toDp() }
                                            PopSwap(remaining.coerceAtLeast(1)) { n ->
                                                val d = countDir[1]
                                                val roll = if (reduced) Modifier else presence(
                                                    MotionFrame(alpha = 0f, y = em * (.5f * d), blur = ArcMotion.Blur.subtle.dp),
                                                    MotionFrame(alpha = 0f, y = em * (-.5f * d), blur = ArcMotion.Blur.subtle.dp),
                                                    MotionSpecs.all(tween(ArcMotion.Duration.standard, easing = ArcMotion.Ease.enter)),
                                                    MotionSpecs.all(tween(ArcMotion.Duration.instant, easing = ArcMotion.Ease.standard)),
                                                )
                                                ArcText("$n", roll, style = xs.copy(fontFeatureSettings = "tnum"), color = c.textSecondary, maxLines = 1)
                                            }
                                        } else ArcText(labelFor(k), style = xs, color = c.foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
                ArcIconView(
                    ArcIcon.ChevronDown,
                    Modifier.padding(start = if (selected.isNotEmpty()) 26.dp else 0.dp).graphicsLayer { rotationZ = turn },
                    size = 16.dp, color = c.textMuted,
                )
            }
            ClearButton(selected.isNotEmpty() && !disabled, Modifier.align(Alignment.CenterEnd).padding(end = 36.dp)) { clear() }
        }
        if (description != null) ArcText(description, style = ArcTheme.fonts.body(ArcTextSize.xs), color = c.textMuted)
    }

    TimeMenu(open, 0, { trigger[0] }, { menu = it }, gap = 8.dp, maxHeight = 10000.dp) { _, _ ->
        options.forEachIndexed { i, o ->
            MultiOption(o.label, o.value in selected, i == active, o.disabled, { if (active != i) active = i }) { toggle(o) }
        }
    }
}

@Composable
private fun ClearButton(shown: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val scope = rememberCoroutineScope()
    var mounted by remember { mutableStateOf(shown) }
    val alpha = remember { Animatable(if (shown) 1f else 0f) }
    val scale = remember { SpringValue(if (shown) 1f else .6f) }
    val blur = remember { Animatable(0f) }
    LaunchedEffect(shown) {
        if (shown) {
            mounted = true
            if (alpha.value == 0f && !reduced) { scale.jump(.6f); blur.snapTo(ArcMotion.Blur.subtle.toFloat()) }
            scope.launch { alpha.animateTo(1f, ArcMotion.tween(if (reduced) ArcMotion.Duration.instant else ArcMotion.Duration.fast, ArcMotion.Ease.motionEaseInOut)) }
            if (!reduced) { scale.animateTo(scope, 1f, ArcMotion.Spring.snappy.spec(.001f)); scope.launch { blur.animateTo(0f, ArcMotion.Spring.snappy.spec(.001f)) } }
        } else if (mounted) {
            val t = tween<Float>(ArcMotion.Duration.instant, easing = ArcMotion.Ease.standard)
            if (!reduced) { scale.animateTo(scope, .6f, t); scope.launch { blur.animateTo(ArcMotion.Blur.subtle.toFloat(), t) } }
            alpha.animateTo(0f, t)
            mounted = false
        }
    }
    if (!mounted) return
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val press by rememberPressScale(src, PressSpec.motion(.96f))
    val fast = ArcMotion.tween<Float>(ArcMotion.Duration.fast)
    val bg by animateCssColorAsState(if (hovered) c.surface else c.surface.copy(alpha = 0f), fast)
    val fg by animateCssColorAsState(if (hovered) c.foreground else c.textMuted, fast)
    Box(
        modifier
            .motionFrame({ MotionFrame(alpha = alpha.value, scale = scale.value * press, blur = blur.value.dp) })
            .size(22.dp)
            .background(bg, CircleShape)
            .hoverable(src)
            .clickable(src, null, role = Role.Button) { onClick() }
            .semantics { contentDescription = "Clear selections" },
        contentAlignment = Alignment.Center,
    ) { ArcIconView(ArcIcon.X, size = 14.dp, color = fg) }
}

@Composable
private fun MultiOption(text: String, checked: Boolean, active: Boolean, disabled: Boolean, onMove: () -> Unit, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val bg by animateCssColorAsState(if (active) c.surfaceMuted else c.surfaceMuted.copy(alpha = 0f), if (reduced) tween(0) else tween(80, easing = ArcMotion.Ease.standard))
    // The check draws itself when picked and retracts when removed.
    val draw = remember { Animatable(if (checked) 1f else 0f) }
    val fade = remember { Animatable(if (checked) 1f else 0f) }
    LaunchedEffect(checked) {
        val to = if (checked) 1f else 0f
        launch { fade.animateTo(to, ArcMotion.tween(ArcMotion.Duration.instant, ArcMotion.Ease.motionEaseInOut)) }
        if (reduced) draw.snapTo(1f) else draw.animateTo(to, tween(ArcMotion.Duration.standard, easing = ArcMotion.Ease.enter))
    }
    val ink = c.foreground
    Row(
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 38.dp)
            .alpha(if (disabled) .42f else 1f)
            .background(bg, RoundedCornerShape(ArcRadius.panel - 5.dp))
            .pointerInput(Unit) { awaitPointerEventScope { while (true) { val e = awaitPointerEvent(); if (e.type == PointerEventType.Move || e.type == PointerEventType.Enter) onMove() } } }
            .clickable(remember { MutableInteractionSource() }, null, enabled = !disabled, role = Role.Checkbox) { onClick() }
            .semantics { selected = checked }
            .padding(horizontal = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArcText(text, Modifier.weight(1f), style = ArcTheme.fonts.body(ArcTextSize.sm).copy(letterSpacing = 0.em), color = c.foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.size(16.dp).drawBehind {
            if (fade.value <= 0f || draw.value <= 0f) return@drawBehind
            val k = size.width / 24f
            val path = Path().apply { moveTo(4f * k, 12.5f * k); lineTo(9f * k, 17.5f * k); lineTo(20f * k, 6.5f * k) }
            val pm = PathMeasure().apply { setPath(path, false) }
            val part = Path(); pm.getSegment(0f, pm.length * draw.value, part, true)
            drawPath(part, ink.copy(alpha = ink.alpha * fade.value), style = Stroke(1.75f * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
        })
    }
}
