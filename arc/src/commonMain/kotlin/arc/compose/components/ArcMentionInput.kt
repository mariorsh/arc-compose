package arc.compose.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.foundation.Image
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import arc.compose.color.animateCssColorAsState
import arc.compose.motion.ArcMotion
import arc.compose.motion.ArcSpring
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.SpringValue
import arc.compose.motion.presence
import arc.compose.overlay.LocalOverlayHost
import arc.compose.overlay.Portal
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class ArcMentionKind { Person, Channel }

/** [role] is one short line under the name; [avatar] a portrait, with initials when it is missing. */
data class ArcMentionPerson(val id: String, val name: String, val role: String? = null, val avatar: Painter? = null)

data class ArcMentionChannel(val id: String, val name: String, val description: String? = null, val members: Int? = null)

/** A mention inside the text. [start] and [end] are character offsets; the text between them is `@label` or `#label`. */
data class ArcMention(val kind: ArcMentionKind, val id: String, val label: String, val start: Int, val end: Int)

data class ArcMentionValue(val text: String = "", val mentions: List<ArcMention> = emptyList())

enum class ArcMentionPlacement { Auto, Top, Bottom }

private fun symbolOf(kind: ArcMentionKind) = if (kind == ArcMentionKind.Person) "@" else "#"
fun mentionText(kind: ArcMentionKind, label: String) = "${symbolOf(kind)}$label"

/** Turns a value into storage friendly text, `<@id>` for people and `<#id>` for channels by default. */
fun serializeMentions(value: ArcMentionValue, format: (ArcMention) -> String = { "<${symbolOf(it.kind)}${it.id}>" }): String {
    val out = StringBuilder()
    var at = 0
    for (m in value.mentions.sortedBy { it.start }) { out.append(value.text, at, m.start).append(format(m)); at = m.end }
    return out.append(value.text.substring(at)).toString()
}

/** Moves mentions along with an edit and drops any the edit touched. [hint] is the caret before the edit, which settles repeated characters. */
private fun reconcile(previous: ArcMentionValue, text: String, hint: Int): List<ArcMention> {
    val a = previous.text
    var prefix = 0
    val maxPrefix = min(min(a.length, text.length), max(0, hint))
    while (prefix < maxPrefix && a[prefix] == text[prefix]) prefix++
    var suffix = 0
    while (suffix < a.length - prefix && suffix < text.length - prefix && a[a.length - 1 - suffix] == text[text.length - 1 - suffix]) suffix++
    val oldEnd = a.length - suffix
    val delta = text.length - a.length
    return previous.mentions.mapNotNull { m ->
        when {
            m.end <= prefix -> m
            m.start >= oldEnd -> m.copy(start = m.start + delta, end = m.end + delta)
            else -> null
        }
    }.filter { it.end <= text.length && text.substring(it.start, it.end) == mentionText(it.kind, it.label) }
}

private data class MentionTrigger(val kind: ArcMentionKind, val start: Int, val query: String)

private val OpenerBefore = Regex("[\\s(\\[{\"']")
private val PersonQuery = Regex("^[^\\s@#]*( [^\\s@#]*)?$")
private val ChannelQuery = Regex("^[^\\s@#]*$")

private fun findTrigger(text: String, caret: Int, mentions: List<ArcMention>, people: Boolean, channels: Boolean): MentionTrigger? {
    var index = caret - 1
    while (index >= 0 && index >= caret - 48) {
        val ch = text[index]
        if (ch == '\n') return null
        if (ch != '@' && ch != '#') { index--; continue }
        val kind = if (ch == '@') ArcMentionKind.Person else ArcMentionKind.Channel
        if (!(if (kind == ArcMentionKind.Person) people else channels)) return null
        if (index > 0 && !OpenerBefore.matches(text[index - 1].toString())) return null
        if (mentions.any { index >= it.start && index < it.end }) return null
        val query = text.substring(index + 1, caret)
        val shape = if (kind == ArcMentionKind.Person) PersonQuery else ChannelQuery
        return if (shape.matches(query)) MentionTrigger(kind, index, query) else null
    }
    return null
}

private val WordSplit = Regex("[\\s\\-_.]+")
private fun rank(label: String, extra: String, query: String): Int {
    val name = label.lowercase()
    if (query.isEmpty()) return 1
    if (name.startsWith(query)) return 4
    if (name.split(WordSplit).any { it.startsWith(query) }) return 3
    if (query in name) return 2
    return if (query in extra.lowercase()) 1 else 0
}

private fun initialsOf(name: String) = name.split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2).joinToString("") { it.first().uppercase() }

private sealed class Suggestion {
    abstract val id: String
    abstract val name: String
    data class Person(val item: ArcMentionPerson) : Suggestion() { override val id get() = item.id; override val name get() = item.name }
    data class Channel(val item: ArcMentionChannel) : Suggestion() { override val id get() = item.id; override val name get() = item.name }
    val kind get() = if (this is Person) ArcMentionKind.Person else ArcMentionKind.Channel
}

private val Glide = ArcSpring.visual(.3f)
private val Grow = ArcSpring.visual(.4f)
private const val POPOVER_WIDTH = 272
/** Inter's ascent and descent per em: an inline box's content area, which a token's 1px padding wraps. */
private const val INTER_ASCENT = .96875f
private const val INTER_DESCENT = .2412f

/** What one popover shows; a leaving popover keeps the last one while it fades. */
private class PopoverSnapshot(
    val kind: ArcMentionKind, val query: String, val suggestions: List<Suggestion>, val active: Int,
    val x: Float, val y: Float, val above: Boolean,
)

private class PopoverLayer(val key: Int) {
    val visible = MutableTransitionState(false).apply { targetState = true }
    var snapshot by mutableStateOf<PopoverSnapshot?>(null)
}

/**
 * A text area with `@` people and `#` channel mentions. Mentions are atomic: the caret steps over them and one
 * Backspace removes the whole token. The value carries plain text plus a structured `mentions` list with offsets,
 * ready to store or notify.
 *
 * Leave [people] or [channels] empty to turn that kind of mention off. With [submitOnEnter], Enter calls [onSubmit] and
 * Shift+Enter adds a line. The field grows from [minRows] to [maxRows] rows, then scrolls. Suggestions open below the
 * trigger, or above it with [ArcMentionPlacement.Top], or wherever there is room with [ArcMentionPlacement.Auto].
 */
@Composable
fun ArcMentionInput(
    modifier: Modifier = Modifier,
    value: ArcMentionValue? = null,
    defaultValue: ArcMentionValue = ArcMentionValue(),
    onValueChange: (ArcMentionValue) -> Unit = {},
    people: List<ArcMentionPerson> = emptyList(),
    channels: List<ArcMentionChannel> = emptyList(),
    onMentionAdd: (ArcMention) -> Unit = {},
    onSubmit: (ArcMentionValue) -> Unit = {},
    submitOnEnter: Boolean = false,
    placeholder: String? = null,
    minRows: Int = 1,
    maxRows: Int = 8,
    placement: ArcMentionPlacement = ArcMentionPlacement.Auto,
    maxSuggestions: Int = 6,
    disabled: Boolean = false,
    label: String? = null,
    focusRequester: FocusRequester = remember { FocusRequester() },
) {
    val c = ArcTheme.colors
    val fonts = ArcTheme.fonts
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val host = LocalOverlayHost.current

    var inner by remember { mutableStateOf(defaultValue) }
    val current = value ?: inner
    val live = remember { arrayOf(current) }
    live[0] = current
    val lastCaret = remember { intArrayOf(0) }

    var field by remember { mutableStateOf(TextFieldValue(current.text, TextRange(current.text.length))) }
    // A value from outside (controlled) puts the caret at the end, as a textarea does when React sets its value.
    if (field.text != current.text) field = TextFieldValue(current.text, TextRange(current.text.length))
    var focused by remember { mutableStateOf(false) }
    var dismissed by remember { mutableStateOf<Int?>(null) }
    var active by remember { mutableStateOf(0) }

    fun commit(next: ArcMentionValue) {
        live[0] = next
        if (value == null) inner = next
        onValueChange(next)
    }

    val caret: Int? = if (focused && field.selection.collapsed) field.selection.start else null
    val trigger = caret?.let { findTrigger(current.text, min(it, current.text.length), current.mentions, people.isNotEmpty(), channels.isNotEmpty()) }
    val suggestions: List<Suggestion> = if (trigger == null) emptyList() else {
        val q = trigger.query.lowercase().trim()
        val scored = if (trigger.kind == ArcMentionKind.Person) people.map { Suggestion.Person(it) to rank(it.name, it.role ?: "", q) }
        else channels.map { Suggestion.Channel(it) to rank(it.name, it.description ?: "", q) }
        scored.filter { it.second > 0 }.sortedByDescending { it.second }.take(maxSuggestions).map { it.first }
    }
    // A sentence that simply continues after an unmatched name closes the list instead of showing an empty state.
    val open = focused && !disabled && trigger != null && trigger.start != dismissed && (suggestions.isNotEmpty() || ' ' !in trigger.query)
    val activeIndex = min(active, max(0, suggestions.size - 1))
    val queryKey = trigger?.let { "${it.start}:${it.query}" } ?: ""
    val lastQueryKey = remember { arrayOf(queryKey) }
    if (lastQueryKey[0] != queryKey) { lastQueryKey[0] = queryKey; active = 0 }
    if (dismissed != null && trigger?.start != dismissed) dismissed = null

    /** The caret never rests inside a token: arrow keys hop over it; a click lands on the nearest edge. */
    fun snapSelection(sel: TextRange, mentions: List<ArcMention>): TextRange {
        var start = sel.start
        var end = sel.end
        val collapsed = start == end
        for (m in mentions) {
            if (collapsed && start > m.start && start < m.end) {
                val stepped = abs(start - lastCaret[0]) == 1
                val forward = start > lastCaret[0]
                start = if (stepped) (if (forward) m.end else m.start) else if (start - m.start < m.end - start) m.start else m.end
                end = start
            } else if (!collapsed) {
                if (sel.min > m.start && sel.min < m.end) { if (start <= end) start = m.start else end = m.start }
                if (sel.max > m.start && sel.max < m.end) { if (start <= end) end = m.end else start = m.end }
            }
        }
        return TextRange(start, end)
    }

    fun onFieldChange(tf: TextFieldValue) {
        var mentions = live[0].mentions
        if (tf.text != live[0].text) {
            mentions = reconcile(live[0], tf.text, lastCaret[0])
            commit(ArcMentionValue(tf.text, mentions))
        }
        val sel = snapSelection(tf.selection, mentions)
        lastCaret[0] = sel.start
        field = tf.copy(selection = sel)
    }

    /** Replaces [from, to) with [text], adding [added] as a mention once it sits in the new text. */
    fun replace(text: String, from: Int, to: Int, added: ArcMention?) {
        val cur = live[0]
        val nextText = cur.text.substring(0, from) + text + cur.text.substring(to)
        val mentions = reconcile(cur, nextText, from).toMutableList()
        if (added != null && nextText.length >= added.end && nextText.substring(added.start, added.end) == mentionText(added.kind, added.label)) mentions.add(added)
        mentions.sortBy { it.start }
        val next = ArcMentionValue(nextText, mentions)
        commit(next)
        if (added != null) onMentionAdd(added)
        val at = from + text.length
        lastCaret[0] = at
        field = TextFieldValue(nextText, TextRange(at))
    }

    fun choose(s: Suggestion?) {
        if (s == null || trigger == null || caret == null) return
        val token = mentionText(s.kind, s.name)
        val added = ArcMention(s.kind, s.id, s.name, trigger.start, trigger.start + token.length)
        val after = current.text.getOrNull(caret)
        replace(if (after == null || !after.isWhitespace()) "$token " else token, trigger.start, caret, added)
    }

    // ---- Layout ----
    val textStyle = fonts.body(ArcTextSize.base).copy(lineHeight = 24.sp, color = c.foreground)
    var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    val padV = 11f
    val minH = 24f * minRows + 2 * padV
    val maxH = 24f * max(minRows, maxRows) + 2 * padV
    val height = remember { SpringValue(-1f) }
    val contentH = layoutResult?.let { with(density) { it.size.height.toDp().value } + 2 * padV } ?: minH
    val target = contentH.coerceIn(minH, maxH)
    LaunchedEffect(target) {
        if (height.value < 0f || reduced) height.jump(target)
        else if (abs(height.value - target) > .5f) height.animateTo(scope, target, Grow.spec())
    }
    if (height.value < 0f) height.jump(target)
    val scroll = rememberScrollState()

    val borderColor by animateCssColorAsState(if (focused) c.borderStrong else c.border, tween(ArcMotion.Duration.fast, easing = ArcMotion.Ease.standard))
    val tokenPerson = c.accentSubtle
    val tokenChannel = c.foreground.copy(alpha = .07f)
    val transformation = remember(current.mentions, c) {
        VisualTransformation { text ->
            val styled = buildAnnotatedString {
                append(text)
                for (m in current.mentions) if (m.end <= text.length) addStyle(SpanStyle(color = if (m.kind == ArcMentionKind.Person) c.accentStrong else c.foreground), m.start, m.end)
            }
            TransformedText(styled, OffsetMapping.Identity)
        }
    }

    // ---- Anchor: the popover hangs from the trigger character ----
    val rootCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var rootWidth by remember { mutableStateOf(0f) }
    val window = LocalWindowInfo.current
    fun anchorOf(t: MentionTrigger): Triple<Float, Float, Boolean>? {
        val layout = layoutResult ?: return null
        if (t.start > layout.layoutInput.text.length) return null
        val fs = 16f
        val px = with(density) { 1.dp.toPx() }
        val line = layout.getLineForOffset(t.start)
        val charX = layout.getHorizontalPosition(t.start, true) / px
        // An empty inline marker's offsetTop is the top of its content area: baseline minus the font's ascent.
        val markerTop = (layout.getLineBaseline(line) / px - INTER_ASCENT * fs).roundToInt()
        val markerLeft = (14 + charX).roundToInt()
        val x = max(0f, min(markerLeft - 10f, rootWidth - POPOVER_WIDTH))
        val top = padV + markerTop - scroll.value / px
        val rootTop = rootCoords[0]?.takeIf { it.isAttached }?.positionInWindow()?.y?.div(px) ?: 0f
        val winH = window.containerSize.height / px
        val roomBelow = winH - (rootTop + top + 24f)
        val above = placement == ArcMentionPlacement.Top || (placement == ArcMentionPlacement.Auto && roomBelow < 300 && rootTop + top > roomBelow)
        return Triple(x, if (above) top - 6 else top + 24 + 6, above)
    }

    // ---- Popover layers: each trigger gets its own popover; the old one leaves as the new one enters ----
    val layers = remember { mutableStateListOf<PopoverLayer>() }
    val anchor = if (open) anchorOf(trigger!!) else null
    val shownKey = if (open && anchor != null) trigger!!.start else null
    val currentLayer = layers.lastOrNull { it.visible.targetState }
    if (currentLayer != null && currentLayer.key != shownKey) currentLayer.visible.targetState = false
    if (shownKey != null && (currentLayer == null || currentLayer.key != shownKey)) layers.add(PopoverLayer(shownKey))
    layers.lastOrNull { it.visible.targetState }?.let { l ->
        if (anchor != null && trigger != null) l.snapshot = PopoverSnapshot(trigger.kind, trigger.query, suggestions, activeIndex, anchor.first, anchor.second, anchor.third)
    }
    layers.removeAll { !it.visible.targetState && !it.visible.currentState && it.visible.isIdle }

    Box(
        modifier.then(Modifier.fillMaxWidth())
            .then(if (disabled) Modifier.alpha(.55f) else Modifier)
            .onGloballyPositioned { rootCoords[0] = it; rootWidth = it.size.width / density.density },
    ) {
        Box(
            Modifier.fillMaxWidth()
                .layout { m, cs ->
                    val h = ((height.value + 2f) * density.density).roundToInt()
                    val p = m.measure(cs.copy(minHeight = h, maxHeight = h))
                    layout(p.width, h) { p.place(0, 0) }
                }
                .background(c.surface, RoundedCornerShape(ArcRadius.control))
                .border(1.dp, borderColor, RoundedCornerShape(ArcRadius.control))
                .padding(1.dp)
                .clip(RoundedCornerShape(ArcRadius.control - 1.dp))
                .verticalScroll(scroll),
        ) {
            CompositionLocalProvider(LocalTextSelectionColors provides TextSelectionColors(c.foreground, c.accent.copy(alpha = .24f))) {
                BasicTextField(
                    value = field,
                    onValueChange = ::onFieldChange,
                    enabled = !disabled,
                    textStyle = textStyle,
                    cursorBrush = SolidColor(c.foreground),
                    visualTransformation = transformation,
                    onTextLayout = { layoutResult = it },
                    modifier = Modifier.fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { focused = it.isFocused }
                        .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
                        .onPreviewKeyEvent { e ->
                            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            val sel = field.selection
                            lastCaret[0] = sel.start
                            if (open) {
                                when (e.key) {
                                    Key.DirectionDown, Key.DirectionUp -> {
                                        if (suggestions.isNotEmpty()) active = (activeIndex + (if (e.key == Key.DirectionDown) 1 else -1) + suggestions.size) % suggestions.size
                                        return@onPreviewKeyEvent true
                                    }
                                    Key.Enter, Key.NumPadEnter, Key.Tab -> if (suggestions.isNotEmpty() && !e.isShiftPressed) { choose(suggestions[activeIndex]); return@onPreviewKeyEvent true }
                                    Key.Escape -> { dismissed = trigger?.start; return@onPreviewKeyEvent true }
                                    else -> {}
                                }
                            }
                            if (sel.collapsed && !e.isMetaPressed && (e.key == Key.Backspace || e.key == Key.Delete)) {
                                // One keystroke removes the whole token.
                                val s = sel.start
                                val hit = live[0].mentions.firstOrNull { if (e.key == Key.Backspace) s > it.start && s <= it.end else s >= it.start && s < it.end }
                                if (hit != null) { replace("", hit.start, hit.end, null); return@onPreviewKeyEvent true }
                            }
                            if ((e.key == Key.Enter || e.key == Key.NumPadEnter) && submitOnEnter && !e.isShiftPressed) {
                                if (live[0].text.isNotBlank()) onSubmit(live[0])
                                return@onPreviewKeyEvent true
                            }
                            false
                        }
                        .padding(horizontal = 14.dp, vertical = 11.dp)
                        .drawBehind {
                            // Tokens are tinted around their own glyphs, 3px past each side and 1px above and below the content area.
                            val layout = layoutResult ?: return@drawBehind
                            val n = layout.layoutInput.text.length
                            val px = 1.dp.toPx()
                            val fs = 16f * px
                            for (m in current.mentions) {
                                if (m.end > n) continue
                                val first = layout.getLineForOffset(m.start)
                                val last = layout.getLineForOffset(max(m.start, m.end - 1))
                                for (line in first..last) {
                                    val a = max(m.start, layout.getLineStart(line))
                                    val b = min(m.end, layout.getLineEnd(line, visibleEnd = true))
                                    if (b <= a) continue
                                    val left = layout.getHorizontalPosition(a, true)
                                    val right = if (b >= layout.getLineEnd(line, visibleEnd = true)) layout.getLineRight(line) else layout.getHorizontalPosition(b, true)
                                    val base = layout.getLineBaseline(line)
                                    drawRoundRect(
                                        if (m.kind == ArcMentionKind.Person) tokenPerson else tokenChannel,
                                        Offset(left - 3 * px, base - INTER_ASCENT * fs - px),
                                        Size(right - left + 6 * px, (INTER_ASCENT + INTER_DESCENT) * fs + 2 * px),
                                        CornerRadius(6 * px),
                                    )
                                }
                            }
                        },
                    decorationBox = { innerField ->
                        Box {
                            if (field.text.isEmpty() && placeholder != null) ArcText(placeholder, style = textStyle, color = c.textMuted, maxLines = 1)
                            innerField()
                        }
                    },
                )
            }
        }

        for (layer in layers) key(layer.key) {
            MentionPopover(layer, rootCoords, host != null, reduced, rootWidth,
                onActive = { if (layer.visible.targetState && it != activeIndex) active = it },
                onChoose = { if (layer.visible.targetState) choose(it) })
        }
    }
}

@Composable
private fun MentionPopover(
    layer: PopoverLayer, rootCoords: Array<LayoutCoordinates?>, portal: Boolean, reduced: Boolean, rootWidth: Float,
    onActive: (Int) -> Unit, onChoose: (Suggestion) -> Unit,
) {
    val snap = layer.snapshot ?: return
    val c = ArcTheme.colors
    val host = LocalOverlayHost.current
    val width = min(POPOVER_WIDTH.toFloat(), rootWidth.takeIf { it > 0f } ?: POPOVER_WIDTH.toFloat())

    val visual: @Composable () -> Unit = {
        AnimatedVisibility(layer.visible, enter = EnterTransition.None, exit = ExitTransition.None) {
            val from = if (reduced) MotionFrame(alpha = 0f) else MotionFrame(alpha = 0f, scale = .96f, y = if (snap.above) 4.dp else (-4).dp)
            val m = presence(
                from, from,
                if (reduced) MotionSpecs.all(tween(ArcMotion.Duration.fast))
                else MotionSpecs(tween(ArcMotion.Duration.fast, easing = ArcMotion.Ease.enter), ArcMotion.Spring.snappy.spec(), ArcMotion.Spring.snappy.spec()),
                MotionSpecs.all(tween((ArcMotion.Duration.exit * .7f).roundToInt(), easing = ArcMotion.Ease.standard)),
                TransformOrigin(14f / width, if (snap.above) 1f else 0f),
            )
            PopoverPanel(snap, m, width, reduced, onActive, onChoose)
        }
    }

    // In the overlay host the panel is placed over the field's root; without one it sits inline at the same offset.
    val place = Modifier.layout { m, cs ->
        val p = m.measure(Constraints())
        val origin = if (portal) host?.boundsOf(rootCoords[0])?.topLeft else Offset.Zero
        layout(if (portal) cs.maxWidth else 0, if (portal) cs.maxHeight else 0) {
            if (origin != null && (!portal || host?.boundsOf(rootCoords[0]) != Rect.Zero)) {
                val x = origin.x + snap.x.dp.roundToPx()
                val y = origin.y + snap.y.dp.roundToPx() - (if (snap.above) p.height else 0)
                p.place(IntOffset(x.roundToInt(), y.roundToInt()))
            }
        }
    }
    if (portal) Portal(30f) { Box(Modifier.fillMaxSize().then(place)) { visual() } }
    else Box(place) { visual() }
}

@Composable
private fun PopoverPanel(snap: PopoverSnapshot, motion: Modifier, width: Float, reduced: Boolean, onActive: (Int) -> Unit, onChoose: (Suggestion) -> Unit) {
    val c = ArcTheme.colors
    val fonts = ArcTheme.fonts
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val shape = RoundedCornerShape(18.dp)
    // The panel springs its height as matches come and go.
    val panelH = remember { SpringValue(-1f) }
    val hy = remember { SpringValue(0f) }
    val hh = remember { SpringValue(0f) }
    val placedHighlight = remember { booleanArrayOf(false) }
    val rows = remember { mutableMapOf<Int, Pair<Float, Float>>() }
    var rowsVersion by remember { mutableStateOf(0) }

    LaunchedEffect(snap.active, rowsVersion) {
        val r = rows[snap.active] ?: return@LaunchedEffect
        if (reduced || !placedHighlight[0]) { hy.jump(r.first); hh.jump(r.second); placedHighlight[0] = true; return@LaunchedEffect }
        if (hy.value != r.first || hy.isAnimating) hy.animateTo(scope, r.first, Glide.spec())
        if (hh.value != r.second || hh.isAnimating) hh.animateTo(scope, r.second, Glide.spec())
    }

    Box(
        motion.width(width.dp)
            .boxShadow(ArcTheme.shadows.floating, shape)
            .background(c.surfaceRaised, shape)
            .border(1.dp, c.border, shape)
            .clip(shape)
            // The shell takes the sprung height; the body keeps its natural height and is clipped.
            .layout { m, cs ->
                val p = m.measure(cs.copy(minHeight = 0, maxHeight = Constraints.Infinity))
                // border-box: the panel's height is the body's, so its border eats 2px of the body's bottom padding.
                val bodyH = p.height / density.density - 2f
                if (panelH.value < 0f || reduced) panelH.jump(bodyH)
                val h = (panelH.value * density.density).roundToInt()
                layout(p.width, h) { p.place(0, 0) }
            },
    ) {
        Box(Modifier.wrapContentHeight(Alignment.Top, unbounded = true).onSizeChanged {
            val bodyH = it.height / density.density - 2f
            if (panelH.value >= 0f && !reduced && abs(panelH.value - bodyH) > .1f) panelH.animateTo(scope, bodyH, Grow.spec())
        }.padding(7.dp)) {
            if (snap.suggestions.isEmpty()) {
                ArcText(
                    "No ${if (snap.kind == ArcMentionKind.Person) "people" else "channels"} match “${snap.query}”",
                    Modifier.padding(10.dp), style = fonts.body(ArcTextSize.sm), color = c.textSecondary,
                )
            } else Box {
                Box(Modifier.fillMaxWidth().layout { m, cs ->
                    val h = (hh.value * density.density).roundToInt()
                    val p = m.measure(cs.copy(minHeight = h, maxHeight = h))
                    layout(p.width, 0) { p.place(0, (hy.value * density.density).roundToInt()) }
                }.background(c.foreground.copy(alpha = .065f), RoundedCornerShape(12.dp)))
                Column {
                    snap.suggestions.forEachIndexed { index, s ->
                        key(s.kind, s.id) {
                            SuggestionRow(s, snap.query.trim(), index == snap.active, Modifier
                                .onPlaced {
                                    val v = (it.positionInParent().y / density.density) to (it.size.height / density.density)
                                    if (rows[index] != v) { rows[index] = v; rowsVersion++ }
                                }
                                .pointerInput(index) {
                                    // Only a real move: a list that opens or shifts under a still pointer must not steal the highlight.
                                    awaitPointerEventScope {
                                        var last: Offset? = null
                                        while (true) {
                                            val e = awaitPointerEvent()
                                            val pos = e.changes.first().position
                                            if (e.type == PointerEventType.Move && last != null && pos != last) onActive(index)
                                            last = if (e.type == PointerEventType.Exit) null else pos
                                        }
                                    }
                                }
                                .pointerInput(s) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown()
                                        down.consume()
                                        val up = waitForUpOrCancellation()
                                        if (up != null) { up.consume(); onChoose(s) }
                                    }
                                })
                        }
                    }
                }
            }
        }
    }
}

private fun LayoutCoordinates.positionInParent(): Offset = parentLayoutCoordinates?.localPositionOf(this, Offset.Zero) ?: Offset.Zero

@Composable
private fun SuggestionRow(s: Suggestion, query: String, active: Boolean, modifier: Modifier) {
    val c = ArcTheme.colors
    val fonts = ArcTheme.fonts
    val labelStyle = fonts.body(ArcTextSize.sm, FontWeight.Medium)
    Row(
        modifier.fillMaxWidth().padding(start = 8.dp, end = 10.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (s) {
            is Suggestion.Person -> Box(Modifier.size(28.dp).clip(CircleShape).background(c.surfaceMuted), contentAlignment = Alignment.Center) {
                val avatar = s.item.avatar
                if (avatar != null) Image(avatar, null, Modifier.size(28.dp), contentScale = ContentScale.Crop)
                else ArcText(initialsOf(s.item.name), style = fonts.body(ArcTextSize.xs, FontWeight.Medium), color = c.textSecondary, maxLines = 1)
            }
            is Suggestion.Channel -> Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                ArcIconView(ArcIcon.Hash, size = 16.dp, color = c.textSecondary, strokeWidth = 1.75f)
            }
        }
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            val name = s.name
            val at = if (query.isNotEmpty()) name.lowercase().indexOf(query.lowercase()) else -1
            val text = if (at < 0) AnnotatedString(name) else buildAnnotatedString {
                append(name.substring(0, at))
                withStyle(SpanStyle(color = c.foreground)) { append(name.substring(at, at + query.length)) }
                append(name.substring(at + query.length))
            }
            ArcText(text, style = labelStyle, color = if (active) c.foreground else c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val meta = when (s) { is Suggestion.Person -> s.item.role; is Suggestion.Channel -> s.item.description }
            if (meta != null) ArcText(meta, style = fonts.body(ArcTextSize.xs), color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (s is Suggestion.Channel && s.item.members != null) {
            ArcText(s.item.members.toString(), Modifier.padding(start = 10.dp), style = fonts.body(ArcTextSize.xs).copy(fontFeatureSettings = "tnum"), color = c.textMuted, maxLines = 1)
        }
    }
}
