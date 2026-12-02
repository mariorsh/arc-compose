package arc.compose.overlay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import arc.compose.components.ArcAvatar
import arc.compose.components.ArcAvatarSize
import arc.compose.components.fields.GhostIconButton
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.PressSpec
import arc.compose.motion.delayed
import arc.compose.motion.iconSwap
import arc.compose.motion.motionFrame
import arc.compose.motion.presence
import arc.compose.motion.rememberPressScale
import arc.compose.motion.springWidth
import arc.compose.motion.textSwap
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow
import kotlinx.coroutines.launch

enum class ArcNotificationTone { Info, Success, Warning }
data class ArcNotification(
    val id: String, val title: String, val time: String, val description: String? = null,
    val read: Boolean = false, val tone: ArcNotificationTone = ArcNotificationTone.Info, val actorName: String? = null,
)

/** Bulk actions cascade down the list, capped at 0.2s. */
private fun cascade(index: Int) = minOf(index * ArcMotion.Stagger.item, 200)

/** Counts roll like an odometer: higher rises from below, lower drops from above. */
@Composable
private fun RollingCount(value: Int, style: TextStyle, color: androidx.compose.ui.graphics.Color, display: String = value.toString()) {
    val reduced = ArcTheme.reducedMotion
    var previous by remember { mutableStateOf(value) }
    var direction by remember { mutableStateOf(0) }
    if (value != previous) { direction = if (value > previous) 1 else -1; previous = value }
    val em = with(LocalDensity.current) { style.fontSize.toDp() }
    PopSwap(display, alignment = Alignment.Center) { d ->
        val dir = if (direction >= 0) 1 else -1
        val m = if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.Instant, MotionSpecs.all(tween(ArcMotion.Duration.instant)))
        else presence(MotionFrame(alpha = 0f, y = em * (.7f * dir), blur = ArcMotion.Blur.subtle.dp), MotionFrame(alpha = 0f, y = em * (-.7f * dir), blur = ArcMotion.Blur.subtle.dp),
            MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast)))
        ArcText(d, m, style = style.copy(fontFeatureSettings = "tnum"), color = color, maxLines = 1)
    }
}

@Composable
private fun SwapLine(text: String, style: TextStyle, color: androidx.compose.ui.graphics.Color) {
    val em = with(LocalDensity.current) { style.fontSize.toDp() }
    val reduced = ArcTheme.reducedMotion
    PopSwap(text) { t -> ArcText(t, textSwap(em, reduced), style = style, color = color) }
}

/**
 * Port of registry/components/notification-center: a bell (it tilts -12° while open) with a rolling unread badge, and a
 * panel that grows out of it with a rolling count, an All / Unread switch with a shared highlight, rows that collapse their
 * own height when they leave (cascading for bulk actions), expandable details with mark read / dismiss, and a footer.
 */
@Composable
fun ArcNotificationCenter(
    notifications: List<ArcNotification>,
    modifier: Modifier = Modifier,
    label: String = "Notifications",
    open: Boolean? = null,
    onOpenChange: ((Boolean) -> Unit)? = null,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    var internal by remember { mutableStateOf(false) }
    val isOpen = open ?: internal
    fun setOpen(v: Boolean) { internal = v; onOpenChange?.invoke(v) }
    val items = remember { mutableStateListOf<ArcNotification>().apply { addAll(notifications) } }
    var view by remember { mutableStateOf("all") }
    var expanded by remember { mutableStateOf<String?>(null) }
    var bulk by remember { mutableStateOf(false) }
    val unread = items.count { !it.read }
    val readCount = items.size - unread
    val anchor = rememberAnchor()
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val trigBg by animateColorAsState(if (isOpen || hovered) c.surfaceMuted else c.surface, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    val trigBorder by animateColorAsState(if (isOpen || hovered) c.borderStrong else c.border, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    val tilt by animateFloatAsState(if (isOpen && !reduced) -12f else 0f, if (reduced) snap() else ArcMotion.Spring.snappy.spec())
    Box(
        modifier.then(anchor.modifier).size(42.dp).background(trigBg, RoundedCornerShape(12.dp)).border(1.dp, trigBorder, RoundedCornerShape(12.dp))
            .hoverable(source).radixTrigger { setOpen(!isOpen) }.semantics { contentDescription = label + if (unread > 0) ", $unread unread" else "" },
        contentAlignment = Alignment.Center,
    ) {
        ArcIconView(ArcIcon.Bell, Modifier.graphicsLayer { rotationZ = tilt }, size = 19.dp, color = c.foreground, strokeWidth = 1.75f)
        Box(Modifier.align(Alignment.TopEnd).offset(6.dp, (-6).dp)) {
            AnimatedVisibility(unread > 0, enter = EnterTransition.None, exit = ExitTransition.None) {
                val m = if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.Instant, MotionSpecs.all(tween(ArcMotion.Duration.instant)))
                else presence(MotionFrame(alpha = 0f, scale = .6f), MotionFrame(alpha = 0f, scale = .6f), MotionSpecs.all(ArcMotion.Spring.snappy.spec()), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast)))
                Box(m.defaultMinSize(minWidth = 20.dp).height(20.dp).background(c.foreground, CircleShape).border(2.dp, c.surface, CircleShape).padding(horizontal = 5.dp + 2.dp), contentAlignment = Alignment.Center) {
                    RollingCount(unread, ArcTheme.fonts.body(ArcTextSize.xs, FontWeight.Medium).copy(lineHeight = 1.em), c.background, if (unread > 9) "9+" else unread.toString())
                }
            }
        }
    }
    // The panel grows out of the bell: 6dp toward it and .97, leaving faster.
    val density = LocalDensity.current
    var placedSide by remember { mutableStateOf(ArcSide.Bottom) }
    val d = with(density) { 6.dp.toPx() }
    val fy = if (placedSide == ArcSide.Top) d else -d
    val motion = rememberFloatingMotion(isOpen, FloatingFrame(0f, 0f, fy, .97f), FloatingFrame(0f, 0f, fy / 2, .98f),
        ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter), ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter), ArcMotion.tween(ArcMotion.Duration.instant), reduced)
    if (!motion.mounted && !isOpen) return
    val host = LocalOverlayHost.current
    var panel by remember { mutableStateOf<LayoutCoordinates?>(null) }
    if (isOpen) DismissOnOutsidePress({ listOfNotNull(host?.boundsOf(panel), host?.boundsOf(anchor.coordinates)) }) { setOpen(false) }
    val shape = RoundedCornerShape(ArcRadius.panel)
    val visible = if (view == "unread") items.filter { !it.read } else items.toList()
    FloatingPanel(anchor, ArcSide.Bottom, ArcAlign.Center, 12.dp, 12.dp, z = 90f) { s, origin ->
        placedSide = s
        Column(
            Modifier.onGloballyPositioned { panel = it }
                .graphicsLayer { alpha = motion.alpha.value; translationY = motion.y.value; scaleX = motion.scale.value; scaleY = motion.scale.value; transformOrigin = origin }
                .width(424.dp).heightIn(max = 590.dp).boxShadow(ArcTheme.shadows.floating, shape).background(c.surfaceRaised, shape).border(1.dp, c.border, shape).padding(1.dp),
        ) {
            // Header
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 23.dp, bottom = 18.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ArcText(label, style = ArcTheme.fonts.body(ArcTextSize.xl, FontWeight.Medium).copy(lineHeight = 1.2.em), color = c.foreground)
                        Box(Modifier.defaultMinSize(minWidth = 21.dp).height(21.dp).background(c.surfaceMuted, RoundedCornerShape(7.dp)).padding(horizontal = 5.dp), contentAlignment = Alignment.Center) {
                            RollingCount(unread, ArcTheme.fonts.body(ArcTextSize.xs).copy(lineHeight = 1.em), c.textSecondary)
                        }
                    }
                    Box(Modifier.padding(top = 4.dp)) { SwapLine(if (unread > 0) "$unread update${if (unread == 1) "" else "s"} waiting for you" else "You’re all caught up", ArcTheme.fonts.body(ArcTextSize.xs), c.textSecondary) }
                }
                GhostIconButton(ArcIcon.X, 30.dp, 17.dp, "Close notifications", .96f, cssRelease = true, strokeWidth = 1.75f) { setOpen(false) }
            }
            // Toolbar
            Row(
                Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp)
                    .drawBehind { drawLine(c.borderSubtle, Offset(0f, size.height - .5.dp.toPx()), Offset(size.width, size.height - .5.dp.toPx()), 1.dp.toPx()) }
                    .padding(start = 20.dp, end = 17.dp, bottom = 13.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
            ) {
                ViewSwitch(view) { bulk = false; view = it; expanded = null }
                AnimatedVisibility(unread > 0, enter = EnterTransition.None, exit = ExitTransition.None) {
                    val m = if (reduced) Modifier else presence(MotionFrame(alpha = 0f, blur = ArcMotion.Blur.subtle.dp), MotionFrame(alpha = 0f, blur = ArcMotion.Blur.subtle.dp),
                        MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast)))
                    Row(m.clickable { bulk = true; for (i in items.indices) items[i] = items[i].copy(read = true); expanded = null }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ArcIconView(ArcIcon.CheckCheck, size = 15.dp, color = c.textSecondary, strokeWidth = 1.75f)
                        ArcText("Mark all read", style = ArcTheme.fonts.control(ArcTextSize.xs, FontWeight.Normal), color = c.textSecondary, maxLines = 1)
                    }
                }
            }
            // List
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(start = 11.dp, end = 11.dp, top = 9.dp, bottom = 10.dp)) {
                val shownIds = remember { mutableStateListOf<String>().apply { addAll(visible.map { it.id }) } }
                visible.forEach { if (it.id !in shownIds) shownIds.add(minOf(visible.indexOf(it), shownIds.size), it.id) }
                shownIds.toList().forEachIndexed { index, id ->
                    key(id) {
                        val item = items.firstOrNull { it.id == id }
                        val present = item != null && visible.any { it.id == id }
                        val last = remember { mutableStateOf(item) }; if (item != null) last.value = item
                        val state = remember { MutableTransitionState(present) }; state.targetState = present
                        LaunchedEffect(state.isIdle, state.currentState) { if (state.isIdle && !state.currentState) shownIds.remove(id) }
                        val delay = if (bulk) cascade(index) else 0
                        AnimatedVisibility(state,
                            enter = if (reduced) fadeIn(snap()) else expandVertically(ArcMotion.Spring.smooth.spec(IntSize(1, 1)), Alignment.Top) + fadeIn(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)),
                            exit = if (reduced) fadeOut(tween(ArcMotion.Duration.instant)) else shrinkVertically(delayed(delay, ArcMotion.Spring.smooth.spec(IntSize(1, 1))), Alignment.Top) + fadeOut(delayed(delay, ArcMotion.tween(ArcMotion.Duration.fast))),
                        ) {
                            last.value?.let { NotificationRow(it, minOf(index, 7), expanded == id, bulk, cascade(index), onToggle = { expanded = if (expanded == id) null else id },
                                onRead = { r -> bulk = false; val i = items.indexOfFirst { it.id == id }; if (i >= 0) items[i] = items[i].copy(read = r); if (r && view == "unread") expanded = null },
                                onDismiss = { bulk = false; items.removeAll { it.id == id }; if (expanded == id) expanded = null }) }
                        }
                    }
                }
                AnimatedVisibility(visible.isEmpty(),
                    enter = if (reduced) fadeIn(snap()) else expandVertically(delayed(if (bulk) cascade(3) else 0, ArcMotion.Spring.smooth.spec(IntSize(1, 1))), Alignment.Top) + fadeIn(delayed(ArcMotion.Duration.fast, ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter))),
                    exit = if (reduced) fadeOut(snap()) else shrinkVertically(ArcMotion.Spring.smooth.spec(IntSize(1, 1)), Alignment.Top) + fadeOut(ArcMotion.tween(ArcMotion.Duration.fast)),
                ) {
                    Column(Modifier.fillMaxWidth().defaultMinSize(minHeight = 190.dp).padding(horizontal = 12.dp, vertical = 22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        ArcIconView(ArcIcon.CircleCheck, Modifier.padding(bottom = 13.dp), size = 24.dp, color = c.textMuted, strokeWidth = 1.5f)
                        SwapLine(if (view == "unread") "Nothing unread" else "All clear", ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium), c.foreground)
                        Box(Modifier.padding(top = 4.dp)) { SwapLine(if (view == "unread") "You’ve seen every update." else "New updates will appear here.", ArcTheme.fonts.body(ArcTextSize.xs), c.textSecondary) }
                        if (view == "unread" && items.isNotEmpty()) ArcText("View all updates", Modifier.padding(top = 16.dp).clickable { bulk = false; view = "all" },
                            style = ArcTheme.fonts.control(ArcTextSize.xs, FontWeight.Normal).copy(textDecoration = TextDecoration.Underline), color = c.foreground)
                    }
                }
            }
            // Footer
            AnimatedVisibility(readCount > 0,
                enter = if (reduced) fadeIn(snap()) else expandVertically(ArcMotion.Spring.smooth.spec(IntSize(1, 1)), Alignment.Top) + fadeIn(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)),
                exit = if (reduced) fadeOut(snap()) else shrinkVertically(ArcMotion.Spring.smooth.spec(IntSize(1, 1)), Alignment.Top) + fadeOut(ArcMotion.tween(ArcMotion.Duration.fast)),
            ) {
                Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = 46.dp).drawBehind { drawLine(c.borderSubtle, Offset(0f, .5.dp.toPx()), Offset(size.width, .5.dp.toPx()), 1.dp.toPx()) }
                    .padding(horizontal = 22.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row { RollingCount(readCount, ArcTheme.fonts.body(ArcTextSize.xs), c.textMuted); ArcText(" read", style = ArcTheme.fonts.body(ArcTextSize.xs), color = c.textMuted) }
                    ArcText("Clear read", Modifier.clickable { bulk = true; items.removeAll { it.read } }.padding(vertical = 4.dp), style = ArcTheme.fonts.control(ArcTextSize.xs, FontWeight.Normal), color = c.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun ViewSwitch(view: String, onChange: (String) -> Unit) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val slots = remember { mutableStateMapOf<String, Pair<Float, Float>>() }
    val x = remember { Animatable(-1f) }; val w = remember { Animatable(0f) }
    LaunchedEffect(view, slots[view]) {
        val s = slots[view] ?: return@LaunchedEffect
        if (x.value < 0f || reduced) { x.snapTo(s.first); w.snapTo(s.second) } else { launch { x.animateTo(s.first, ArcMotion.Spring.morph.spec()) }; launch { w.animateTo(s.second, ArcMotion.Spring.morph.spec()) } }
    }
    Box {
        if (x.value >= 0f) Box(Modifier.offset { IntOffset(x.value.toInt(), 0) }.width(with(density) { w.value.toDp() }).height(31.dp).background(c.surfaceMuted, RoundedCornerShape(9.dp)))
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            listOf("all" to "All", "unread" to "Unread").forEach { (k, l) ->
                val src = remember { MutableInteractionSource() }
                val hov by src.collectIsHoveredAsState()
                val fg by animateColorAsState(if (view == k || hov) c.foreground else c.textSecondary, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
                Box(Modifier.onPlaced { slots[k] = it.positionInParent().x to it.size.width.toFloat() }.defaultMinSize(minWidth = 61.dp).height(31.dp).hoverable(src)
                    .clickable(src, indication = null, role = Role.Button) { onChange(k) }.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                    ArcText(l, style = ArcTheme.fonts.control(ArcTextSize.xs, FontWeight.Normal), color = fg)
                }
            }
        }
    }
}

@Composable
private fun NotificationRow(item: ArcNotification, index: Int, expanded: Boolean, bulk: Boolean, cascadeMs: Int, onToggle: () -> Unit, onRead: (Boolean) -> Unit, onDismiss: () -> Unit) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val bg by animateColorAsState(if (expanded || hovered) c.surfaceMuted else c.surfaceMuted.copy(alpha = 0f), if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    val appear = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, delayed(index * 35, ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter))) }
    Column(Modifier.fillMaxWidth().motionFrame({ MotionFrame(alpha = appear.value, y = (4f * (1f - appear.value)).dp) }).background(bg, RoundedCornerShape(ArcRadius.panel - 12.dp)).hoverable(source).padding(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(11.dp), verticalAlignment = Alignment.Top) {
            if (item.actorName != null) ArcAvatar(item.actorName, size = ArcAvatarSize.Md)
            else Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                val (icon, color) = when (item.tone) { ArcNotificationTone.Warning -> ArcIcon.TriangleAlert to c.warning; ArcNotificationTone.Success -> ArcIcon.CircleCheck to c.success; else -> ArcIcon.MessageCircle to c.accent }
                ArcIconView(icon, size = 18.dp, color = color, strokeWidth = 1.7f)
            }
            Column(Modifier.weight(1f).clickable(remember { MutableInteractionSource() }, indication = null, onClick = onToggle).padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.defaultMinSize(minHeight = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ArcText(item.title, style = ArcTheme.fonts.control(ArcTextSize.sm, FontWeight.Medium), color = if (item.read) c.textSecondary else c.foreground, maxLines = 1)
                    AnimatedVisibility(!item.read, enter = EnterTransition.None, exit = ExitTransition.None) {
                        val m = if (reduced) Modifier else presence(MotionFrame(alpha = 0f, scale = .3f), MotionFrame(alpha = 0f, scale = .3f), MotionSpecs.all(ArcMotion.Spring.snappy.spec()),
                            MotionSpecs.all(delayed(if (bulk) cascadeMs else 0, ArcMotion.tween(ArcMotion.Duration.fast))))
                        Box(m.size(6.dp).background(c.foreground, CircleShape))
                    }
                }
                ArcText(item.description ?: (item.actorName?.let { "From $it" } ?: "View update details"), style = ArcTheme.fonts.body(ArcTextSize.xs), color = c.textSecondary, maxLines = 1)
            }
            ArcText(item.time, Modifier.padding(top = 4.dp), style = ArcTheme.fonts.body(ArcTextSize.xs).copy(fontFeatureSettings = "tnum"), color = c.textMuted, maxLines = 1)
        }
        AnimatedVisibility(expanded,
            enter = if (reduced) fadeIn(snap()) else expandVertically(ArcMotion.Spring.smooth.spec(IntSize(1, 1)), Alignment.Top) + fadeIn(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)),
            exit = if (reduced) fadeOut(snap()) else shrinkVertically(ArcMotion.Spring.smooth.spec(IntSize(1, 1)), Alignment.Top) + fadeOut(ArcMotion.tween(ArcMotion.Duration.fast)),
        ) {
            Column(Modifier.padding(start = 47.dp)) {
                ArcText(item.description ?: (item.actorName?.let { "$it shared an update with you." } ?: "This update is ready to review."), Modifier.padding(vertical = 12.dp), style = ArcTheme.fonts.body(ArcTextSize.xs), color = c.textSecondary)
                Row(Modifier.padding(bottom = 5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActionChip(onClick = { onRead(!item.read) }) {
                        Row(Modifier.springWidth(ArcMotion.Spring.morph.spec(), !reduced), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            PopSwap(item.read, alignment = Alignment.Center) { r -> ArcIconView(if (r) ArcIcon.CircleDot else ArcIcon.Check, iconSwap(reduced), size = 14.dp, color = c.foreground, strokeWidth = 1.75f) }
                            SwapLine(if (item.read) "Mark unread" else "Mark read", ArcTheme.fonts.control(ArcTextSize.xs, FontWeight.Normal).copy(lineHeight = 1.em), c.foreground)
                        }
                    }
                    ActionChip(onClick = onDismiss) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            ArcIconView(ArcIcon.X, size = 14.dp, color = c.foreground, strokeWidth = 1.75f)
                            ArcText("Dismiss", style = ArcTheme.fonts.control(ArcTextSize.xs, FontWeight.Normal).copy(lineHeight = 1.em), color = c.foreground)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionChip(onClick: () -> Unit, content: @Composable () -> Unit) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val press by rememberPressScale(source, PressSpec.css(.97f, ArcMotion.Duration.instant))
    val border by animateColorAsState(if (hovered) c.borderStrong else c.border, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    val bg by animateColorAsState(if (hovered) c.surface else c.surface.copy(alpha = 0f), if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    Box(Modifier.graphicsLayer { scaleX = press; scaleY = press }.height(30.dp).background(bg, RoundedCornerShape(10.dp)).border(1.dp, border, RoundedCornerShape(10.dp))
        .hoverable(source).clickable(source, indication = null, role = Role.Button, onClick = onClick).padding(horizontal = 11.dp), contentAlignment = Alignment.Center) { content() }
}
