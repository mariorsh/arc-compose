package arc.compose.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import arc.compose.color.animateCssColorAsState
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.ArcSpring
import arc.compose.motion.LocalArcReducedMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.delayed
import arc.compose.motion.motionFrame
import arc.compose.overlay.DismissOnOutsidePress
import arc.compose.overlay.LocalOverlayHost
import arc.compose.theme.ArcControlHeight
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow
import arc.compose.theme.lerpShadow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign

/** One row of a [ArcMorphSelect], or a [ArcMorphSelectGroup] of them. */
sealed interface ArcMorphSelectItem

/**
 * An option. [icon] or [mark] is the 20px mark before the label, in the list and in the trigger; [meta] is a short
 * trailing detail in tabular numerals; [keywords] are extra words that match when searching.
 */
@Immutable
data class ArcMorphSelectOption(
    val value: String,
    val label: String,
    val icon: ArcIcon? = null,
    val mark: (@Composable () -> Unit)? = null,
    val meta: String? = null,
    val keywords: String? = null,
    val disabled: Boolean = false,
) : ArcMorphSelectItem

/** A labelled run of options. */
@Immutable
data class ArcMorphSelectGroup(val label: String, val options: List<ArcMorphSelectOption>) : ArcMorphSelectItem

enum class ArcMorphSelectAlign { Start, End }

private class Section(val key: String, val label: String?, val options: List<ArcMorphSelectOption>)

/** Loose options between groups gather into unlabelled sections, so the list keeps the order it was given. */
private fun normalize(items: List<ArcMorphSelectItem>): List<Section> {
    val out = mutableListOf<Pair<Section, MutableList<ArcMorphSelectOption>>>()
    items.forEachIndexed { index, item ->
        when (item) {
            is ArcMorphSelectGroup -> out += Section("group-$index", item.label, item.options) to item.options.toMutableList()
            is ArcMorphSelectOption -> {
                val last = out.lastOrNull()
                if (last != null && last.first.label == null) last.second += item
                else { val list = mutableListOf(item); out += Section("loose-$index", null, list) to list }
            }
        }
    }
    return out.map { (s, list) -> Section(s.key, s.label, list.toList()) }
}

private fun matches(option: ArcMorphSelectOption, needle: String) =
    "${option.label} ${option.meta ?: ""} ${option.keywords ?: ""}".lowercase().contains(needle)

/** Duration springs restated as stiffness and damping (Motion's `physical`), so a retarget keeps its velocity. */
private val GROW = ArcSpring.visual(.4f)
private val SHRINK = ArcSpring.visual(.34f)
private val GLIDE = ArcSpring.visual(.28f)
private val WIDTH = ArcSpring.visual(.42f)
private val NARROW = ArcSpring.visual(.42f)
private val FLY = ArcSpring.visual(.3f)
private val OPEN_RADIUS = 22.dp
private const val TYPEAHEAD_RESET = 600L
private const val PAGE = 8

/** A motion value: jumps or springs from wherever it is, keeping its velocity across retargets. */
private class MotionValue(initial: Float) {
    val state: MutableFloatState = mutableFloatStateOf(initial)
    var velocity = 0f
    private var job: Job? = null
    val value get() = state.floatValue
    fun jump(to: Float) { job?.cancel(); job = null; state.floatValue = to; velocity = 0f }
    fun animateTo(scope: CoroutineScope, to: Float, spec: AnimationSpec<Float>) {
        job?.cancel()
        val from = state.floatValue
        val v0 = velocity
        job = scope.launch {
            animate(from, to, v0, spec) { value, v -> state.floatValue = value; velocity = v }
            velocity = 0f
        }
    }
}

private class Sizes {
    var trigger = 0
    var lid = 0
    var listW = 0
    var listH = 0
    var measured = false
    var open = false
}

/** One label in the trigger's slot. Lid values roll with the list, or fly in from the picked row. */
private class ValueLayer(val key: String?, val option: ArcMorphSelectOption?, val dir: Int, val fly: Offset?, val instant: Boolean, val reduced: Boolean, val emPx: Float) {
    private val rolls = !instant && !reduced && fly == null
    val x = Animatable(if (instant) 0f else fly?.x ?: 0f)
    val y = Animatable(if (instant) 0f else fly?.y ?: if (rolls) dir * .5f * emPx else 0f)
    val alpha = Animatable(if (instant || fly != null) 1f else 0f)
    val blur = Animatable(if (rolls) ArcMotion.Blur.soft.toFloat() else 0f)
    var leaving by mutableStateOf(false)
    /** The change that pushed this layer out: decides where it leaves to. */
    var exitDir = 1
    var exitFly = false
}

/**
 * A select whose trigger is the list. Opening grows the trigger itself into the options surface, a highlight glides
 * between options, and the chosen option's label lifts out of the list and settles into the trigger while the trigger
 * springs to its new width. Supports groups, type-ahead, search for long lists, and the listbox keyboard model.
 *
 * [value] is controlled when [controlled] is true (the default whenever [value] is given).
 */
@Composable
fun ArcMorphSelect(
    label: String,
    items: List<ArcMorphSelectItem>,
    modifier: Modifier = Modifier,
    hideLabel: Boolean = false,
    value: String? = null,
    controlled: Boolean = value != null,
    defaultValue: String? = null,
    onValueChange: ((String, ArcMorphSelectOption) -> Unit)? = null,
    placeholder: String = "Select",
    /** Shows a search field in place of the trigger when open. Null is "auto": on above eight options. */
    searchable: Boolean? = null,
    searchPlaceholder: String? = null,
    panelWidth: Dp = 272.dp,
    maxListHeight: Dp = 296.dp,
    align: ArcMorphSelectAlign = ArcMorphSelectAlign.Start,
    disabled: Boolean = false,
    defaultOpen: Boolean = false,
) {
    val c = ArcTheme.colors
    val reduced = LocalArcReducedMotion.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val emPx = with(density) { 14.dp.toPx() }
    val sections = remember(items) { normalize(items) }
    val all = remember(sections) { sections.flatMap { it.options } }
    val indexOf = remember(all) { all.withIndex().associate { it.value.value to it.index } }
    val canSearch = searchable ?: (all.size > 8)

    var inner by remember { mutableStateOf(defaultValue) }
    val selected = if (controlled) value else inner
    val selectedOption = selected?.let { s -> all.firstOrNull { it.value == s } }

    var open by remember { mutableStateOf(defaultOpen && !disabled) }
    var query by remember { mutableStateOf("") }
    var active by remember { mutableStateOf<String?>(if (defaultOpen) defaultValue else null) }

    val needle = query.trim().lowercase()
    val visibleSections = remember(needle, sections) {
        if (needle.isEmpty()) sections
        else sections.map { Section(it.key, it.label, it.options.filter { o -> matches(o, needle) }) }.filter { it.options.isNotEmpty() }
    }
    val enabled = remember(visibleSections) { visibleSections.flatMap { it.options }.filter { !it.disabled } }
    val current = if (active != null && enabled.any { it.value == active }) active else enabled.firstOrNull()?.value
    val resultCount = visibleSections.sumOf { it.options.size }

    /* Geometry the fly reads: the slot in the lid, and each row's label. */
    val valueParts = remember { HashMap<String, LayoutCoordinates>() }
    val slotCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val shapeCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }

    val layerSeq = remember { intArrayOf(0) }
    val layers = remember { mutableStateListOf(ValueLayer(selected, selectedOption, 1, null, instant = true, reduced = reduced, emPx = emPx)) }
    val pendingFly = remember { arrayOfNulls<Offset>(1) }
    val pendingDir = remember { intArrayOf(1) }
    val lastSelected = remember { arrayOf(selected) }
    if (lastSelected[0] != selected) {
        val from = lastSelected[0]?.let { indexOf[it] } ?: -1
        val to = selected?.let { indexOf[it] } ?: 0
        val dir = if (pendingFly[0] != null) pendingDir[0] else if (from < 0) 1 else (to - from).sign.takeIf { it != 0 } ?: 1
        val fly = pendingFly[0]
        pendingFly[0] = null
        lastSelected[0] = selected
        layers.filter { !it.leaving }.forEach { it.exitDir = dir; it.exitFly = fly != null; it.leaving = true }
        layers.add(ValueLayer(selected, selectedOption, dir, if (reduced) null else fly, instant = false, reduced = reduced, emPx = emPx))
        layerSeq[0]++
    }

    val triggerFocus = remember { FocusRequester() }
    val inputFocus = remember { FocusRequester() }
    val pendingFocus = remember { arrayOfNulls<String>(1) }
    val scrollState = rememberScrollState()
    val typeahead = remember { object { var buffer = ""; var at = 0L } }
    val clock = remember { kotlin.time.TimeSource.Monotonic.markNow() }
    fun now() = clock.elapsedNow().inWholeMilliseconds

    fun openList(focus: String? = selected, seed: String = "") {
        if (disabled || open) return
        query = seed
        active = focus
        pendingFocus[0] = if (canSearch) "input" else "trigger"
        open = true
    }
    fun close(restoreFocus: Boolean) {
        typeahead.buffer = ""
        if (restoreFocus) pendingFocus[0] = "trigger"
        open = false
    }
    fun commit(option: ArcMorphSelectOption?) {
        if (option == null || option.disabled) return
        if (option.value != selected) {
            val part = valueParts[option.value]
            val slot = slotCoords[0]
            if (!reduced && part != null && slot != null && part.isAttached && slot.isAttached) {
                val from = part.boundsInRoot()
                val to = slot.boundsInRoot()
                pendingFly[0] = Offset(from.left - to.left, from.center.y - to.center.y)
            }
            val from = selected?.let { indexOf[it] } ?: -1
            val to = indexOf[option.value] ?: 0
            pendingDir[0] = if (from < 0) 1 else (to - from).sign.takeIf { it != 0 } ?: 1
            if (!controlled) inner = option.value
            onValueChange?.invoke(option.value, option)
        }
        close(true)
    }
    fun typeTo(char: Char): ArcMorphSelectOption? {
        val t = now()
        typeahead.buffer = if (t - typeahead.at > TYPEAHEAD_RESET) "$char" else typeahead.buffer + char
        typeahead.at = t
        val buffer = typeahead.buffer.lowercase()
        val repeated = buffer.all { it == buffer[0] }
        val search = if (repeated) buffer.substring(0, 1) else buffer
        val pool = all.filter { !it.disabled }
        val from = if (open) current else selected
        val at = pool.indexOfFirst { it.value == from }
        val offset = if (repeated || buffer.length == 1) 1 else 0
        val start = (at + offset).coerceIn(0, pool.size)
        val ordered = pool.drop(start) + pool.take(start)
        return ordered.firstOrNull { it.label.lowercase().startsWith(search) }
    }
    fun move(to: String?) { if (to != null) active = to }
    fun onQuery(next: String) {
        query = next
        active = null
        scope.launch { scrollState.scrollTo(0) }
    }

    LaunchedEffect(open) {
        when (pendingFocus[0]) {
            "input" -> runCatching { inputFocus.requestFocus() }
            "trigger" -> runCatching { triggerFocus.requestFocus() }
        }
        pendingFocus[0] = null
    }

    fun onKey(key: Key, char: Char?, alt: Boolean, fromInput: Boolean): Boolean {
        val typing = now() - typeahead.at < TYPEAHEAD_RESET && typeahead.buffer.isNotEmpty()
        if (!open) {
            if (key == Key.DirectionDown || key == Key.DirectionUp || key == Key.Enter || (key == Key.Spacebar && !typing)) { openList(); return true }
            if (key == Key.MoveHome || key == Key.MoveEnd) {
                val pool = all.filter { !it.disabled }
                openList((if (key == Key.MoveHome) pool.firstOrNull() else pool.lastOrNull())?.value)
                return true
            }
            if (char != null) {
                if (canSearch) openList(seed = char.toString()) else openList(typeTo(char)?.value ?: selected)
                return true
            }
            return false
        }
        val at = enabled.indexOfFirst { it.value == current }
        val caretKeys = fromInput && query.isNotEmpty()
        when (key) {
            Key.DirectionDown -> { move(enabled.getOrNull(min(enabled.size - 1, at + 1))?.value); return true }
            Key.DirectionUp -> { if (alt) { commit(enabled.getOrNull(at)); return true }; move(enabled.getOrNull(max(0, at - 1))?.value); return true }
            Key.PageDown -> { move(enabled.getOrNull(min(enabled.size - 1, at + PAGE))?.value); return true }
            Key.PageUp -> { move(enabled.getOrNull(max(0, at - PAGE))?.value); return true }
            Key.MoveHome -> { if (caretKeys) return false; move(enabled.firstOrNull()?.value); return true }
            Key.MoveEnd -> { if (caretKeys) return false; move(enabled.lastOrNull()?.value); return true }
            Key.Enter, Key.NumPadEnter -> { commit(enabled.getOrNull(at)); return true }
            Key.Escape -> { close(true); return true }
            Key.Tab -> { close(false); return false }
        }
        if (fromInput) return false
        if (key == Key.Spacebar && !typing) { commit(enabled.getOrNull(at)); return true }
        if (char != null) { move(typeTo(char)?.value); return true }
        return false
    }

    if (open) {
        val host = LocalOverlayHost.current
        DismissOnOutsidePress({ listOfNotNull(host?.boundsOf(shapeCoords[0])) }) { close(false) }
    }

    /* The shape: one surface whose width, height and corners spring between the trigger and the open list. */
    val sizes = remember { Sizes() }
    val anchorW = remember { MotionValue(0f) }
    val shapeW = remember { MotionValue(0f) }
    val shapeH = remember { MotionValue(0f) }
    val radius = remember { MotionValue(0f) }
    val listFaceW = remember { mutableIntStateOf(0) }
    val openRadiusPx = with(density) { OPEN_RADIUS.toPx() }

    fun place(animated: Boolean) {
        val trigger = sizes.trigger.toFloat()
        val lid = sizes.lid.toFloat()
        if (trigger <= 0f || lid <= 0f) return
        val isOpen = sizes.open
        val nw = if (isOpen) max(trigger, sizes.listW.toFloat()) else trigger
        val nh = if (isOpen) lid + sizes.listH else lid
        val nr = if (isOpen) openRadiusPx else lid / 2f
        if (!animated || reduced || !sizes.measured) {
            anchorW.jump(trigger); shapeW.jump(nw); shapeH.jump(nh); radius.jump(nr)
            sizes.measured = true
            return
        }
        val transition = if (nw * nh >= shapeW.value * shapeH.value) GROW else SHRINK
        anchorW.animateTo(scope, trigger, (if (trigger < anchorW.value) NARROW else WIDTH).spec())
        shapeW.animateTo(scope, nw, (if (isOpen) transition else if (nw < shapeW.value) NARROW else WIDTH).spec())
        shapeH.animateTo(scope, nh, transition.spec())
        radius.animateTo(scope, nr, transition.spec())
    }

    val body = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium)
    val h = ArcControlHeight.md
    val showSearch = open && canSearch
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val hot = hovered && !open && !disabled
    val fast = if (reduced) snap<Float>() else ArcMotion.tween(ArcMotion.Duration.fast)
    val bg by animateCssColorAsState(if (open) c.surfaceRaised else if (hot) c.surfaceMuted else c.surface, fast)
    val borderColor by animateCssColorAsState(if (hot) c.borderStrong else c.border, fast)
    val lift by animateFloatAsState(if (open) 1f else 0f, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.considered))
    val windowW = with(density) { LocalWindowInfo.current.containerSize.width.toDp() }

    @Composable
    fun ValueContent(option: ArcMorphSelectOption?, measure: Boolean) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (option != null) {
                if (option.mark != null || option.icon != null) {
                    Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                        if (option.mark != null) option.mark.invoke()
                        else ArcIconView(option.icon!!, size = 16.dp, color = c.textSecondary, strokeWidth = 1.75f)
                    }
                }
                ArcText(option.label, if (measure) Modifier else Modifier.weight(1f, fill = false), body, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else {
                ArcText(placeholder, style = body.copy(fontWeight = FontWeight.Normal), color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }

    /* The highlight glides between options on its own spring and fades when nothing is active. */
    val rowBounds = remember { mutableStateMapOf<String, Pair<Float, Float>>() }
    val optionsCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val hy = remember { Animatable(0f) }
    val hh = remember { Animatable(0f) }
    val ho = remember { Animatable(0f) }
    val target = if (open && current != null) rowBounds[current] else null
    LaunchedEffect(open, current, target) {
        if (target == null) {
            if (reduced || !open) ho.snapTo(0f) else ho.animateTo(0f, tween(120, easing = ArcMotion.Ease.standard))
            return@LaunchedEffect
        }
        val (top, height) = target
        if (ho.value < .05f || reduced) { hy.snapTo(top); hh.snapTo(height) }
        else { launch { hy.animateTo(top, GLIDE.spec()) }; launch { hh.animateTo(height, GLIDE.spec()) } }
        // Keep the active row in view inside the scroller.
        if (open) {
            val pad = with(density) { 6.dp.toPx() }
            val viewport = scrollState.viewportSize.toFloat()
            val top6 = top + pad
            if (viewport > 0f) {
                if (top6 < scrollState.value + pad) launch { scrollState.scrollTo((top6 - pad).toInt()) }
                else if (top6 + height > scrollState.value + viewport - pad) launch { scrollState.scrollTo((top6 + height - viewport + pad).toInt()) }
            }
        }
        if (reduced) ho.snapTo(1f) else ho.animateTo(1f, tween(120, easing = ArcMotion.Ease.enter))
    }

    // List face: fades and lifts in under the lid.
    val face = remember { Animatable(if (open) 1f else 0f) }
    val faceY = remember { Animatable(if (open || reduced) 0f else -6f) }
    val faceBlur = remember { Animatable(if (open || reduced) 0f else ArcMotion.Blur.subtle.toFloat()) }
    LaunchedEffect(open) {
        if (open) {
            launch { faceY.animateTo(0f, if (reduced) snap() else GROW.spec()) }
            launch { faceBlur.animateTo(0f, delayed(40, tween(220, easing = ArcMotion.Ease.enter))) }
            face.animateTo(1f, delayed(if (reduced) 0 else 40, tween(200, easing = ArcMotion.Ease.enter)))
        } else {
            val out = tween<Float>(100, easing = ArcMotion.Ease.standard)
            launch { faceY.animateTo(if (reduced) 0f else -6f, out) }
            launch { faceBlur.animateTo(if (reduced) 0f else ArcMotion.Blur.subtle.toFloat(), out) }
            face.animateTo(0f, out)
        }
    }

    // Search row: replaces the trigger when the list is long.
    val search = remember { Animatable(0f) }
    LaunchedEffect(showSearch) {
        if (showSearch) search.animateTo(1f, delayed(if (reduced) 0 else 40, tween(180, easing = ArcMotion.Ease.enter)))
        else search.animateTo(0f, tween(100, easing = ArcMotion.Ease.standard))
    }
    // The slot fades out under the search row, and comes back at once.
    val slotAlpha by animateFloatAsState(if (showSearch) 0f else 1f, if (showSearch && !reduced) tween(ArcMotion.Duration.instant, easing = ArcMotion.Ease.standard) else snap())
    val chevron by animateFloatAsState(if (open) 180f else 0f, if (reduced) snap() else GLIDE.spec())

    @Composable
    fun Lid() {
        Box(Modifier.fillMaxSize()) {
            // The trigger
            Row(
                Modifier.fillMaxSize()
                    .focusRequester(triggerFocus)
                    .clickable(interactionSource = null, indication = null, enabled = !disabled && !showSearch, role = Role.DropdownList) { if (open) close(true) else openList() }
                    .padding(start = 14.dp, end = 36.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.weight(1f).fillMaxHeight().alpha(slotAlpha).onGloballyPositioned { slotCoords[0] = it },
                    contentAlignment = Alignment.CenterStart,
                ) {
                    layers.forEach { layer ->
                        androidx.compose.runtime.key(layer) { ValueLayerView(layer, onGone = { layers.remove(layer) }) { ValueContent(layer.option, measure = false) } }
                    }
                }
            }
            if (canSearch && (showSearch || search.value > 0f)) {
                Row(
                    Modifier.fillMaxSize()
                        .motionFrame({ MotionFrame(alpha = search.value, blur = if (reduced) 0.dp else (ArcMotion.Blur.subtle * (1f - search.value)).dp) })
                        .padding(start = 14.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ArcIconView(ArcIcon.Search, size = 16.dp, color = c.textMuted, strokeWidth = 1.75f)
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) ArcText(searchPlaceholder ?: selectedOption?.label ?: "Search", style = body.copy(fontWeight = FontWeight.Normal), color = c.textMuted, maxLines = 1)
                        BasicTextField(
                            value = query,
                            onValueChange = { onQuery(it) },
                            enabled = showSearch,
                            singleLine = true,
                            textStyle = body.copy(fontWeight = FontWeight.Normal, color = c.foreground),
                            cursorBrush = SolidColor(c.foreground),
                            modifier = Modifier.fillMaxWidth().focusRequester(inputFocus).onPreviewKeyEvent { e ->
                                if (e.type != KeyEventType.KeyDown) false else onKey(e.key, null, e.isAltPressed, fromInput = true)
                            },
                        )
                    }
                    val clear by animateFloatAsState(if (query.isNotEmpty()) 1f else 0f, if (reduced) snap() else if (query.isNotEmpty()) GLIDE.spec() else tween(100))
                    if (clear > 0f || query.isNotEmpty()) {
                        val clearHover = remember { MutableInteractionSource() }
                        val ch by clearHover.collectIsHoveredAsState()
                        Box(
                            Modifier.size(24.dp)
                                .graphicsLayer { alpha = clear.coerceIn(0f, 1f); val s = .6f + .4f * clear; scaleX = s; scaleY = s }
                                .clip(RoundedCornerShape(50))
                                .background(mixOklab(c.foreground, Color.Transparent, .08f))
                                .hoverable(clearHover)
                                .clickable(interactionSource = null, indication = null, enabled = showSearch) { onQuery(""); runCatching { inputFocus.requestFocus() } },
                            contentAlignment = Alignment.Center,
                        ) { ArcIconView(ArcIcon.X, size = 14.dp, color = if (ch) c.foreground else c.textSecondary, strokeWidth = 1.75f) }
                    }
                    val closeHover = remember { MutableInteractionSource() }
                    val cHot by closeHover.collectIsHoveredAsState()
                    val closeBg by animateCssColorAsState(if (cHot) mixOklab(c.foreground, Color.Transparent, .08f) else Color.Transparent, fast)
                    Box(
                        Modifier.size(36.dp).clip(RoundedCornerShape(50)).background(closeBg).hoverable(closeHover)
                            .clickable(interactionSource = null, indication = null, enabled = showSearch) { close(true) },
                    )
                }
            }
            ArcIconView(
                ArcIcon.ChevronDown,
                Modifier.align(Alignment.CenterEnd).padding(end = 12.dp).rotate(chevron),
                size = 16.dp, color = c.textMuted, strokeWidth = 1.75f,
            )
        }
    }

    @Composable
    fun ListFace() {
        Column(
            Modifier
                .motionFrame({ MotionFrame(alpha = face.value, y = faceY.value.dp, blur = faceBlur.value.dp) })
                .drawBehind {
                    val inset = 14.dp.toPx()
                    drawRect(c.borderSubtle, Offset(inset, 0f), Size(this.size.width - 2 * inset, 1.dp.toPx()))
                }
                .padding(start = 6.dp, end = 6.dp, bottom = 6.dp),
        ) {
            Box(Modifier.fillMaxWidth().heightIn(max = maxListHeight).verticalScroll(scrollState).padding(top = 6.dp)) {
                Box(
                    Modifier.fillMaxWidth()
                        .onPlaced { optionsCoords[0] = it }
                        .drawBehind {
                            if (ho.value > 0f) drawRoundRect(
                                mixOklab(c.foreground, Color.Transparent, .065f).let { it.copy(alpha = it.alpha * ho.value) },
                                Offset(0f, hy.value), Size(this.size.width, hh.value), CornerRadius(16.dp.toPx()),
                            )
                        },
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        visibleSections.forEachIndexed { si, section ->
                            Column(Modifier.padding(top = if (si > 0) 4.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                if (section.label != null) {
                                    ArcText(
                                        section.label, Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 4.dp),
                                        ArcTheme.fonts.body(ArcTextSize.xs), color = c.textMuted,
                                    )
                                }
                                section.options.forEach { option ->
                                    androidx.compose.runtime.key(option.value) {
                                        OptionRow(
                                            option, isSelected = option.value == selected, isActive = option.value == current, body = body,
                                            onPlacedRow = { coords ->
                                                val parent = optionsCoords[0]
                                                if (parent != null && parent.isAttached && coords.isAttached) {
                                                    val p = parent.localPositionOf(coords, Offset.Zero)
                                                    val b = p.y to coords.size.height.toFloat()
                                                    if (rowBounds[option.value] != b) rowBounds[option.value] = b
                                                }
                                            },
                                            onValuePart = { valueParts[option.value] = it },
                                            onHover = { if (!option.disabled && option.value != current) active = option.value },
                                            onClick = { commit(option) },
                                        )
                                    }
                                }
                            }
                        }
                        if (resultCount == 0) {
                            ArcText(
                                "No matches for “${query.trim()}”", Modifier.padding(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 14.dp),
                                body.copy(fontWeight = FontWeight.Normal), color = c.textMuted,
                            )
                        }
                    }
                }
            }
        }
    }

    Column(
        modifier.zIndex(if (open) 30f else 0f)
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown || showSearch) return@onPreviewKeyEvent false
                val cp = e.utf16CodePoint
                val printable = cp in 32..0x10FFFF && cp != 127 && !e.isCtrlPressed && !e.isMetaPressed && !e.isAltPressed && e.key != Key.Spacebar
                onKey(e.key, if (printable) cp.toChar() else null, e.isAltPressed, fromInput = false)
            },
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = if (align == ArcMorphSelectAlign.End) Alignment.End else Alignment.Start,
    ) {
        if (!hideLabel) ArcText(label, style = body, color = c.textSecondary)

        val shapeChrome: @Composable () -> Unit = {
            val rPx = radius.value
            val shape = remember(rPx) { RoundedCornerShape(rPx) }
            Layout(
                content = { ListFace(); Lid() },
                modifier = Modifier
                    .onGloballyPositioned { shapeCoords[0] = it }
                    .graphicsLayer { alpha = if (disabled) .55f else 1f }
                    .boxShadow(lerpShadow(ArcTheme.shadows.resting, ArcTheme.shadows.floating, lift), shape)
                    .clip(shape)
                    .background(bg)
                    .hoverable(hover, enabled = !disabled)
                    .drawWithContent {
                        drawContent()
                        val sw = 1.dp.toPx()
                        val r = (rPx - sw / 2).coerceAtLeast(0f)
                        drawRoundRect(borderColor, Offset(sw / 2, sw / 2), Size(this.size.width - sw, this.size.height - sw), CornerRadius(r), style = Stroke(sw))
                    },
            ) { measurables, constraints ->
                val lidH = h.roundToPx()
                val w = constraints.maxWidth
                val lw = listFaceW.intValue
                val list = measurables[0].measure(Constraints(minWidth = lw, maxWidth = lw))
                if (list.height != sizes.listH || lw != sizes.listW) {
                    val changed = sizes.open && (list.height != sizes.listH || lw != sizes.listW)
                    sizes.listH = list.height; sizes.listW = lw
                    if (changed) place(sizes.measured)
                }
                val lid = measurables[1].measure(Constraints.fixed(w, lidH))
                layout(w, constraints.maxHeight) {
                    list.place(if (align == ArcMorphSelectAlign.End) w - lw else 0, lidH)
                    lid.place(0, 0)
                }
            }
        }

        Layout(
            contents = listOf(
                { Row(Modifier.padding(start = 14.dp, end = 36.dp), verticalAlignment = Alignment.CenterVertically) { ValueContent(selectedOption, measure = true) } },
                shapeChrome,
            ),
        ) { (measurer, shapeM), constraints ->
            val lidH = h.roundToPx()
            val maxTrig = min(320.dp.roundToPx(), (windowW - 32.dp).roundToPx().coerceAtLeast(0)).let { if (constraints.hasBoundedWidth) min(it, constraints.maxWidth) else it }
            val m = measurer[0].measure(Constraints(maxWidth = maxTrig, minHeight = lidH, maxHeight = lidH))
            val trigger = m.width
            listFaceW.intValue = max(trigger, min(panelWidth.roundToPx(), (windowW - 32.dp).roundToPx()))
            val changed = trigger != sizes.trigger || lidH != sizes.lid
            sizes.trigger = trigger; sizes.lid = lidH
            if (sizes.open != open) {
                sizes.open = open
                place(true)
            } else if (changed) place(sizes.measured)
            val sw = shapeW.value.toInt().coerceAtLeast(1)
            val sh = shapeH.value.toInt().coerceAtLeast(1)
            val shape = shapeM[0].measure(Constraints.fixed(sw, sh))
            val aw = anchorW.value.toInt()
            layout(aw, lidH) { shape.place(if (align == ArcMorphSelectAlign.End) aw - sw else 0, 0) }
        }
    }
}

@Composable
private fun ValueLayerView(layer: ValueLayer, onGone: () -> Unit, content: @Composable () -> Unit) {
    val em = layer.emPx
    LaunchedEffect(layer) {
        if (layer.instant) return@LaunchedEffect
        if (layer.reduced) { layer.alpha.animateTo(1f, tween(120)); return@LaunchedEffect }
        if (layer.fly != null) {
            launch { layer.x.animateTo(0f, FLY.spec()) }
            launch { layer.y.animateTo(0f, FLY.spec()) }
        } else {
            launch { layer.y.animateTo(0f, GLIDE.spec()) }
            launch { layer.blur.animateTo(0f, tween(220, easing = ArcMotion.Ease.enter)) }
            launch { layer.alpha.animateTo(1f, tween(200, easing = ArcMotion.Ease.enter)) }
        }
    }
    LaunchedEffect(layer.leaving) {
        if (!layer.leaving) return@LaunchedEffect
        if (layer.reduced) { layer.alpha.animateTo(0f, tween(100)); onGone(); return@LaunchedEffect }
        val out = tween<Float>(120, easing = ArcMotion.Ease.standard)
        launch { layer.y.animateTo(if (layer.exitFly) -.3f * em else layer.exitDir * -.45f * em, out) }
        launch { layer.blur.animateTo(ArcMotion.Blur.subtle.toFloat(), out) }
        layer.alpha.animateTo(0f, out)
        onGone()
    }
    val density = LocalDensity.current
    Box(
        Modifier.fillMaxSize().motionFrame({
            MotionFrame(
                alpha = layer.alpha.value,
                x = with(density) { layer.x.value.toDp() },
                y = with(density) { layer.y.value.toDp() },
                blur = layer.blur.value.dp,
            )
        }),
        contentAlignment = Alignment.CenterStart,
    ) { content() }
}

@Composable
private fun OptionRow(
    option: ArcMorphSelectOption,
    isSelected: Boolean,
    isActive: Boolean,
    body: androidx.compose.ui.text.TextStyle,
    onPlacedRow: (LayoutCoordinates) -> Unit,
    onValuePart: (LayoutCoordinates) -> Unit,
    onHover: () -> Unit,
    onClick: () -> Unit,
) {
    val c = ArcTheme.colors
    val reduced = LocalArcReducedMotion.current
    val ink by animateCssColorAsState(
        if (option.disabled) c.textMuted else if (isActive || isSelected) c.foreground else c.textSecondary,
        if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast),
    )
    val checkAlpha by animateFloatAsState(if (isSelected) 1f else 0f, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    val checkScale by animateFloatAsState(if (isSelected) 1f else .6f, if (reduced) snap() else tween(ArcMotion.Duration.spring, easing = ArcMotion.Ease.spring))
    val latestHover = androidx.compose.runtime.rememberUpdatedState(onHover)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 36.dp)
            .onGloballyPositioned(onPlacedRow)
            .alpha(if (option.disabled) .6f else 1f)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent()
                        if ((e.type == PointerEventType.Move || e.type == PointerEventType.Enter) && e.changes.firstOrNull()?.type == PointerType.Mouse) latestHover.value()
                    }
                }
            }
            .clickable(interactionSource = null, indication = null, enabled = !option.disabled, role = Role.Button, onClick = onClick)
            .padding(start = 8.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier.weight(1f).onGloballyPositioned(onValuePart),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (option.mark != null || option.icon != null) {
                Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                    if (option.mark != null) option.mark.invoke()
                    else ArcIconView(option.icon!!, size = 16.dp, color = c.textSecondary, strokeWidth = 1.75f)
                }
            }
            ArcText(option.label, style = body, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (option.meta != null) ArcText(option.meta, style = ArcTheme.fonts.body(ArcTextSize.xs).copy(fontFeatureSettings = "tnum"), color = c.textMuted)
        ArcIconView(
            ArcIcon.Check,
            Modifier.graphicsLayer { alpha = checkAlpha; scaleX = checkScale; scaleY = checkScale },
            size = 16.dp, color = c.foreground, strokeWidth = 1.75f,
        )
    }
}
