package arc.compose.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import arc.compose.color.animateCssColorAsState
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.PressSpec
import arc.compose.motion.SpringValue
import arc.compose.motion.motionFrame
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

data class ArcComboboxOption(val value: String, val label: String, val disabled: Boolean = false, val keywords: List<String> = emptyList())

/**
 * Port of registry/components/combobox. A search field over a list: the menu follows the filtered height on a spring, the chosen label
 * rises into the field with a soft blur, and while searching the chosen label stays as muted placeholder copy.
 */
@Composable
fun ArcCombobox(
    label: String,
    options: List<ArcComboboxOption>,
    modifier: Modifier = Modifier,
    value: String? = null,
    defaultValue: String = "",
    onValueChange: ((String) -> Unit)? = null,
    description: String? = null,
    placeholder: String = "Search or select…",
    emptyMessage: String = "No matches found",
    disabled: Boolean = false,
    defaultOpen: Boolean = false,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val host = LocalOverlayHost.current
    val scope = rememberCoroutineScope()
    var internal by remember { mutableStateOf(defaultValue) }
    val selectedValue = value ?: internal
    val selectedOption = options.find { it.value == selectedValue }
    var open by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf(TextFieldValue("")) }
    var active by remember { mutableIntStateOf(-1) }
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val control = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var menu by remember { mutableStateOf<LayoutCoordinates?>(null) }
    LaunchedEffect(Unit) { if (defaultOpen) runCatching { focus.requestFocus() } }

    val q = query.text.trim().lowercase()
    val filtered = if (q.isEmpty()) options else options.filter { o -> (listOf(o.label) + o.keywords).any { it.lowercase().contains(q) } }
    val enabledIdx = filtered.indices.filter { !filtered[it].disabled }

    fun openMenu() { if (disabled) return; open = true; query = TextFieldValue(""); active = -1 }
    fun close() { open = false; query = TextFieldValue("") }
    val refocus = remember { booleanArrayOf(false) }
    fun choose(o: ArcComboboxOption) {
        if (o.disabled) return
        internal = o.value; onValueChange?.invoke(o.value); close(); refocus[0] = true; runCatching { focus.requestFocus() }
    }
    fun clear() { internal = ""; onValueChange?.invoke(""); query = TextFieldValue(""); open = true; runCatching { focus.requestFocus() } }
    if (open) DismissOnOutsidePress({ listOfNotNull(host?.boundsOf(menu), host?.boundsOf(control[0])) }) { close() }

    // A chosen label settles into the field: it rises in from below with a soft blur. Clearing fades the placeholder in.
    val rise = remember { Animatable(1f) }
    val riseKind = remember { intArrayOf(0) }
    val settled = remember { arrayOf(selectedValue) }
    if (settled[0] != selectedValue) {
        settled[0] = selectedValue
        if (!reduced && !(selectedValue.isNotEmpty() && open)) {
            riseKind[0] = if (selectedValue.isNotEmpty()) 1 else 2
            scope.launch {
                rise.snapTo(0f)
                rise.animateTo(1f, if (riseKind[0] == 1) tween(ArcMotion.Duration.standard, easing = ArcMotion.Ease.enter) else tween(ArcMotion.Duration.fast, easing = ArcMotion.Ease.enter))
            }
        }
    }

    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val focused by src.collectIsFocusedAsState()
    val fast = if (reduced) tween<Float>(0) else ArcMotion.tween(ArcMotion.Duration.fast)
    val edge by animateCssColorAsState(
        when { open -> c.borderStrong; focused -> c.accent; hovered && !disabled -> c.borderStrong; else -> c.border }, fast,
    )
    val bg by animateCssColorAsState(if (open || (hovered && !disabled)) c.surfaceMuted else c.surface, fast)
    val turn by animateFloatAsState(if (open) 180f else 0f, if (reduced) tween(0) else tween(ArcMotion.Duration.spring, easing = ArcMotion.Ease.spring))
    val shape = RoundedCornerShape(ArcRadius.control)
    val body = ArcTheme.fonts.body(ArcTextSize.sm)
    val em = with(density) { body.fontSize.toDp() }
    val inputText = if (open) query else TextFieldValue(selectedOption?.label ?: "")

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ArcText(label, style = body.copy(fontWeight = FontWeight.Medium), color = c.foreground)
        Row(
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = ArcControlHeight.md)
                .onGloballyPositioned { control[0] = it }
                .alpha(if (disabled) .5f else 1f)
                .background(bg, shape)
                .border(1.dp, edge, shape)
                .hoverable(src, !disabled)
                .padding(horizontal = 13.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArcIconView(ArcIcon.Search, size = 16.dp, color = c.textMuted, strokeWidth = 1.75f)
            val style = body.copy(letterSpacing = 0.em)
            BasicTextField(
                value = inputText,
                onValueChange = {
                    // A tap that opens the menu can echo the closed field's label back; that is not a search.
                    val stale = open && query.text.isEmpty() && it.text.isNotEmpty() && it.text == selectedOption?.label
                    if (!stale && (open || it.text != inputText.text)) { if (it.text != query.text) active = -1; query = it; open = true }
                },
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focus)
                    .onFocusChanged { if (it.isFocused && !open && !refocus[0]) openMenu(); refocus[0] = false }
                    .pointerInput(Unit) { awaitPointerEventScope { while (true) { val e = awaitPointerEvent(); if (e.type == PointerEventType.Release && !open) openMenu() } } }
                    .semantics { contentDescription = label }
                    .onPreviewKeyEvent { e ->
                        if (disabled || e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (e.key) {
                            Key.DirectionDown, Key.DirectionUp -> {
                                if (!open) { openMenu(); return@onPreviewKeyEvent true }
                                if (enabledIdx.isEmpty()) return@onPreviewKeyEvent true
                                val cur = enabledIdx.indexOf(active)
                                val next = if (e.key == Key.DirectionDown) (cur + 1) % enabledIdx.size else (cur - 1 + enabledIdx.size) % enabledIdx.size
                                active = enabledIdx[next]; true
                            }
                            Key.Enter, Key.NumPadEnter -> if (open && active >= 0) { filtered.getOrNull(active)?.let { choose(it) }; true } else false
                            Key.Escape -> if (open) { close(); true } else false
                            else -> false
                        }
                    },
                enabled = !disabled,
                textStyle = style.copy(color = c.foreground),
                singleLine = true,
                interactionSource = src,
                cursorBrush = SolidColor(c.foreground),
                decorationBox = { inner ->
                    val k = riseKind[0]
                    Box(
                        Modifier.motionFrame({
                            val p = rise.value
                            if (k == 1) MotionFrame(alpha = p, y = em * (.35f * (1f - p)), blur = (ArcMotion.Blur.soft * (1f - p)).dp) else MotionFrame(alpha = p)
                        }),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (inputText.text.isEmpty()) ArcText(selectedOption?.label ?: placeholder, style = style, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Clip)
                        inner()
                    }
                },
            )
            ClearX(selectedOption != null && !disabled) { clear() }
            ArcIconView(ArcIcon.ChevronDown, Modifier.graphicsLayer { rotationZ = turn }, size = 16.dp, color = c.textMuted, strokeWidth = 1.75f)
        }
        if (description != null) ArcText(description, style = ArcTheme.fonts.body(ArcTextSize.xs), color = c.textMuted)
    }

    val viewportH = with(density) { LocalWindowInfo.current.containerSize.height.toDp() }
    val listMax = if (viewportH > 0.dp) minOf(300.dp, viewportH * .4f) else 300.dp
    TimeMenu(open, 0, { control[0] }, { menu = it }, gap = 8.dp, maxHeight = listMax + 10.dp, springHeight = true) { _, _ ->
        if (filtered.isEmpty()) {
            val a = remember { Animatable(if (reduced) 1f else 0f) }
            LaunchedEffect(Unit) { a.animateTo(1f, tween(ArcMotion.Duration.standard, easing = ArcMotion.Ease.enter)) }
            ArcText(emptyMessage, Modifier.motionFrame({ MotionFrame(alpha = a.value, y = (4f * (1f - a.value)).dp, blur = (ArcMotion.Blur.soft * (1f - a.value)).dp) }).padding(12.dp),
                style = body.copy(letterSpacing = 0.em), color = c.textMuted)
        } else filtered.forEachIndexed { i, o ->
            ComboOption(o.label, o.value == selectedValue, i == active, o.disabled, { if (!o.disabled && active != i) active = i }) { choose(o) }
        }
    }
}

@Composable
private fun ClearX(shown: Boolean, onClick: () -> Unit) {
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
    val bg by animateCssColorAsState(if (hovered) c.surfaceMuted else c.surfaceMuted.copy(alpha = 0f), fast)
    val fg by animateCssColorAsState(if (hovered) c.foreground else c.textMuted, fast)
    Box(
        Modifier
            .motionFrame({ MotionFrame(alpha = alpha.value, scale = scale.value * press, blur = blur.value.dp) })
            .size(22.dp)
            .background(bg, RoundedCornerShape(ArcRadius.control))
            .hoverable(src)
            .clickable(src, null, role = Role.Button) { onClick() }
            .semantics { contentDescription = "Clear selection" },
        contentAlignment = Alignment.Center,
    ) { ArcIconView(ArcIcon.X, size = 16.dp, color = fg, strokeWidth = 1.75f) }
}

@Composable
private fun ComboOption(text: String, selected: Boolean, active: Boolean, disabled: Boolean, onEnter: () -> Unit, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val bg by animateCssColorAsState(if (active) c.surfaceMuted else c.surfaceMuted.copy(alpha = 0f), if (ArcTheme.reducedMotion) tween(0) else tween(80, easing = ArcMotion.Ease.standard))
    Row(
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 36.dp)
            .alpha(if (disabled) .42f else 1f)
            .background(bg, RoundedCornerShape(ArcRadius.panel - 5.dp))
            .pointerInput(Unit) { awaitPointerEventScope { while (true) { val e = awaitPointerEvent(); if (e.type == PointerEventType.Enter) onEnter() } } }
            .clickable(remember { MutableInteractionSource() }, null, enabled = !disabled, role = Role.Button) { onClick() }
            .semantics { this.selected = selected }
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArcText(text, Modifier.weight(1f), style = ArcTheme.fonts.body(ArcTextSize.sm), color = c.foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (selected) ArcIconView(ArcIcon.Check, size = 16.dp, color = c.foreground, strokeWidth = 1.75f)
    }
}
