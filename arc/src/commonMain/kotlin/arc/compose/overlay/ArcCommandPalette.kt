package arc.compose.overlay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import arc.compose.components.fields.GhostIconButton
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.presence
import arc.compose.motion.springWidth
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class ArcCommandItem(
    val id: String, val label: String, val description: String? = null, val group: String? = null,
    val keywords: List<String> = emptyList(), val icon: ArcIcon? = null, val shortcut: String? = null,
)

private class Ranked(val item: ArcCommandItem, val score: Int, val ranges: List<IntRange>, val order: Int)

private fun Char.isWordChar() = isLetterOrDigit()
/** The first index where [word] starts a word of [text], or -1. */
private fun wordStart(text: String, word: String): Int {
    var at = text.indexOf(word)
    while (at != -1) { if (at == 0 || !text[at - 1].isWordChar()) return at; at = text.indexOf(word, at + 1) }
    return -1
}
/** Letters typed in order, starting at a word, within a short span. */
private fun subsequence(text: String, word: String): List<IntRange>? {
    if (word.length < 2) return null
    var start = text.indexOf(word[0])
    while (start != -1) {
        if (!(start > 0 && text[start - 1].isWordChar())) {
            val ranges = mutableListOf(start..start)
            var at = start
            for (i in 1 until word.length) {
                at = text.indexOf(word[i], at + 1); if (at == -1) break
                val last = ranges.last(); if (last.last + 1 == at) ranges[ranges.lastIndex] = last.first..at else ranges += at..at
            }
            if (at != -1 && at - start < word.length * 3) return ranges
        }
        start = text.indexOf(word[0], start + 1)
    }
    return null
}
private fun scoreWord(item: ArcCommandItem, label: String, word: String): Pair<Int, List<IntRange>>? {
    val inLabel = wordStart(label, word)
    if (inLabel == 0) return 100 to listOf(0 until word.length)
    if (inLabel > 0) return 80 to listOf(inLabel until inLabel + word.length)
    val inside = if (word.length >= 3) label.indexOf(word) else -1
    if (inside > 0) return 50 to listOf(inside until inside + word.length)
    if (item.keywords.any { wordStart(it.lowercase(), word) != -1 }) return 40 to emptyList()
    if (item.description != null && wordStart(item.description.lowercase(), word) != -1) return 25 to emptyList()
    return subsequence(label, word)?.let { 10 to it }
}
/** Every word must match somewhere; best matches first, ties keep the given order. */
private fun rank(items: List<ArcCommandItem>, query: String): List<Ranked> {
    val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return items.mapIndexed { i, it -> Ranked(it, 0, emptyList(), i) }
    return items.mapIndexedNotNull { order, item ->
        val label = item.label.lowercase(); var score = 0; val ranges = mutableListOf<IntRange>()
        for (w in words) { val m = scoreWord(item, label, w) ?: return@mapIndexedNotNull null; score += m.first; ranges += m.second }
        Ranked(item, score, ranges, order)
    }.sortedWith(compareBy({ -it.score }, { it.order }))
}

/**
 * Port of registry/components/command-palette: ranked search (a prefix ranks first, then word starts, substrings,
 * keywords, descriptions and letters typed in order), matched letters in medium weight, one highlight following the active
 * row on the snappy spring, and a results frame that springs to the list height as it filters.
 */
@Composable
fun ArcCommandPalette(
    items: List<ArcCommandItem>,
    modifier: Modifier = Modifier,
    placeholder: String = "Search commands",
    onSelect: ((ArcCommandItem) -> Unit)? = null,
    onClose: (() -> Unit)? = null,
    initialQuery: String = "",
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    var query by remember { mutableStateOf(initialQuery) }
    var activeIndex by remember { mutableStateOf<Int?>(null) }
    val ranked = remember(items, query) { rank(items, query) }
    val grouped = ranked.groupBy { it.item.group ?: "Actions" }
    val flat = grouped.values.flatten().map { it.item }
    val safeActive = if (flat.isEmpty()) -1 else minOf(activeIndex ?: 0, flat.lastIndex)
    val activeId = flat.getOrNull(safeActive)?.id
    // The palette opens up from 6dp below and .98.
    val appear = remember { Animatable(if (reduced) 1f else 0f) }
    val appearAlpha = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { launch { appear.animateTo(1f, ArcMotion.Spring.smooth.spec()) }; appearAlpha.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.enter)) }
    val shape = RoundedCornerShape(ArcRadius.panel)
    val narrow = with(density) { androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width.toDp() } <= 480.dp
    Column(
        modifier.fillMaxWidth().graphicsLayer { alpha = appearAlpha.value; translationY = (6f * (1f - appear.value)).dp.toPx(); val s = .98f + .02f * appear.value; scaleX = s; scaleY = s; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, 0f) }
            .boxShadow(ArcTheme.shadows.floating, shape).background(c.surface, shape).border(1.dp, c.border, shape).padding(1.dp)
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.DirectionDown -> { activeIndex = minOf(safeActive + 1, maxOf(flat.lastIndex, 0)); true }
                    Key.DirectionUp -> { activeIndex = maxOf(safeActive - 1, 0); true }
                    Key.MoveHome -> { activeIndex = 0; true }
                    Key.MoveEnd -> { activeIndex = maxOf(flat.lastIndex, 0); true }
                    Key.Enter -> { flat.getOrNull(safeActive)?.let { onSelect?.invoke(it); query = ""; activeIndex = null }; true }
                    Key.Escape -> { if (query.isNotEmpty()) { query = ""; activeIndex = null } else onClose?.invoke(); true }
                    else -> false
                }
            },
    ) {
        val focus = remember { MutableInteractionSource() }
        val focused by focus.collectIsFocusedAsState()
        val rowBg by animateColorAsState(if (focused) c.surfaceMuted else c.surface.copy(alpha = 0f), if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
        Row(
            Modifier.fillMaxWidth().defaultMinSize(minHeight = 54.dp).background(rowBg)
                .drawBehind { drawLine(c.borderSubtle, Offset(0f, size.height - .5.dp.toPx()), Offset(size.width, size.height - .5.dp.toPx()), 1.dp.toPx()) }
                .padding(horizontal = if (narrow) 11.dp else 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (narrow) 8.dp else 10.dp),
        ) {
            Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) { ArcIconView(ArcIcon.Search, size = 18.dp, color = c.textMuted, strokeWidth = 1.75f) }
            val style = ArcTheme.fonts.control(ArcTextSize.sm, FontWeight.Normal)
            BasicTextField(query, { query = it; activeIndex = null }, Modifier.weight(1f).padding(horizontal = 2.dp, vertical = 1.dp), textStyle = style.copy(color = c.foreground),
                singleLine = true, interactionSource = focus, cursorBrush = SolidColor(c.foreground),
                decorationBox = { inner -> Box { if (query.isEmpty()) ArcText(placeholder, style = style, color = c.textMuted, maxLines = 1); inner() } })
            AnimatedVisibility(query.isNotEmpty(), enter = EnterTransition.None, exit = ExitTransition.None) {
                val m = if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.Instant, MotionSpecs.Instant)
                else presence(MotionFrame(alpha = 0f, scale = .6f, blur = ArcMotion.Blur.subtle.dp), MotionFrame(alpha = 0f, scale = .6f, blur = ArcMotion.Blur.subtle.dp),
                    MotionSpecs(tween(ArcMotion.Duration.instant), ArcMotion.Spring.snappy.spec(), tween(ArcMotion.Duration.instant)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)))
                Box(m) { GhostIconButton(ArcIcon.X, 24.dp, 15.dp, "Clear search", 1f, restColor = c.textMuted) { query = ""; activeIndex = null } }
            }
            if (onClose != null) Box(Modifier.height(24.dp).defaultMinSize(minWidth = 27.dp).border(1.dp, c.borderSubtle, RoundedCornerShape(7.dp)).clickable { onClose() }.padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                ArcText("Esc", style = ArcTheme.fonts.control(ArcTextSize.xs, FontWeight.Medium).copy(lineHeight = 1.em), color = c.textMuted)
            }
            if (!narrow) Box(Modifier.height(24.dp).defaultMinSize(minWidth = 38.dp).background(c.surfaceMuted, RoundedCornerShape(7.dp)).border(1.dp, c.border, RoundedCornerShape(7.dp)).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                ArcText("⌘ K", style = ArcTheme.fonts.body(ArcTextSize.xs, FontWeight.Medium).copy(lineHeight = 1.em, fontFeatureSettings = "tnum"), color = c.textMuted)
            }
        }
        // The frame follows the list height on the smooth spring.
        Box(Modifier.fillMaxWidth().springHeight(reduced)) {
            if (flat.isEmpty()) EmptyResults(query.trim(), reduced)
            else Results(grouped, flat, activeId, narrow, reduced, onActive = { activeIndex = it }) { onSelect?.invoke(it); query = ""; activeIndex = null }
        }
    }
}

@Composable
private fun Modifier.springHeight(reduced: Boolean): Modifier {
    val h = remember { Animatable(-1f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    return layout { m, cs ->
        val p = m.measure(cs.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
        val target = p.height.toFloat()
        if (h.value < 0f || reduced) scope.launch { h.snapTo(target) } else if (h.targetValue != target) scope.launch { h.animateTo(target, ArcMotion.Spring.smooth.spec()) }
        val hh = if (h.value < 0f) p.height else h.value.roundToInt()
        layout(p.width, hh) { p.place(0, 0) }
    }.then(Modifier.graphicsLayer { clip = true })
}

@Composable
private fun EmptyResults(query: String, reduced: Boolean) {
    val c = ArcTheme.colors
    val a = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)) }
    Column(Modifier.fillMaxWidth().motionFrameEmpty(a.value).padding(start = 12.dp, end = 12.dp, top = 26.dp, bottom = 28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(32.dp).padding(bottom = 0.dp), contentAlignment = Alignment.Center) { ArcIconView(ArcIcon.Search, size = 20.dp, color = c.textMuted) }
        ArcText("No results for “$query”", Modifier.padding(top = 5.dp), style = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium), color = c.foreground, maxLines = 1)
        ArcText("Try a different word or clear the search.", style = ArcTheme.fonts.body(ArcTextSize.xs), color = c.textSecondary)
    }
}

private fun Modifier.motionFrameEmpty(p: Float) = graphicsLayer { alpha = p; translationY = (6f * (1f - p)).dp.toPx() }

@Composable
private fun Results(grouped: Map<String, List<Ranked>>, flat: List<ArcCommandItem>, activeId: String?, narrow: Boolean, reduced: Boolean, onActive: (Int) -> Unit, onChoose: (ArcCommandItem) -> Unit) {
    val c = ArcTheme.colors
    val density = LocalDensity.current
    val tops = remember { mutableStateMapOf<String, Pair<Float, Float>>() }
    val hy = remember { Animatable(0f) }; val hh = remember { Animatable(0f) }; val ha = remember { Animatable(0f) }
    var shown by remember { mutableStateOf(false) }
    val target = activeId?.let { tops[it] }
    LaunchedEffect(activeId, target) {
        if (target == null) { shown = false; ha.animateTo(0f, tween(if (reduced) 0 else 100)); return@LaunchedEffect }
        if (!shown || reduced) { hy.snapTo(target.first); hh.snapTo(target.second) } else { launch { hy.animateTo(target.first, ArcMotion.Spring.snappy.spec()) }; launch { hh.animateTo(target.second, ArcMotion.Spring.snappy.spec()) } }
        shown = true; ha.animateTo(1f, tween(if (reduced) 0 else 80))
    }
    val pad = if (narrow) 6.dp else 8.dp
    Box(Modifier.fillMaxWidth().heightIn(max = 342.dp).verticalScroll(rememberScrollState()).padding(horizontal = pad, vertical = 6.dp)) {
        Box(Modifier.fillMaxWidth().offset { IntOffset(0, hy.value.toInt()) }.height(with(density) { hh.value.toDp() }).graphicsLayer { alpha = ha.value }.background(c.surfaceMuted, RoundedCornerShape(8.dp)))
        Column {
            var groupTop by remember { mutableStateOf(mapOf<String, Float>()) }
            grouped.entries.forEachIndexed { gi, (group, entries) ->
                key(group) {
                    var gy by remember { mutableStateOf(0f) }
                    Column(Modifier.padding(top = if (gi > 0) 6.dp else 0.dp).onPlaced { gy = it.positionInParent().y }) {
                        ArcText(group, Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 4.dp), style = ArcTheme.fonts.body(ArcTextSize.xs, FontWeight.Medium), color = c.textMuted)
                        entries.forEach { r ->
                            key(r.item.id) {
                                val index = flat.indexOf(r.item)
                                ResultRow(r, r.item.id == activeId, narrow, Modifier.onPlaced { tops[r.item.id] = (gy + it.positionInParent().y) to it.size.height.toFloat() }, onHover = { onActive(index) }) { onChoose(r.item) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultRow(r: Ranked, active: Boolean, narrow: Boolean, modifier: Modifier, onHover: () -> Unit, onChoose: () -> Unit) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    LaunchedEffect(hovered) { if (hovered) onHover() }
    val iconColor by animateColorAsState(if (active) c.foreground else c.textMuted, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    Row(
        modifier.fillMaxWidth().height(38.dp).hoverable(source).clickable(source, indication = null, onClick = onChoose).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (narrow) 8.dp else 10.dp),
    ) {
        ArcIconView(r.item.icon ?: ArcIcon.Command, size = 16.dp, color = iconColor)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ArcText(highlighted(r.item.label, r.ranges), style = ArcTheme.fonts.control(ArcTextSize.sm, FontWeight.Normal).copy(letterSpacing = 0.sp), color = c.foreground)
            if (r.item.description != null) ArcText(r.item.description, Modifier.weight(1f, fill = false), style = ArcTheme.fonts.control(ArcTextSize.xs, FontWeight.Normal), color = c.textSecondary, maxLines = 1)
        }
        if (r.item.shortcut != null && !narrow) Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            r.item.shortcut.split(Regex("\\s+|\\+(?=.)")).filter { it.isNotEmpty() }.forEach { k ->
                Box(Modifier.height(20.dp).defaultMinSize(minWidth = 20.dp).background(c.surface, RoundedCornerShape(5.dp)).border(1.dp, c.border, RoundedCornerShape(5.dp)).padding(horizontal = 5.dp), contentAlignment = Alignment.Center) {
                    ArcText(k, style = ArcTheme.fonts.body(11.sp, FontWeight.Medium).copy(lineHeight = 1.em), color = c.textMuted)
                }
            }
        }
    }
}

/** The label with its matched letters in medium weight. */
private fun highlighted(text: String, ranges: List<IntRange>): AnnotatedString = buildAnnotatedString {
    val marked = BooleanArray(text.length)
    ranges.forEach { r -> for (i in r) if (i in text.indices) marked[i] = true }
    var i = 0
    while (i < text.length) {
        var end = i; while (end < text.length && marked[end] == marked[i]) end++
        if (marked[i]) withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(text.substring(i, end)) } else append(text.substring(i, end))
        i = end
    }
}
