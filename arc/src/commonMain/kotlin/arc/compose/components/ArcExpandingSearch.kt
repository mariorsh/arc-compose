package arc.compose.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import arc.compose.color.animateCssColorAsState
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.LocalArcReducedMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.PressSpec
import arc.compose.motion.SpringValue
import arc.compose.motion.delayed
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
import arc.compose.theme.boxShadow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

/** One searchable thing. [meta] is one short line under the title; results gather under [group]. */
@Immutable
data class ArcExpandingSearchItem(
    val id: String,
    val title: String,
    val meta: String? = null,
    val group: String? = null,
    val icon: ArcIcon? = null,
    val keywords: List<String> = emptyList(),
)

enum class ArcExpandingSearchAnchor { Start, End }

private class SearchGroup(val name: String, val items: List<ArcExpandingSearchItem>)
private enum class SearchMode { Suggestions, Results, Empty }

/** Title starts beat word starts, which beat matches inside a word, which beat keyword and meta matches. Ties keep the original order. */
private fun rank(items: List<ArcExpandingSearchItem>, query: String, limit: Int): List<ArcExpandingSearchItem> {
    val q = query.lowercase()
    return items.mapIndexedNotNull { order, item ->
        val title = item.title.lowercase()
        val at = title.indexOf(q)
        val extra = (listOf(item.meta ?: "") + item.keywords).any { it.lowercase().contains(q) }
        val score = when {
            at == 0 -> 0
            at > 0 && title[at - 1].let { it.isWhitespace() || it == '-' || it == '/' } -> 1
            at > 0 -> 2
            extra -> 3
            else -> -1
        }
        if (score >= 0) Triple(item, score, order) else null
    }.sortedWith(compareBy({ it.second }, { it.third })).take(limit).map { it.first }
}

private fun groupBy(list: List<ArcExpandingSearchItem>, source: List<ArcExpandingSearchItem>): List<SearchGroup> {
    val order = LinkedHashMap<String, Int>()
    source.forEachIndexed { i, item -> order.getOrPut(item.group ?: "") { i } }
    val groups = LinkedHashMap<String, MutableList<ArcExpandingSearchItem>>()
    list.forEach { groups.getOrPut(it.group ?: "") { mutableListOf() } += it }
    return groups.entries.sortedBy { order[it.key] ?: 0 }.map { SearchGroup(it.key, it.value) }
}

private fun highlightMatch(text: String, query: String): AnnotatedString {
    val at = if (query.isNotEmpty()) text.lowercase().indexOf(query.lowercase()) else -1
    if (at < 0) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text.substring(0, at))
        withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(text.substring(at, at + query.length)) }
        append(text.substring(at + query.length))
    }
}

/** One view of the panel body (suggestions, results or the empty state), crossfading by mode. */
private class PanelView(val mode: SearchMode, initial: Boolean) {
    val alpha = Animatable(if (initial) 1f else 0f)
    var leaving by mutableStateOf(false)
    var groups: List<SearchGroup> by mutableStateOf(emptyList())
    var query by mutableStateOf("")
    var active by mutableStateOf(-1)
}

/**
 * A search that waits as an icon button until it is needed. The button morphs into the field, results unfold beneath
 * it, and Escape, choosing a result, or leaving the field empty folds it back into the icon. Place it in the space the
 * field may grow into: it fills that width and keeps the button on the [anchor] edge.
 *
 * [query] is controlled when given; [defaultExpanded] starts it open with the field focused.
 */
@Composable
fun ArcExpandingSearch(
    label: String,
    items: List<ArcExpandingSearchItem>,
    modifier: Modifier = Modifier,
    suggestions: List<ArcExpandingSearchItem> = emptyList(),
    suggestionsLabel: String = "Recent",
    placeholder: String? = null,
    onSelect: ((ArcExpandingSearchItem) -> Unit)? = null,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    expandedWidth: Dp = 360.dp,
    maxResults: Int = 6,
    anchor: ArcExpandingSearchAnchor = ArcExpandingSearchAnchor.End,
    emptyHint: String = "Try a shorter word or check the spelling.",
    query: String? = null,
    onQueryChange: ((String) -> Unit)? = null,
    defaultExpanded: Boolean = false,
) {
    val c = ArcTheme.colors
    val reduced = LocalArcReducedMotion.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val end = anchor == ArcExpandingSearchAnchor.End

    var expanded by remember { mutableStateOf(defaultExpanded) }
    var focused by remember { mutableStateOf(defaultExpanded) }
    var returnedFocus by remember { mutableStateOf(false) }
    var innerQuery by remember { mutableStateOf("") }
    val text = query ?: innerQuery
    fun setQuery(v: String) { if (query == null) innerQuery = v; onQueryChange?.invoke(v) }
    var active by remember { mutableStateOf(if (text.isNotBlank()) 0 else -1) }
    // A controlled query that changes from outside moves the highlight as typing would.
    val lastText = remember { arrayOf(text) }
    if (lastText[0] != text) { lastText[0] = text; active = if (text.isNotBlank()) 0 else -1 }

    val inputFocus = remember { FocusRequester() }
    /** The field reports "not focused" when it first appears; only a focus it actually had can be lost. */
    val hadFocus = remember { booleanArrayOf(false) }
    val collapsedPx = with(density) { ArcControlHeight.md.toPx() }
    val fullPx = remember { floatArrayOf(with(density) { expandedWidth.toPx() }) }
    val width = remember { SpringValue(if (defaultExpanded) -1f else collapsedPx) }

    fun morphTo(goal: Float) {
        if (reduced) width.jump(goal)
        else width.animateTo(scope, goal, (if (goal >= width.value) ArcMotion.Spring.morph else ArcMotion.Spring.smooth).spec())
    }
    fun expand() {
        returnedFocus = false
        if (expanded) return
        expanded = true
        focused = true
        runCatching { inputFocus.requestFocus() }
        morphTo(fullPx[0])
        onExpandedChange?.invoke(true)
    }
    fun collapse(returnFocus: Boolean) {
        if (!expanded) return
        // Focus goes back to the button, and coming from the field it shows as :focus-visible.
        returnedFocus = returnFocus
        expanded = false
        focused = false
        setQuery("")
        active = -1
        focusManager.clearFocus()
        morphTo(collapsedPx)
        onExpandedChange?.invoke(false)
    }
    LaunchedEffect(Unit) { if (defaultExpanded) runCatching { inputFocus.requestFocus() } }

    val trimmed = text.trim()
    val results = remember(items, trimmed, maxResults) { if (trimmed.isNotEmpty()) rank(items, trimmed, maxResults) else emptyList() }
    val mode: SearchMode? = if (trimmed.isEmpty()) (if (suggestions.isNotEmpty()) SearchMode.Suggestions else null) else if (results.isNotEmpty()) SearchMode.Results else SearchMode.Empty
    val groups = remember(mode, suggestions, suggestionsLabel, results, items) {
        when (mode) {
            SearchMode.Suggestions -> listOf(SearchGroup(suggestionsLabel, suggestions))
            SearchMode.Results -> groupBy(results, items)
            else -> emptyList()
        }
    }
    val flat = groups.flatMap { it.items }
    val activeIndex = min(active, flat.size - 1)
    val activeItem = flat.getOrNull(activeIndex)
    val panelOpen = expanded && focused && mode != null

    fun choose(item: ArcExpandingSearchItem) { collapse(true); onSelect?.invoke(item) }

    val shellCoords = remember { arrayOfNulls<LayoutCoordinates>(2) }
    if (returnedFocus && !expanded) {
        val host = LocalOverlayHost.current
        DismissOnOutsidePress({ listOfNotNull(host?.boundsOf(shellCoords[0])) }) { returnedFocus = false }
    }
    if (expanded) {
        val host = LocalOverlayHost.current
        DismissOnOutsidePress({ listOfNotNull(host?.boundsOf(shellCoords[0]), host?.boundsOf(shellCoords[1])) }) {
            focused = false
            if (text.isBlank()) collapse(false) else focusManager.clearFocus()
        }
    }

    /* The shell's look. */
    val shellHover = remember { MutableInteractionSource() }
    val hovered by shellHover.collectIsHoveredAsState()
    val press = remember { MutableInteractionSource() }
    val pressScale by rememberPressScale(press, PressSpec(.97f, tween(ArcMotion.Duration.instant, easing = ArcMotion.Ease.spring), tween(ArcMotion.Duration.spring, easing = ArcMotion.Ease.spring)), enabled = !expanded)
    val fast = if (reduced) snap<Float>() else ArcMotion.tween(ArcMotion.Duration.fast)
    val inputFocused = expanded && focused
    val borderColor by animateCssColorAsState(
        when {
            inputFocused || (returnedFocus && !expanded) -> c.foreground
            expanded && hovered -> c.foreground
            expanded -> c.borderStrong
            else -> c.border
        }, fast,
    )
    val bg by animateCssColorAsState(if (!expanded && hovered) c.surfaceMuted else c.surface, fast)
    val ink by animateCssColorAsState(if (expanded || hovered || returnedFocus) c.foreground else c.textSecondary, fast)
    val inputAlpha = remember { Animatable(if (defaultExpanded) 1f else 0f) }
    LaunchedEffect(expanded) {
        if (expanded) inputAlpha.animateTo(1f, delayed(if (reduced) 0 else 80, tween(if (reduced) 150 else 200, easing = ArcMotion.Ease.enter)))
        else inputAlpha.animateTo(0f, tween(if (reduced) 100 else 80, easing = ArcMotion.Ease.standard))
    }
    val clear = remember { Animatable(0f) }
    val showClear = expanded && text.isNotEmpty()
    LaunchedEffect(showClear) {
        if (showClear) clear.animateTo(1f, if (reduced) tween(150) else ArcMotion.Spring.snappy.spec())
        else clear.animateTo(0f, tween(if (reduced) 100 else ArcMotion.Duration.instant, easing = ArcMotion.Ease.standard))
    }
    val clearFade = remember { Animatable(0f) }
    LaunchedEffect(showClear) {
        if (showClear) clearFade.animateTo(1f, tween(if (reduced) 150 else ArcMotion.Duration.fast))
        else clearFade.animateTo(0f, tween(if (reduced) 100 else ArcMotion.Duration.instant, easing = ArcMotion.Ease.standard))
    }

    val radiusMax = ArcControlHeight.md / 2
    val body = ArcTheme.fonts.body(ArcTextSize.sm)
    val shellCoordsRef = shellCoords
    val lastPanelTarget = remember { floatArrayOf(-1f) }

    @Composable
    fun Shell() {
        val wPx = width.value
        val open = ((wPx - collapsedPx) / max(1f, fullPx[0] - collapsedPx)).coerceIn(0f, 1f)
        val r = radiusMax - (radiusMax - ArcRadius.control) * open
        val shape = RoundedCornerShape(r)
        Box(
            Modifier.fillMaxSize()
                .onGloballyPositioned { shellCoordsRef.set(0, it) }
                .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
                .clip(shape)
                .background(bg)
                .hoverable(shellHover)
                .drawWithContent {
                    drawContent()
                    val sw = 1.dp.toPx()
                    drawRoundRect(borderColor, Offset(sw / 2, sw / 2), Size(this.size.width - sw, this.size.height - sw), CornerRadius(r.toPx() - sw / 2), style = Stroke(sw))
                },
        ) {
            // The glass sits at the leading edge: centered in the circle, it rides that edge to its place in the open field.
            ArcIconView(ArcIcon.Search, Modifier.offset(13.dp, 13.dp), size = 18.dp, color = ink, strokeWidth = 1.75f)
            Box(
                Modifier.fillMaxSize().padding(start = 39.dp, end = 41.dp).graphicsLayer { alpha = inputAlpha.value },
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(Modifier.width(with(density) { (fullPx[0] - 80f * density.density).coerceAtLeast(0f).toDp() }), contentAlignment = Alignment.CenterStart) {
                    if (text.isEmpty()) ArcText(placeholder ?: label, style = body, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicTextField(
                        value = text,
                        onValueChange = { v -> setQuery(v); active = if (v.isNotBlank()) 0 else -1 },
                        enabled = expanded,
                        singleLine = true,
                        textStyle = body.copy(color = c.foreground),
                        cursorBrush = SolidColor(c.foreground),
                        modifier = Modifier.fillMaxWidth().focusRequester(inputFocus)
                            .onFocusChanged { f ->
                                if (f.isFocused) { focused = true; hadFocus[0] = true }
                                else if (hadFocus[0] && expanded && focused) {
                                    focused = false
                                    if (text.isBlank()) collapse(false)
                                }
                            }
                            .onPreviewKeyEvent { e ->
                                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                when (e.key) {
                                    Key.Escape -> { collapse(true); true }
                                    Key.DirectionDown, Key.DirectionUp -> {
                                        if (!panelOpen || flat.isEmpty()) return@onPreviewKeyEvent false
                                        val step = if (e.key == Key.DirectionDown) 1 else -1
                                        active = if (activeIndex < 0) (if (step > 0) 0 else flat.size - 1) else (activeIndex + step + flat.size) % flat.size
                                        true
                                    }
                                    Key.Enter, Key.NumPadEnter -> { if (panelOpen && activeItem != null) { choose(activeItem); true } else false }
                                    else -> false
                                }
                            },
                    )
                }
            }
            if (clear.value > 0f || clearFade.value > 0f || showClear) {
                val clearHover = remember { MutableInteractionSource() }
                val ch by clearHover.collectIsHoveredAsState()
                val clearBg by animateCssColorAsState(if (ch) c.surfaceMuted else Color.Transparent, fast)
                val clearInk by animateCssColorAsState(if (ch) c.foreground else c.textMuted, fast)
                Box(
                    Modifier.align(Alignment.CenterEnd).padding(end = 8.dp).size(28.dp)
                        .motionFrame({
                            val s = if (reduced) 1f else .6f + .4f * clear.value
                            MotionFrame(alpha = clearFade.value, scale = s, blur = if (reduced) 0.dp else (2f * (1f - clearFade.value)).dp)
                        })
                        .clip(RoundedCornerShape(50)).background(clearBg).hoverable(clearHover)
                        .tapWithoutFocus(enabled = showClear) {
                            setQuery(""); active = -1; runCatching { inputFocus.requestFocus() }
                        }
                        .semantics { contentDescription = "Clear search" },
                    contentAlignment = Alignment.Center,
                ) { ArcIconView(ArcIcon.X, size = 16.dp, color = clearInk, strokeWidth = 1.75f) }
            }
            if (!expanded) {
                Box(
                    Modifier.fillMaxSize()
                        .clickable(interactionSource = press, indication = null, role = Role.Button) { expand() }
                        .semantics { contentDescription = label },
                )
            }
        }
    }

    /* The panel: shares the field's width, so on first open it unfolds out of the field; its height follows the content. */
    val panelAlpha = remember { Animatable(0f) }
    var panelMounted by remember { mutableStateOf(false) }
    val panelHeight = remember { SpringValue(0f) }
    val views = remember { mutableStateListOf<PanelView>() }
    if (panelOpen) {
        if (!panelMounted) { panelMounted = true; panelHeight.jump(0f); views.clear() }
        val top = views.lastOrNull { !it.leaving }
        if (top == null || top.mode != mode) {
            views.filter { !it.leaving }.forEach { it.leaving = true }
            views += PanelView(mode!!, initial = top == null && false).also { it.groups = groups; it.query = if (mode == SearchMode.Results) trimmed else ""; it.active = activeIndex }
        } else { top.groups = groups; top.query = if (mode == SearchMode.Results) trimmed else ""; top.active = activeIndex }
    }
    LaunchedEffect(panelOpen) {
        if (panelOpen) panelAlpha.animateTo(1f, tween(if (reduced) 150 else ArcMotion.Duration.fast, easing = ArcMotion.Ease.enter))
        else if (panelMounted) {
            panelAlpha.animateTo(0f, tween(if (reduced) 100 else ArcMotion.Duration.instant, easing = ArcMotion.Ease.standard))
            panelMounted = false
            views.clear()
        }
    }
    val windowH = with(density) { LocalWindowInfo.current.containerSize.height.toDp() }
    val bodyMax = min(352f, windowH.value * .6f).dp

    @Composable
    fun Panel() {
        val shape = RoundedCornerShape(ArcRadius.panel)
        Layout(
            content = {
                Box(
                    Modifier.padding(1.dp).verticalScrollIfNeeded(bodyMax).padding(6.dp),
                ) {
                    views.forEach { view ->
                        key(view) {
                            PanelViewContent(view, reduced, emptyHint, panelOpen, onGone = { views.remove(view) }, onHover = { active = it }, onChoose = { choose(it) })
                        }
                    }
                }
            },
            modifier = Modifier
                .onGloballyPositioned { shellCoordsRef.set(1, it) }
                .boxShadow(ArcTheme.shadows.floating.scaled(panelAlpha.value), shape)
                .graphicsLayer { alpha = panelAlpha.value }
                .clip(shape)
                .background(c.surfaceRaised)
                .drawWithContent {
                    drawContent()
                    val sw = 1.dp.toPx()
                    drawRoundRect(c.border, Offset(sw / 2, sw / 2), Size(this.size.width - sw, this.size.height - sw), CornerRadius(ArcRadius.panel.toPx() - sw / 2), style = Stroke(sw))
                },
        ) { measurables, constraints ->
            val bodyW = fullPx[0].toInt()
            val p = measurables[0].measure(Constraints(minWidth = bodyW, maxWidth = bodyW))
            val target = p.height.toFloat()
            if (reduced) panelHeight.jump(target)
            else if (panelHeight.value != target && !(panelHeight.isAnimating && lastPanelTarget[0] == target)) {
                lastPanelTarget[0] = target
                panelHeight.animateTo(scope, target, ArcMotion.Spring.smooth.spec())
            }
            val w = constraints.maxWidth
            val h = panelHeight.value.toInt().coerceAtLeast(0)
            layout(w, h) { p.place(0, 0) }
        }
    }

    Layout(
        content = {
            Box(Modifier.zIndex(1f)) { Shell() }
            if (panelMounted) Panel()
        },
        modifier = modifier.fillMaxWidth().zIndex(if (expanded || panelMounted) 40f else 0f),
    ) { measurables, constraints ->
        val h = ArcControlHeight.md.roundToPx()
        val lane = if (constraints.hasBoundedWidth) constraints.maxWidth else expandedWidth.roundToPx()
        val full = max(collapsedPx, min(expandedWidth.toPx(), lane.toFloat()))
        if (full != fullPx[0]) {
            fullPx[0] = full
            val goal = if (expanded) full else collapsedPx
            if (width.isAnimating) width.animateTo(scope, goal, ArcMotion.Spring.morph.spec()) else width.jump(goal)
        }
        if (width.value < 0f) width.jump(if (expanded) full else collapsedPx)
        val w = width.value.toInt().coerceAtLeast(1)
        val shell = measurables[0].measure(Constraints.fixed(w, h))
        val panel = measurables.getOrNull(1)?.measure(Constraints(minWidth = w, maxWidth = w))
        val laneW = max(lane, h)
        layout(laneW, h) {
            val x = if (end) laneW - w else 0
            shell.place(x, 0)
            panel?.place(x, h + 8.dp.roundToPx())
        }
    }
}


@Composable
private fun Modifier.verticalScrollIfNeeded(max: Dp): Modifier = heightIn(max = max).verticalScroll(rememberScrollState())

@Composable
private fun PanelViewContent(
    view: PanelView,
    reduced: Boolean,
    emptyHint: String,
    panelOpen: Boolean,
    onGone: () -> Unit,
    onHover: (Int) -> Unit,
    onChoose: (ArcExpandingSearchItem) -> Unit,
) {
    val c = ArcTheme.colors
    LaunchedEffect(view) { view.alpha.animateTo(1f, tween(if (reduced) 150 else ArcMotion.Duration.fast, easing = ArcMotion.Ease.enter)) }
    LaunchedEffect(view.leaving) {
        if (view.leaving) { view.alpha.animateTo(0f, tween(100, easing = ArcMotion.Ease.standard)); onGone() }
    }
    // A leaving view pops out of the flow (Motion's popLayout): it keeps its place but no longer sizes the body.
    Layout(
        content = {
            Box(Modifier.motionFrame({ MotionFrame(alpha = view.alpha.value, blur = if (reduced || view.leaving) 0.dp else (2f * (1f - view.alpha.value)).dp) })) {
                if (view.mode == SearchMode.Empty) {
                    Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        ArcText("No results for “${view.query.ifEmpty { lastEmptyQuery(view) }}”", style = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium), color = c.foreground)
                        ArcText(emptyHint, style = ArcTheme.fonts.body(ArcTextSize.xs), color = c.textMuted)
                    }
                } else {
                    SearchListbox(view, reduced, onHover = { if (!view.leaving && panelOpen) onHover(it) }, onChoose = { if (!view.leaving) onChoose(it) })
                }
            }
        },
    ) { m, constraints ->
        val p = m[0].measure(constraints)
        layout(p.width, if (view.leaving) 0 else p.height) { p.place(0, 0) }
    }
}

private fun lastEmptyQuery(view: PanelView) = view.query

private class RowSpot { var top = 0f; var height = 0f }

@Composable
private fun SearchListbox(view: PanelView, reduced: Boolean, onHover: (Int) -> Unit, onChoose: (ArcExpandingSearchItem) -> Unit) {
    val c = ArcTheme.colors
    val scope = rememberCoroutineScope()
    val groups = view.groups
    val flat = groups.flatMap { it.items }
    val layoutKey = flat.joinToString("|") { it.id }
    val activeItem = flat.getOrNull(view.active)

    // Layout positions, as offsetTop sees them: groups within the list, rows within their group.
    val groupTops = remember { HashMap<String, SpringValue>() }
    val groupLayout = remember { mutableStateMapOf<String, Float>() }
    val rowFlip = remember { HashMap<String, SpringValue>() }
    val rowLayout = remember { mutableStateMapOf<String, Pair<Float, Float>>() }
    val firstRender = remember { booleanArrayOf(true) }

    /* The highlight rides the active row; moving to another row, it starts where the old one was and springs home. */
    val travel = remember { SpringValue(0f) }
    val fade = remember { SpringValue(1f) }
    val last = remember { arrayOfNulls<Triple<String, String, Float>>(1) }
    val activeTop = activeItem?.let { item -> val gt = groupLayout[groupName(groups, item)]; val r = rowLayout[item.id]; if (gt != null && r != null) gt + r.first else null }
    if (activeItem == null) last[0] = null
    else if (activeTop != null) {
        val previous = last[0]
        if (previous?.first != activeItem.id) {
            last[0] = Triple(activeItem.id, layoutKey, activeTop)
            if (previous != null && previous.second == layoutKey && !reduced) {
                val v = travel.velocity
                travel.jump(previous.third + travel.value - activeTop)
                travel.animateTo(scope, 0f, ArcMotion.Spring.snappy.spec(), v)
            } else {
                travel.jump(0f)
                if (reduced) fade.jump(1f) else { fade.jump(0f); fade.animateTo(scope, 1f, tween(ArcMotion.Duration.instant, easing = ArcMotion.Ease.enter)) }
            }
        } else last[0] = Triple(activeItem.id, layoutKey, activeTop)
    }

    val listCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    Box(
        Modifier.fillMaxWidth().onPlaced { listCoords[0] = it }.drawBehind {
            val item = activeItem ?: return@drawBehind
            val gName = groupName(groups, item)
            val gt = groupLayout[gName] ?: return@drawBehind
            val r = rowLayout[item.id] ?: return@drawBehind
            val y = gt + (groupTops[gName]?.value ?: 0f) + r.first + (rowFlip[item.id]?.value ?: 0f) + travel.value
            drawRoundRect(
                mixOklab(c.foreground, Color.Transparent, .06f).let { it.copy(alpha = it.alpha * fade.value) },
                Offset(0f, y), Size(this.size.width, r.second), CornerRadius((ArcRadius.panel - 6.dp).toPx()),
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            groups.forEach { group ->
                key(group.name) {
                    val flipG = remember { SpringValue(0f) }
                    groupTops[group.name] = flipG
                    val appear = remember { Animatable(if (firstRender[0] || reduced) 1f else 0f) }
                    LaunchedEffect(Unit) { appear.animateTo(1f, tween(ArcMotion.Duration.fast, easing = ArcMotion.Ease.enter)) }
                    Column(
                        Modifier
                            .onPlaced { coords ->
                                val y = coords.positionInParent().y
                                val prev = groupLayout[group.name]
                                if (prev != null && prev != y && !reduced) {
                                    flipG.jump(prev + flipG.value - y)
                                    flipG.animateTo(scope, 0f, ArcMotion.Spring.smooth.spec())
                                }
                                if (prev != y) groupLayout[group.name] = y
                            }
                            .graphicsLayer { translationY = flipG.value; alpha = appear.value },
                    ) {
                        if (group.name.isNotEmpty()) {
                            ArcText(
                                group.name, Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
                                ArcTheme.fonts.body(ArcTextSize.xs, FontWeight.Medium), color = c.textMuted,
                            )
                        }
                        group.items.forEach { item ->
                            key(item.id) {
                                val flipR = remember { SpringValue(0f) }
                                rowFlip[item.id] = flipR
                                val rowAppear = remember { Animatable(if (firstRender[0] || reduced) 1f else 0f) }
                                LaunchedEffect(Unit) { rowAppear.animateTo(1f, tween(ArcMotion.Duration.fast, easing = ArcMotion.Ease.enter)) }
                                val position = flat.indexOf(item)
                                val isActive = position == view.active
                                val latestHover by rememberUpdatedState({ if (!isActive) onHover(position) })
                                val iconInk by animateCssColorAsState(if (isActive) c.foreground else c.textMuted, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                        .onPlaced { coords ->
                                            val y = coords.positionInParent().y
                                            val prev = rowLayout[item.id]
                                            if (prev != null && prev.first != y && !reduced) {
                                                flipR.jump(prev.first + flipR.value - y)
                                                flipR.animateTo(scope, 0f, ArcMotion.Spring.smooth.spec())
                                            }
                                            val next = y to coords.size.height.toFloat()
                                            if (prev != next) rowLayout[item.id] = next
                                        }
                                        .graphicsLayer { translationY = flipR.value; alpha = rowAppear.value }
                                        .pointerInput(Unit) {
                                            awaitPointerEventScope {
                                                while (true) {
                                                    val e = awaitPointerEvent()
                                                    if (e.type == PointerEventType.Move || e.type == PointerEventType.Enter) latestHover()
                                                }
                                            }
                                        }
                                        .tapWithoutFocus { onChoose(item) }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    if (item.icon != null) Box(Modifier.width(18.dp), contentAlignment = Alignment.Center) { ArcIconView(item.icon, size = 16.dp, color = iconInk, strokeWidth = 1.75f) }
                                    Column {
                                        ArcText(highlightMatch(item.title, view.query), style = ArcTheme.fonts.body(ArcTextSize.sm), color = c.foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (item.meta != null) ArcText(item.meta, style = ArcTheme.fonts.body(ArcTextSize.xs), color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) { firstRender[0] = false }
}

private fun groupName(groups: List<SearchGroup>, item: ArcExpandingSearchItem): String =
    groups.firstOrNull { g -> g.items.any { it.id == item.id } }?.name ?: ""

/** A click that leaves focus where it is, like a web control that prevents default on mousedown: the field stays focused. */
private fun Modifier.tapWithoutFocus(enabled: Boolean = true, onTap: () -> Unit): Modifier = if (!enabled) this else composed {
    val latest by rememberUpdatedState(onTap)
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            down.consume()
            val up = waitForUpOrCancellation()
            if (up != null) { up.consume(); latest() }
        }
    }
}
