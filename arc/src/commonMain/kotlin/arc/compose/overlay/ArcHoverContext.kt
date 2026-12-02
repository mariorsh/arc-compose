package arc.compose.overlay

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import arc.compose.color.mixOklab
import arc.compose.components.initials
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.delayed
import arc.compose.motion.frameDelay
import arc.compose.motion.motionFrame
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow
import kotlinx.coroutines.launch
import kotlin.time.TimeSource

/** One hover card at a time; while one is open or just closed, the next opens after a short intent delay and only fades. */
private object HoverCards {
    var openId by mutableStateOf<Any?>(null)
    var closedAt = TimeSource.Monotonic.markNow() - kotlin.time.Duration.parse("1h")
    fun warm() = openId != null || closedAt.elapsedNow().inWholeMilliseconds < 300
}

/**
 * Port of registry/components/hover-card: a rich preview that opens after 500ms of hover (80ms when another card was just
 * open), stays while the pointer travels into it (140ms grace), and grows from the trigger edge on the smooth spring. On
 * touch a tap toggles it.
 */
@Composable
fun ArcHoverCard(
    modifier: Modifier = Modifier,
    side: ArcSide = ArcSide.Bottom,
    align: ArcAlign = ArcAlign.Start,
    openDelayMs: Long = 500,
    closeDelayMs: Long = 140,
    trigger: @Composable (Modifier) -> Unit,
    content: @Composable () -> Unit,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val id = remember { Any() }
    val anchor = rememberAnchor()
    val triggerSource = remember { MutableInteractionSource() }
    val cardSource = remember { MutableInteractionSource() }
    val overTrigger by triggerSource.collectIsHoveredAsState()
    val overCard by cardSource.collectIsHoveredAsState()
    val open = HoverCards.openId == id
    var instant by remember { mutableStateOf(false) }
    LaunchedEffect(overTrigger, overCard) {
        if (overTrigger || overCard) {
            if (open) return@LaunchedEffect
            frameDelay(if (HoverCards.warm()) 80 else openDelayMs)
            instant = HoverCards.warm(); HoverCards.openId = id
        } else if (open) {
            frameDelay(closeDelayMs)
            HoverCards.openId = null; HoverCards.closedAt = TimeSource.Monotonic.markNow()
        }
    }
    trigger(anchor.modifier.hoverable(triggerSource).pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (down.type == androidx.compose.ui.input.pointer.PointerType.Touch && waitForUpOrCancellation() != null) {
                if (open) { HoverCards.openId = null; HoverCards.closedAt = TimeSource.Monotonic.markNow() } else { instant = HoverCards.warm(); HoverCards.openId = id }
            }
        }
    })
    // One progress on the smooth spring drives the 4dp travel and the .96 scale; the fade runs on its own.
    val progress = remember { Animatable(0f) }
    val alpha = remember { Animatable(0f) }
    var mounted by remember { mutableStateOf(false) }
    LaunchedEffect(open) {
        if (open) {
            mounted = true
            val still = instant || reduced
            launch { progress.animateTo(1f, if (still) tween(140, easing = ArcMotion.Ease.enter) else ArcMotion.Spring.smooth.spec()) }
            alpha.animateTo(1f, tween(if (reduced) 150 else if (still) 90 else 160, easing = ArcMotion.Ease.enter))
        } else if (mounted) {
            launch { progress.animateTo(0f, tween(120, easing = ArcMotion.Ease.standard)) }
            alpha.animateTo(0f, tween(if (reduced) 100 else 120, easing = ArcMotion.Ease.standard))
            mounted = false
        }
    }
    if (!mounted && !open) return
    var placedSide by remember { mutableStateOf(side) }
    val shape = RoundedCornerShape(ArcRadius.panel)
    val still = instant || reduced
    FloatingPanel(anchor, side, align, 8.dp, 12.dp, z = 60f) { s, origin ->
        placedSide = s
        Box(
            modifier.hoverable(cardSource)
                .graphicsLayer {
                    val travel = if (still) 0f else (1f - progress.value) * 4.dp.toPx()
                    translationX = when (s) { ArcSide.Left -> travel; ArcSide.Right -> -travel; else -> 0f }
                    translationY = when (s) { ArcSide.Top -> travel; ArcSide.Bottom -> -travel; else -> 0f }
                    val sc = if (still) 1f else .96f + .04f * progress.value
                    scaleX = sc; scaleY = sc; this.alpha = alpha.value; transformOrigin = origin
                }
                .width(296.dp).boxShadow(ArcTheme.shadows.floating, shape).background(c.surfaceRaised, shape).border(1.dp, c.border, shape)
                .padding(ArcSpace.s4 + 1.dp),
        ) { content() }
    }
}

data class ArcHoverStat(val label: String, val value: String)

/** Port of HoverCardProfile: avatar, name and role, bio, stats (numbers lead) and a meta line, each settling in a beat apart. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArcHoverCardProfile(name: String, role: String? = null, bio: String? = null, stats: List<ArcHoverStat> = emptyList(), meta: (@Composable () -> Unit)? = null) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    @Composable fun settle(order: Int): Modifier {
        val a = remember { Animatable(if (reduced) 1f else 0f) }
        LaunchedEffect(Unit) { a.animateTo(1f, delayed(40 + order * ArcMotion.Stagger.item, ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter))) }
        return Modifier.motionFrame({ MotionFrame(alpha = a.value, y = (4f * (1f - a.value)).dp) })
    }
    Column(verticalArrangement = Arrangement.spacedBy(ArcSpace.s3)) {
        Row(settle(0), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ArcSpace.s3)) {
            Box(Modifier.size(48.dp).background(c.surfaceMuted, CircleShape).border(1.dp, c.border, CircleShape), contentAlignment = Alignment.Center) {
                ArcText(initials(name), style = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium), color = c.foreground)
            }
            Column {
                ArcText(name, style = ArcTheme.fonts.body(ArcTextSize.base, FontWeight.Medium), color = c.foreground, maxLines = 1)
                if (role != null) ArcText(role, style = ArcTheme.fonts.body(ArcTextSize.sm), color = c.textSecondary, maxLines = 1)
            }
        }
        if (bio != null) ArcText(bio, settle(1), style = ArcTheme.fonts.body(ArcTextSize.sm), color = c.textSecondary)
        if (stats.isNotEmpty()) FlowRow(
            settle(2).fillMaxWidth().drawBehind { drawLine(c.borderSubtle, Offset(0f, .5.dp.toPx()), Offset(size.width, .5.dp.toPx()), 1.dp.toPx()) }.padding(top = ArcSpace.s3),
            horizontalArrangement = Arrangement.spacedBy(ArcSpace.s6), verticalArrangement = Arrangement.spacedBy(ArcSpace.s2),
        ) {
            stats.forEach { s ->
                Column {
                    ArcText(s.value, style = ArcTheme.fonts.body(ArcTextSize.base, FontWeight.Medium).copy(fontFeatureSettings = "tnum"), color = c.foreground)
                    ArcText(s.label, style = ArcTheme.fonts.body(ArcTextSize.xs), color = c.textMuted)
                }
            }
        }
        if (meta != null) Row(settle(3), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            androidx.compose.runtime.CompositionLocalProvider(arc.compose.theme.LocalArcContentColor provides c.textMuted, arc.compose.theme.LocalArcTextStyle provides ArcTheme.fonts.body(ArcTextSize.xs)) { meta() }
        }
    }
}

/**
 * Port of registry/components/context-menu: right click (or a long press on touch) opens a menu at the pointer, clamped
 * inside the window and grown from the pointer on the snappy spring; items fade in a beat apart and one highlight glides
 * between them.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun ArcContextMenu(items: List<ArcMenuItem>, modifier: Modifier = Modifier, openAt: Offset? = null, content: @Composable () -> Unit) {
    val reduced = ArcTheme.reducedMotion
    var point by remember { mutableStateOf<Offset?>(null) }
    var generation by remember { mutableIntStateOf(0) }
    LaunchedEffect(openAt) { if (openAt != null) { point = openAt; generation++ } }
    var target by remember { mutableStateOf<LayoutCoordinates?>(null) }
    Box(
        modifier.onGloballyPositioned { target = it }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent()
                        if (e.type == PointerEventType.Press && e.button == PointerButton.Secondary) {
                            val local = e.changes.first().position
                            point = target?.positionInRoot()?.plus(local) ?: local; generation++
                            e.changes.forEach { it.consume() }
                        }
                    }
                }
            }
            .pointerInput(Unit) { detectTapGestures(onLongPress = { local -> point = (target?.positionInRoot() ?: Offset.Zero) + local; generation++ }) },
    ) { content() }
    ContextPanel(point, generation, items, reduced) { point = null }
}

@Composable
private fun ContextPanel(point: Offset?, generation: Int, items: List<ArcMenuItem>, reduced: Boolean, close: () -> Unit) {
    val c = ArcTheme.colors
    val density = LocalDensity.current
    val open = point != null
    var last by remember { mutableStateOf(Offset.Zero) }
    if (point != null) last = point
    val alpha = remember { Animatable(0f) }
    val scale = remember { Animatable(.96f) }
    var mounted by remember { mutableStateOf(false) }
    LaunchedEffect(open, generation) {
        if (open) {
            alpha.snapTo(0f); scale.snapTo(if (reduced) 1f else .96f); mounted = true
            launch { if (!reduced) scale.animateTo(1f, ArcMotion.Spring.snappy.spec()) }
            alpha.animateTo(1f, ArcMotion.tween(if (reduced) ArcMotion.Duration.instant else ArcMotion.Duration.fast, ArcMotion.Ease.enter))
        } else if (mounted) {
            launch { if (!reduced) scale.animateTo(.98f, ArcMotion.tween(ArcMotion.Duration.instant)) }
            alpha.animateTo(0f, ArcMotion.tween(ArcMotion.Duration.instant))
            mounted = false
        }
    }
    if (!mounted && !open) return
    val host = LocalOverlayHost.current
    var panel by remember { mutableStateOf<LayoutCoordinates?>(null) }
    if (open) DismissOnOutsidePress({ listOfNotNull(host?.boundsOf(panel)) }) { close() }
    val shape = RoundedCornerShape(ArcRadius.panel)
    val itemShape = RoundedCornerShape(ArcRadius.panel - 6.dp)
    val rows = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }
    val originState = remember { mutableStateOf(TransformOrigin(0f, 0f)) }
    var hovered by remember { mutableStateOf<Int?>(null) }
    val hy = remember { Animatable(0f) }; val hh = remember { Animatable(0f) }; val ha = remember { Animatable(0f) }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(hovered) {
        val r = hovered?.let { rows[it] }
        if (r == null) { frameDelay(70); ha.animateTo(0f, tween(if (reduced) 0 else ArcMotion.Duration.instant)); shown = false; return@LaunchedEffect }
        if (!shown || reduced) { hy.snapTo(r.first); hh.snapTo(r.second) } else { launch { hy.animateTo(r.first, ArcMotion.Spring.snappy.spec()) }; launch { hh.animateTo(r.second, ArcMotion.Spring.snappy.spec()) } }
        shown = true; ha.animateTo(1f, tween(if (reduced) 0 else ArcMotion.Duration.instant))
    }
    Portal(z = 100f) {
        Box(Modifier.fillMaxSize().layout { m, cs ->
            val p = m.measure(cs.copy(minWidth = 0, minHeight = 0, maxWidth = cs.maxWidth - 16.dp.roundToPx()))
            val margin = 8.dp.roundToPx()
            val x = last.x.toInt().coerceIn(margin, (cs.maxWidth - margin - p.width).coerceAtLeast(margin))
            val y = last.y.toInt().coerceIn(margin, (cs.maxHeight - margin - p.height).coerceAtLeast(margin))
            // The menu grows from the pointer, even when it is clamped away from an edge.
            originState.value = TransformOrigin(((last.x - x) / p.width.coerceAtLeast(1)).coerceIn(0f, 1f), ((last.y - y) / p.height.coerceAtLeast(1)).coerceIn(0f, 1f))
            layout(cs.maxWidth, cs.maxHeight) { p.place(x, y) }
        }) {
            Box(
                Modifier.onGloballyPositioned { panel = it }
                    .graphicsLayer { this.alpha = alpha.value; scaleX = scale.value; scaleY = scale.value; transformOrigin = originState.value }
                    .widthIn(min = 208.dp).heightIn(max = 300.dp)
                    .boxShadow(ArcTheme.shadows.floating, shape).background(c.surfaceRaised, shape).border(1.dp, c.border, shape).padding(5.dp + 1.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                val danger = hovered?.let { items.getOrNull(it)?.destructive } == true
                Box(Modifier.matchParentSize()) {
                    Box(Modifier.fillMaxWidth().offset { IntOffset(0, hy.value.toInt()) }.height(with(density) { hh.value.toDp() }).graphicsLayer { this.alpha = ha.value }
                        .background(if (danger) mixOklab(c.danger, c.surface, .08f) else c.surfaceMuted, itemShape))
                }
                Column(Modifier.width(androidx.compose.foundation.layout.IntrinsicSize.Max)) {
                    items.forEachIndexed { i, item ->
                        key(item.label) {
                            if (item.separatorBefore) Box(Modifier.padding(vertical = ArcSpace.s1).fillMaxWidth().height(1.dp).background(c.borderSubtle))
                            ContextRow(item, i, reduced, Modifier.onPlaced { rows[i] = it.positionInParent().y to it.size.height.toFloat() },
                                onHover = { h -> hovered = if (h) i else if (hovered == i) null else hovered }) { item.onSelect(); close() }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContextRow(item: ArcMenuItem, index: Int, reduced: Boolean, modifier: Modifier, onHover: (Boolean) -> Unit, onSelect: () -> Unit) {
    val c = ArcTheme.colors
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    LaunchedEffect(hovered) { if (!item.disabled) onHover(hovered) }
    val appear = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, delayed(minOf(index, 4) * 35, ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter))) }
    val color = if (item.destructive) c.danger else c.foreground
    Row(
        modifier.fillMaxWidth().defaultMinSize(minHeight = 34.dp)
            .motionFrame({ MotionFrame(alpha = appear.value * if (item.disabled) .45f else 1f, y = (-2f * (1f - appear.value)).dp) })
            .hoverable(source, !item.disabled)
            .then(if (item.disabled) Modifier else Modifier.pointerInput(Unit) { awaitEachGesture { awaitFirstDown(); if (waitForUpOrCancellation() != null) onSelect() } })
            .semantics { role = Role.Button }.padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        if (item.icon != null) Box(Modifier.width(16.dp), contentAlignment = Alignment.Center) { ArcIconView(item.icon, size = 16.dp, color = if (item.destructive) c.danger else c.textSecondary) }
        ArcText(item.label, style = ArcTheme.fonts.body(ArcTextSize.sm), color = color, maxLines = 1)
    }
}
