package arc.compose.components.fields

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import arc.compose.color.animateCssColorAsState
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.PressSpec
import arc.compose.motion.SpringValue
import arc.compose.motion.motionFrame
import arc.compose.motion.rememberPressScale
import arc.compose.theme.ArcControlHeight
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** One tag's motion: where it sits, the glide toward a new place, and its arrival. The fill is drawn by the row, under the pick ring. */
private class TagMotion(entering: Boolean) {
    var bounds = Rect.Zero
    var placed = false
    val dx = SpringValue(0f)
    val dy = SpringValue(0f)
    val alpha = Animatable(if (entering) 0f else 1f)
    val scale = SpringValue(if (entering) .9f else 1f)
    val blur = Animatable(if (entering) ArcMotion.Blur.soft.toFloat() else 0f)
    val pulse = Animatable(1f)
    /** 0 while present; 0→1 while leaving. */
    val leave = Animatable(0f)
    val s get() = scale.value * pulse.value * (1f - .1f * leave.value)
    val a get() = alpha.value * (1f - leave.value)
    val b get() = blur.value + ArcMotion.Blur.subtle * leave.value
}

/**
 * Port of registry/components/tag-input. Tags keep the field still: a new tag blurs in where its text was typed while the caret glides
 * aside, a removed tag leaves its slot and the rest glide in, and the shell follows wrapped rows on a spring. Backspace or the arrow keys
 * pick a tag first, a ring glides to it, and the next Backspace removes it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArcTagInput(
    label: String,
    modifier: Modifier = Modifier,
    value: List<String>? = null,
    defaultValue: List<String> = emptyList(),
    onValueChange: ((List<String>) -> Unit)? = null,
    placeholder: String = "Add a tag",
    description: String? = null,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var internal by remember { mutableStateOf(defaultValue) }
    val tags = value ?: internal
    var draft by remember { mutableStateOf(TextFieldValue("")) }
    var picked by remember { mutableStateOf<String?>(null) }
    val active = picked?.takeIf { it in tags }
    val focus = remember { FocusRequester() }
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val hovered by source.collectIsHoveredAsState()

    val motions = remember { mutableMapOf<String, TagMotion>() }
    val ghosts = remember { mutableStateListOf<Pair<String, TagMotion>>() }
    val seen = remember { mutableListOf<String>().apply { addAll(tags) } }
    val first = remember { booleanArrayOf(true) }
    // Arrivals and departures are found by comparing with the last list, like AnimatePresence.
    tags.forEach { t -> if (t !in motions) motions[t] = TagMotion(entering = !first[0] && !reduced) }
    val gone = seen.filter { it !in tags }
    if (gone.isNotEmpty() || seen != tags) {
        gone.forEach { t -> motions.remove(t)?.let { m -> if (!reduced && m.placed) ghosts.add(t to m) } }
        seen.clear(); seen.addAll(tags)
    }
    val isFirst = first[0]
    first[0] = false
    SideEffect {
        tags.forEach { t ->
            val m = motions[t] ?: return@forEach
            if (m.alpha.value == 0f && !m.alpha.isRunning) {
                scope.launch { m.alpha.animateTo(1f, tween(ArcMotion.Duration.fast, easing = ArcMotion.Ease.enter)) }
                scope.launch { m.blur.animateTo(0f, tween(ArcMotion.Duration.standard, easing = ArcMotion.Ease.enter)) }
                m.scale.animateTo(scope, 1f, ArcMotion.Spring.morph.spec(.001f))
            }
        }
        ghosts.forEach { (t, m) ->
            if (m.leave.value == 0f && !m.leave.isRunning) scope.launch {
                m.leave.animateTo(1f, tween(ArcMotion.Duration.instant, easing = ArcMotion.Ease.standard))
                ghosts.removeAll { it.first == t && it.second === m }
            }
        }
    }

    fun update(next: List<String>) { if (value == null) internal = next; onValueChange?.invoke(next) }
    fun pick(t: String?) { picked = t }
    fun add() {
        val t = draft.text.trim(); if (t.isEmpty()) return
        val existing = tags.find { it.equals(t, ignoreCase = true) }
        if (existing != null) {
            // A duplicate pulses the tag that already exists, so the ignored Enter still gets an answer.
            val m = motions[existing]
            if (m != null && !reduced) scope.launch {
                m.pulse.animateTo(1f, keyframes { durationMillis = ArcMotion.Duration.standard + ArcMotion.Duration.instant; 1.06f at (durationMillis / 2) using ArcMotion.Ease.inOut })
            }
            return
        }
        update(tags + t); draft = TextFieldValue(""); picked = null
    }
    fun remove(t: String) { update(tags - t); picked = null; runCatching { focus.requestFocus() } }

    // The pick ring glides between picked tags and fades in place when the pick clears.
    val ring = remember { arrayOf(SpringValue(0f), SpringValue(0f), SpringValue(0f), SpringValue(0f), SpringValue(0f), SpringValue(.9f)) } // x y w h alpha scale
    val ringAt = remember { arrayOf<Rect?>(null) }
    fun syncRing() {
        val m = active?.let { motions[it] }
        val (x, y, w, h) = ring.take(4); val alpha = ring[4]; val scale = ring[5]
        if (m == null || !m.placed) {
            if (ringAt[0] != null) {
                val t = tween<Float>(if (reduced) 0 else ArcMotion.Duration.instant, easing = ArcMotion.Ease.standard)
                alpha.animateTo(scope, 0f, t); if (!reduced) scale.animateTo(scope, .9f, t)
            }
            ringAt[0] = null; return
        }
        val b = m.bounds
        if (b == ringAt[0]) return
        if (!reduced && (ringAt[0] != null || alpha.value > .02f)) {
            val s = ArcMotion.Spring.morph.spec<Float>(.01f)
            x.animateTo(scope, b.left, s); y.animateTo(scope, b.top, s); w.animateTo(scope, b.width, s); h.animateTo(scope, b.height, s)
            alpha.animateTo(scope, 1f, ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.motionEaseInOut)); scale.animateTo(scope, 1f, s)
        } else {
            x.jump(b.left); y.jump(b.top); w.jump(b.width); h.jump(b.height)
            alpha.jump(0f); alpha.animateTo(scope, 1f, tween(if (reduced) ArcMotion.Duration.instant else ArcMotion.Duration.fast, easing = ArcMotion.Ease.motionEaseInOut))
            if (reduced) scale.jump(1f) else { scale.jump(.9f); scale.animateTo(scope, 1f, ArcMotion.Spring.snappy.spec(.001f)) }
        }
        ringAt[0] = b
    }
    SideEffect { syncRing() }

    val border by animateCssColorAsState(
        when { focused -> c.foreground; hovered -> c.borderStrong; else -> c.border },
        if (reduced) tween(0) else ArcMotion.tween(ArcMotion.Duration.fast),
    )
    val height = remember { SpringValue(-1f) }
    val lastH = remember { floatArrayOf(-1f) }
    val shape = RoundedCornerShape(ArcRadius.control)
    val body = ArcTheme.fonts.body(ArcTextSize.sm)
    val glide = if (reduced) tween<Float>(0) else ArcMotion.Spring.morph.spec(.01f)

    Column(modifier.fillMaxWidth()) {
        ArcFieldLabel(label, Modifier.padding(bottom = ArcSpace.s2), c.foreground)
        Box(
            Modifier
                .fillMaxWidth()
                .background(c.surface, shape)
                .border(1.dp, border, shape)
                .clip(shape)
                .hoverable(source)
                .padding(1.dp)
                .layout { m, cs ->
                    val p = m.measure(cs.copy(minHeight = 0, maxHeight = Constraints.Infinity))
                    val target = p.height.toFloat()
                    if (height.value < 0f || reduced) { height.jump(target); lastH[0] = target }
                    else if (target != lastH[0]) { lastH[0] = target; height.animateTo(scope, target, ArcMotion.Spring.smooth.spec(.5f)) }
                    val h = height.value.roundToInt()
                    layout(p.width, h) { p.place(0, 0) }
                }
        ) {
            val fill = c.surfaceMuted; val edge = c.border; val ringFill = c.accentSubtle; val ringEdge = c.accent
            Box(
                Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = ArcControlHeight.md - 2.dp)
                    .clickable(remember { MutableInteractionSource() }, null) { runCatching { focus.requestFocus() } }
                    .padding(7.dp),
            ) {
                // Placeholder rises in when the last tag leaves.
                if (draft.text.isEmpty() && tags.isEmpty()) {
                    val a = remember { Animatable(if (isFirst) 1f else 0f) }
                    LaunchedEffect(Unit) { a.animateTo(1f, tween(if (reduced) ArcMotion.Duration.instant else ArcMotion.Duration.standard, easing = ArcMotion.Ease.enter)) }
                    val em = with(density) { body.fontSize.toDp() }
                    Box(Modifier.matchParentSize().padding(horizontal = 5.dp), contentAlignment = Alignment.CenterStart) {
                        ArcText(placeholder, Modifier.motionFrame({ MotionFrame(alpha = a.value, y = if (reduced) 0.dp else em * (.3f * (1f - a.value)), blur = if (reduced) 0.dp else (ArcMotion.Blur.soft * (1f - a.value)).dp) }), style = body.untracked(), color = c.textMuted, maxLines = 1)
                    }
                }
                FlowRow(
                    Modifier.fillMaxWidth().drawWithContent {
                        // Fills first, then the ring, then labels and buttons: the ring rides above the pills, under their text.
                        ghosts.forEach { (_, m) -> drawPill(m, fill, edge) }
                        tags.forEach { t -> motions[t]?.let { drawPill(it, fill, edge) } }
                        val ra = ring[4].value
                        if (ra > 0f) {
                            val s = ring[5].value; val w = ring[2].value; val h = ring[3].value
                            withTransform({ translate(ring[0].value, ring[1].value); scale(s, s, Offset(w / 2, h / 2)) }) {
                                val r = CornerRadius(h / 2)
                                drawRoundRect(ringFill.copy(alpha = ringFill.alpha * ra), size = Size(w, h), cornerRadius = r)
                                val bw = 1.dp.toPx()
                                drawRoundRect(ringEdge.copy(alpha = ringEdge.alpha * ra), Offset(bw / 2, bw / 2), Size(w - bw, h - bw), r, style = Stroke(bw))
                            }
                        }
                        drawContent()
                    },
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    tags.forEach { t ->
                        key(t) {
                            val m = motions.getOrPut(t) { TagMotion(false) }
                            TagPill(t, m, t == active, glide, Modifier.align(Alignment.CenterVertically), { pick(if (active == t) null else t); runCatching { focus.requestFocus() } }) { remove(t) }
                        }
                    }
                    val im = remember { TagMotion(false) }
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it; picked = null },
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .widthIn(min = 100.dp)
                            .weight(1f)
                            .glidePosition(im, glide, scope)
                            .height(28.dp)
                            .focusRequester(focus)
                            .semantics { contentDescription = label }
                            .onPreviewKeyEvent { e ->
                                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                val atStart = draft.selection == TextRange(0)
                                val index = if (active == null) tags.size else tags.indexOf(active)
                                when {
                                    e.key == Key.Enter || e.key == Key.NumPadEnter || e.key == Key.Comma -> { add(); true }
                                    (e.key == Key.Backspace || e.key == Key.Delete) && active != null -> { remove(active); true }
                                    e.key == Key.Backspace && atStart && tags.isNotEmpty() -> { pick(tags.last()); true }
                                    e.key == Key.DirectionLeft && (atStart || active != null) && index > 0 -> { pick(tags[index - 1]); true }
                                    e.key == Key.DirectionRight && active != null -> { pick(tags.getOrNull(index + 1)); true }
                                    e.key == Key.Escape && active != null -> { pick(null); true }
                                    else -> false
                                }
                            },
                        textStyle = body.untracked().copy(color = c.foreground),
                        singleLine = true,
                        interactionSource = source,
                        cursorBrush = SolidColor(c.foreground),
                        decorationBox = { inner -> Box(Modifier.padding(horizontal = 5.dp), contentAlignment = Alignment.CenterStart) { inner() } },
                    )
                }
                // Leaving tags pop out of the flow and fade where they stood.
                ghosts.forEach { (t, m) ->
                    key(t to m) {
                        Box(Modifier.layout { mm, _ ->
                            val p = mm.measure(Constraints())
                            layout(0, 0) { p.place(m.bounds.left.roundToInt(), m.bounds.top.roundToInt()) }
                        }) { TagContent(t, m, false, {}) {} }
                    }
                }
            }
        }
        ArcFieldMessage(description, c.textMuted, WordExit(ArcMotion.Duration.instant, ArcMotion.Ease.standard))
    }
}

private fun DrawScope.drawPill(m: TagMotion, fill: Color, edge: Color) {
    val a = m.a
    if (a <= 0f || !m.placed) return
    val b = m.bounds
    val s = m.s
    withTransform({ translate(b.left + m.dx.value, b.top + m.dy.value); scale(s, s, Offset(b.width / 2, b.height / 2)) }) {
        val r = CornerRadius(b.height / 2)
        drawRoundRect(fill.copy(alpha = fill.alpha * a), size = b.size, cornerRadius = r)
        val bw = 1.dp.toPx()
        drawRoundRect(edge.copy(alpha = edge.alpha * a), Offset(bw / 2, bw / 2), Size(b.width - bw, b.height - bw), r, style = Stroke(bw))
    }
}

/** Motion's `layout="position"`: a new place in the row is reached by gliding from the old one. */
private fun Modifier.glidePosition(m: TagMotion, spec: androidx.compose.animation.core.AnimationSpec<Float>, scope: kotlinx.coroutines.CoroutineScope): Modifier = this
    .onPlaced { co ->
        val p = co.positionInParent()
        val size = Size(co.size.width.toFloat(), co.size.height.toFloat())
        if (m.placed) {
            val ddx = m.bounds.left - p.x; val ddy = m.bounds.top - p.y
            if (ddx != 0f) { m.dx.jump(m.dx.value + ddx); m.dx.animateTo(scope, 0f, spec, 0f) }
            if (ddy != 0f) { m.dy.jump(m.dy.value + ddy); m.dy.animateTo(scope, 0f, spec, 0f) }
        }
        m.bounds = Rect(p, size); m.placed = true
    }
    .graphicsLayer { translationX = m.dx.value; translationY = m.dy.value }

@Composable
private fun TagPill(text: String, m: TagMotion, picked: Boolean, glide: androidx.compose.animation.core.AnimationSpec<Float>, modifier: Modifier, onPick: () -> Unit, onRemove: () -> Unit) {
    val scope = rememberCoroutineScope()
    Box(modifier.glidePosition(m, glide, scope)) { TagContent(text, m, picked, onPick, onRemove) }
}

@Composable
private fun TagContent(text: String, m: TagMotion, picked: Boolean, onPick: () -> Unit, onRemove: () -> Unit) {
    val c = ArcTheme.colors
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val press by rememberPressScale(src, PressSpec.css(.96f, ArcMotion.Duration.instant))
    val fast = ArcMotion.tween<Float>(ArcMotion.Duration.fast)
    val btnBg by animateCssColorAsState(if (hovered) c.surface else c.surface.copy(alpha = 0f), fast)
    val btnFg by animateCssColorAsState(if (hovered || picked) c.foreground else c.textSecondary, fast)
    Row(
        Modifier
            .motionFrame({ MotionFrame(alpha = m.a, scale = m.s, blur = m.b.dp) })
            .height(28.dp)
            .clickable(remember { MutableInteractionSource() }, null) { onPick() }
            .padding(start = 10.dp, end = 5.dp), // 9px and 4px inside the 1px border
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArcText(text, style = ArcTheme.fonts.body(ArcTextSize.sm), color = c.foreground, maxLines = 1)
        Box(
            Modifier
                .size(22.dp)
                .graphicsLayer { scaleX = press; scaleY = press }
                .background(btnBg, CircleShape)
                .hoverable(src)
                .clickable(src, null, role = Role.Button) { onRemove() }
                .semantics { contentDescription = "Remove $text" },
            contentAlignment = Alignment.Center,
        ) { ArcIconView(ArcIcon.X, size = 14.dp, color = btnFg) }
    }
}
