package arc.compose.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import arc.compose.color.animateCssColorAsState
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.ArcSpring
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.PressSpec
import arc.compose.motion.SpringValue
import arc.compose.motion.cssBlurRadiusPx
import arc.compose.motion.frameDelay
import arc.compose.motion.motionFrame
import arc.compose.motion.presence
import arc.compose.motion.rememberPressScale
import arc.compose.overlay.DismissOnOutsidePress
import arc.compose.overlay.LocalOverlayHost
import arc.compose.overlay.Portal
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow
import arc.compose.theme.lerpShadow
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign

/** An inclusive range of whole days. */
data class ArcDateRange(val start: LocalDate, val end: LocalDate)

/** A shortcut in the preset rail. [range] receives the viewer's local today. */
class ArcDateRangePreset(val label: String, val range: (LocalDate) -> ArcDateRange)

private fun LocalDate.monthEnd(): LocalDate = addMonths(1).addDays(-1)

val defaultDateRangePresets: List<ArcDateRangePreset> = listOf(
    ArcDateRangePreset("Today") { ArcDateRange(it, it) },
    ArcDateRangePreset("Yesterday") { ArcDateRange(it.addDays(-1), it.addDays(-1)) },
    ArcDateRangePreset("Last 7 days") { ArcDateRange(it.addDays(-6), it) },
    ArcDateRangePreset("Last 30 days") { ArcDateRange(it.addDays(-29), it) },
    ArcDateRangePreset("This month") { ArcDateRange(it.monthStart(), it) },
    ArcDateRangePreset("Last month") { ArcDateRange(it.addMonths(-1), it.addMonths(-1).monthEnd()) },
    ArcDateRangePreset("This quarter") { ArcDateRange(LocalDate(it.year, (it.monthNumber - 1) / 3 * 3 + 1, 1), it) },
    ArcDateRangePreset("Year to date") { ArcDateRange(LocalDate(it.year, 1, 1), it) },
)

private fun ordered(a: LocalDate, b: LocalDate) = if (a <= b) ArcDateRange(a, b) else ArcDateRange(b, a)
private fun monthDiff(a: LocalDate, b: LocalDate) = a.monthIndex - b.monthIndex
private fun clampDate(d: LocalDate, min: LocalDate?, max: LocalDate?) = when { min != null && d < min -> min; max != null && d > max -> max; else -> d }

/** Intl's en-US `formatRange` as words, the way the web splits it on whitespace (the dash sits between thin spaces). */
private fun rangeWords(r: ArcDateRange): List<String> {
    fun mon(d: LocalDate) = d.monthYearLabel().substringBefore(' ').take(3)
    val (a, b) = r
    return when {
        a == b -> listOf(mon(a), "${a.dayOfMonth},", "${a.year}")
        a.year != b.year -> listOf(mon(a), "${a.dayOfMonth},", "${a.year}", "–", mon(b), "${b.dayOfMonth},", "${b.year}")
        a.monthNumber != b.monthNumber -> listOf(mon(a), "${a.dayOfMonth}", "–", mon(b), "${b.dayOfMonth},", "${b.year}")
        else -> listOf(mon(a), "${a.dayOfMonth}", "–", "${b.dayOfMonth},", "${b.year}")
    }
}

/* Duration springs restated as stiffness and damping, so every retarget keeps the velocity already in flight. */
private val Grow = ArcSpring.visual(.48f)
private val Shrink = ArcSpring.visual(.38f)
private val Stretch = ArcSpring.visual(.3f)
private val Glide = ArcSpring.visual(.3f)
private val Slide = ArcSpring.visual(.4f)
private val TriggerRadius = 18.dp
private val PanelRadius = 26.dp
private val WideCell = 36.dp
private val WideMin = 712.dp
private val Edge = 8.dp
/** Motion's default easing for a tween given only a duration. */
private fun mtween(ms: Int) = tween<Float>(ms, easing = ArcMotion.Ease.motionEaseInOut)

/** Words roll one by one: a later date rises from below, an earlier one drops from above; words that stay the same hold still. */
@Composable
private fun Rolling(words: List<String>, direction: Int, style: TextStyle, color: Color, em: Dp, reduced: Boolean, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(em * .28f)) {
        words.forEachIndexed { i, w ->
            key(i) { PopSwap(w) { t -> ArcText(t, roll(direction, em, reduced), style = style, color = color, maxLines = 1) } }
        }
    }
}

@Composable
private fun AnimatedVisibilityScope.roll(direction: Int, em: Dp, reduced: Boolean): Modifier =
    if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(mtween(120)), MotionSpecs.all(mtween(80)))
    else presence(
        MotionFrame(alpha = 0f, y = em * (.45f * direction), blur = ArcMotion.Blur.subtle.dp),
        MotionFrame(alpha = 0f, y = em * (-.45f * direction), blur = ArcMotion.Blur.subtle.dp),
        MotionSpecs.all(tween(260, easing = ArcMotion.Ease.enter)),
        MotionSpecs.all(tween(140, easing = ArcMotion.Ease.standard)),
    )

/** Remembers which way a range moved, so labels roll in time's direction. */
@Composable
private fun rememberDirection(range: ArcDateRange?): Int {
    val s = remember { arrayOf<Any?>(range, 1) }
    if (s[0] != range) {
        val prev = s[0] as ArcDateRange?
        fun time(r: ArcDateRange) = r.start.toEpochDays().toLong() * 2 + r.end.toEpochDays()
        s[1] = if (range == null || prev == null || time(range) >= time(prev)) 1 else -1
        s[0] = range
    }
    return s[1] as Int
}

/**
 * The value label lives in the trigger while closed and in the panel footer while open. Whichever place takes over starts drawn where
 * the other one was and springs home, like Motion's shared `layoutId` with `layout="position"`.
 */
private class Flight {
    val x = SpringValue(0f)
    val y = SpringValue(0f)
    /** 0: trigger, 1: footer. */
    var lead = 0
    val pos = arrayOfNulls<Offset>(2)
    var pending = -1
    var spec: ArcSpring = Grow

    fun switchTo(slot: Int, spec: ArcSpring, scope: kotlinx.coroutines.CoroutineScope) {
        if (slot == lead && pending < 0) return
        this.spec = spec
        val from = pos[lead]
        val to = pos[slot]
        if (from == null || to == null) { pending = slot; return }
        val vx = from.x + x.value; val vy = from.y + y.value
        lead = slot; pending = -1
        x.jump(vx - to.x); y.jump(vy - to.y)
        x.animateTo(scope, 0f, spec.spec(.01f)); y.animateTo(scope, 0f, spec.spec(.01f))
    }
}

private fun Modifier.flightSlot(f: Flight, slot: Int, visible: () -> Boolean, scope: kotlinx.coroutines.CoroutineScope): Modifier = this
    .onPlaced { coords ->
        f.pos[slot] = coords.positionInRoot()
        if (f.pending == slot) f.switchTo(slot, f.spec, scope)
    }
    .graphicsLayer {
        val lead = f.lead == slot && f.pending < 0
        alpha = if (lead && visible()) 1f else 0f
        if (lead) { translationX = f.x.value; translationY = f.y.value }
    }

/**
 * Port of registry/components/date-range-picker. A range picker whose trigger grows into the panel it opens. The panel shows two months
 * beside a preset rail, or one month under a scrolling preset row when space is tight. The range highlight stretches across each week
 * as you hover or move with the keyboard, the ends glide between days, months slide in the direction you travel, and on Apply the
 * formatted label flies back into the trigger as the surface shrinks around it.
 */
@Composable
fun ArcDateRangePicker(
    modifier: Modifier = Modifier,
    value: ArcDateRange? = null,
    onChange: ((ArcDateRange) -> Unit)? = null,
    label: String = "Date range",
    placeholder: String = "Select dates",
    presets: List<ArcDateRangePreset> = defaultDateRangePresets,
    minDate: LocalDate? = null,
    maxDate: LocalDate? = null,
    /** 0 is Sunday, 1 is Monday. */
    weekStartsOn: Int = 0,
    /** 0 picks two months when there is room, else forces one or two. */
    months: Int = 0,
    defaultOpen: Boolean = false,
    today: LocalDate = remember { todayLocal() },
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val host = LocalOverlayHost.current
    val scope = rememberCoroutineScope()
    val committed = value

    var open by remember { mutableStateOf(false) }
    var compact by remember { mutableStateOf(false) }
    var panelWidth by remember { mutableStateOf(0.dp) }
    var view by remember { mutableStateOf((committed?.end ?: today).monthStart()) }
    var direction by remember { mutableStateOf(1) }
    var draft by remember { mutableStateOf(committed) }
    var anchor by remember { mutableStateOf<LocalDate?>(null) }
    var hover by remember { mutableStateOf<LocalDate?>(null) }
    var focusKey by remember { mutableStateOf<LocalDate?>(null) }
    var keyboard by remember { mutableStateOf(false) }
    var panelMounted by remember { mutableStateOf(false) }
    var floating by remember { mutableStateOf(false) }
    var portalShown by remember { mutableStateOf(false) }
    val rootCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val panelFocus = remember { FocusRequester() }

    val count = if (compact) 1 else 2
    val shown = anchor?.let { ordered(it, hover ?: it) } ?: draft
    val activePreset = if (anchor == null) presets.indexOfFirst { it.range(today) == draft } else -1
    val days = shown?.let { it.start.daysUntil(it.end) + 1 } ?: 0
    val committedDirection = rememberDirection(committed)
    val shownDirection = rememberDirection(shown)

    /* ---------- One surface: the trigger's box springs to the panel's box and back ---------- */
    val sw = remember { SpringValue(0f) }
    val sh = remember { SpringValue(0f) }
    val sr = remember { SpringValue(with(density) { TriggerRadius.toPx() }) }
    val sx = remember { SpringValue(0f) }
    val rootW = remember { SpringValue(0f) }
    val sizes = remember { arrayOf(Size.Zero, Size.Zero) } // trigger, panel
    val ready = remember { booleanArrayOf(false) }
    val flight = remember { Flight() }

    fun hostBox(): Pair<Float, Float> {
        val w = host?.coordinates?.size?.width?.toFloat() ?: with(density) { 1000.dp.toPx() }
        return 0f to w
    }
    fun update() {
        val trigger = sizes[0]
        if (trigger.width == 0f) return
        val panel = if (open && sizes[1].width > 0f) sizes[1] else null
        val target = panel ?: trigger
        var offset = 0f
        if (panel != null) {
            val left = host?.boundsOf(rootCoords[0])?.left ?: 0f
            val (bl, br) = hostBox()
            val e = with(density) { Edge.toPx() }
            offset = min(0f, br - e - (left + panel.width))
            offset = max(offset, bl + e - left)
        }
        val r = with(density) { (if (panel != null) PanelRadius else TriggerRadius).toPx() }
        if (!ready[0] || reduced) {
            sw.jump(target.width); sh.jump(target.height); sr.jump(r); sx.jump(offset); rootW.jump(trigger.width)
            ready[0] = true
            return
        }
        val spring = (if (panel != null || open) Grow else Shrink).spec<Float>(.01f)
        if (sw.value != target.width) sw.animateTo(scope, target.width, spring)
        if (sh.value != target.height) sh.animateTo(scope, target.height, spring)
        if (sr.value != r) sr.animateTo(scope, r, spring)
        if (sx.value != offset) sx.animateTo(scope, offset, spring)
        if (rootW.value != trigger.width) rootW.animateTo(scope, trigger.width, ArcMotion.Spring.morph.spec(.01f))
    }

    fun measureLayout(): Pair<Boolean, Dp> {
        val (bl, br) = hostBox()
        val available = with(density) { max(0f, br - bl - Edge.toPx() * 2).toDp() }
        val single = months == 1 || (months == 0 && available < WideMin)
        return single to minOf(352.dp, available)
    }
    fun viewFor(range: ArcDateRange?, single: Boolean, fallback: LocalDate): LocalDate {
        val end = (range?.end ?: fallback).monthStart()
        return if (single) end else end.addMonths(-1)
    }
    fun openPanel() {
        val (single, w) = measureLayout()
        compact = single; panelWidth = w
        draft = committed; anchor = null; hover = null
        view = viewFor(committed, single, today)
        direction = 0
        focusKey = committed?.start ?: today
        keyboard = false
        floating = true; panelMounted = true
        open = true
    }
    fun close() { direction = 0; open = false; anchor = null; hover = null }
    fun apply() {
        val next = anchor?.let { ArcDateRange(it, it) } ?: draft ?: return
        onChange?.invoke(next)
        close()
    }
    fun goTo(next: LocalDate) {
        val delta = monthDiff(next, view)
        if (delta == 0) return
        direction = delta.sign
        view = next
    }
    fun reveal(range: ArcDateRange) {
        val last = view.addMonths(count - 1)
        if (monthDiff(range.start, view) >= 0 && monthDiff(range.end, last) <= 0) return
        goTo(viewFor(range, compact, range.end))
    }
    fun pick(d: LocalDate) {
        focusKey = d
        val a = anchor
        if (a == null) { anchor = d; hover = d; return }
        draft = ordered(a, d); anchor = null; hover = null
    }
    fun choosePreset(p: ArcDateRangePreset) {
        val range = p.range(today)
        draft = range; anchor = null; hover = null; focusKey = range.start
        reveal(range)
    }
    fun onDayKey(k: Key, shift: Boolean): Boolean {
        val d = focusKey ?: return false
        val weekdayIdx = (d.weekday - weekStartsOn + 7) % 7
        val next = when (k) {
            Key.DirectionLeft -> d.addDays(-1); Key.DirectionRight -> d.addDays(1)
            Key.DirectionUp -> d.addDays(-7); Key.DirectionDown -> d.addDays(7)
            Key.MoveHome -> d.addDays(-weekdayIdx); Key.MoveEnd -> d.addDays(6 - weekdayIdx)
            Key.PageUp -> d.shiftMonths(if (shift) -12 else -1); Key.PageDown -> d.shiftMonths(if (shift) 12 else 1)
            Key.Enter, Key.Spacebar, Key.NumPadEnter -> { pick(d); keyboard = true; return true }
            else -> return false
        }.let { clampDate(it, minDate, maxDate) }
        keyboard = true
        focusKey = next
        if (anchor != null) hover = next
        if (monthDiff(next, view) < 0) goTo(next.monthStart())
        else if (monthDiff(next, view.addMonths(count - 1)) > 0) goTo(next.monthStart().addMonths(-(count - 1)))
        return true
    }

    // Opening starts the panel at once; closing keeps it 140ms so its faces can leave, while the surface already shrinks.
    val openState = remember { booleanArrayOf(false) }
    if (openState[0] != open) {
        openState[0] = open
        if (!open) sizes[1] = Size.Zero
        val o = open
        SideEffect { update(); flight.switchTo(if (o) 1 else 0, if (o) Grow else Shrink, scope) }
    }
    LaunchedEffect(Unit) { if (defaultOpen) { withFrameNanos { }; withFrameNanos { }; openPanel() } }
    LaunchedEffect(open) {
        if (open) { frameDelay(16); runCatching { panelFocus.requestFocus() }; return@LaunchedEffect }
        if (!panelMounted) return@LaunchedEffect
        frameDelay(140)
        flight.pos[1] = null
        panelMounted = false
        // The root stays raised until every spring has come to rest, then the trigger returns to the page.
        while (sw.isAnimating || sh.isAnimating || sx.isAnimating || sr.isAnimating || flight.x.isAnimating || flight.y.isAnimating) withFrameNanos { }
        floating = false
        portalShown = false
    }
    if (open) DismissOnOutsidePress({
        val r = host?.boundsOf(rootCoords[0]) ?: return@DismissOnOutsidePress emptyList()
        listOf(r, Rect(r.left + sx.value, r.top, r.left + sx.value + sw.value, r.top + sh.value))
    }) { close() }

    /* ---------- Trigger chrome ---------- */
    val triggerSrc = remember { MutableInteractionSource() }
    val triggerHovered by triggerSrc.collectIsHoveredAsState()
    val lit = triggerHovered && !open
    val fast = if (reduced) tween<Float>(0) else ArcMotion.tween(ArcMotion.Duration.fast)
    val surfaceBg by animateCssColorAsState(if (lit) mixOklab(c.foreground, c.surfaceRaised, .03f) else c.surfaceRaised, fast)
    val surfaceEdge by animateCssColorAsState(if (lit) c.borderStrong else c.border, fast)
    val shadowT by animateFloatAsState(if (open) 1f else 0f, if (reduced) tween(0) else ArcMotion.tween(ArcMotion.Duration.considered))
    val quiet by animateFloatAsState(
        if (open) 0f else 1f,
        if (open) tween(120, easing = ArcMotion.Ease.standard) else tween(220, delayMillis = if (reduced) 0 else 100, easing = ArcMotion.Ease.enter),
    )

    val body = ArcTheme.fonts.body(ArcTextSize.sm)
    val em = with(density) { body.fontSize.toDp() }
    val committedWords = committed?.let { rangeWords(it) } ?: placeholder.split(' ')

    val visual: @Composable () -> Unit = {
        Box {
            // The surface: under the trigger while closed, over it while open.
            val shape = RoundedCornerShape(with(density) { sr.value.toDp() })
            val shadow = lerpShadow(ArcTheme.shadows.resting, ArcTheme.shadows.floating, shadowT)
            Box(
                Modifier
                    .zIndex(if (open) 2f else 0f)
                    .layout { m, _ ->
                        val w = sw.value.roundToInt().coerceAtLeast(0); val h = sh.value.roundToInt().coerceAtLeast(0)
                        val p = m.measure(Constraints.fixed(w, h))
                        layout(w, h) { p.place(IntOffset(sx.value.roundToInt(), 0)) }
                    }
                    .boxShadow(shadow, shape)
                    .clip(shape)
                    .background(surfaceBg)
                    .drawWithContent {
                        drawContent()
                        val s = 1.dp.toPx()
                        drawRoundRect(surfaceEdge, Offset(s / 2, s / 2), Size(size.width - s, size.height - s), CornerRadius(sr.value - s / 2), style = Stroke(s))
                    },
            ) {
                if (panelMounted) Box(Modifier.layout { m, cs ->
                    val p = m.measure(Constraints())
                    if (open) { val sz = Size(p.width.toFloat(), p.height.toFloat()); if (sz != sizes[1]) { sizes[1] = sz; update() } }
                    layout(cs.maxWidth, cs.maxHeight) { p.place(0, 0) }
                }) {
                    Panel(
                        open = open, compact = compact, panelWidth = panelWidth, view = view, count = count, direction = direction,
                        shown = shown, anchor = anchor, hover = hover, today = today, minDate = minDate, maxDate = maxDate,
                        weekStartsOn = weekStartsOn, presets = presets, activePreset = activePreset, days = days,
                        shownDirection = shownDirection, focusKey = if (keyboard) focusKey else null, flight = flight, flightScope = scope, em = em,
                        focusRequester = panelFocus,
                        onKey = { k, shift -> if (k == Key.Escape) { close(); true } else onDayKey(k, shift) },
                        onPick = { pick(it) }, onHover = { if (anchor != null) hover = it }, onLeave = { if (anchor != null) hover = null },
                        onPreset = { choosePreset(it) }, onNav = { goTo(view.addMonths(it)) }, onCancel = { close() }, onApply = { apply() },
                    )
                }
            }
            // The trigger stays in place under the panel. Its icons fade, while the value itself flies to the panel footer and back.
            Row(
                Modifier
                    .zIndex(1f)
                    .height(44.dp)
                    .onSizeChanged { val s = Size(it.width.toFloat(), it.height.toFloat()); if (s != sizes[0]) { sizes[0] = s; update() } }
                    .hoverable(triggerSrc, enabled = !open)
                    .clickable(triggerSrc, null, enabled = !open, role = Role.Button) { openPanel() }
                    .semantics { contentDescription = "$label: ${committed?.let { rangeWords(it).joinToString(" ") } ?: placeholder}" }
                    .padding(start = 14.dp, end = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val quietMod = Modifier.motionFrame({ MotionFrame(alpha = quiet, blur = if (reduced) 0.dp else ArcMotion.Blur.subtle.dp * (1f - quiet)) })
                ArcIconView(ArcIcon.CalendarDays, quietMod, size = 16.dp, color = c.textSecondary, strokeWidth = 1.75f)
                val style = body.copy(letterSpacing = 0.em, fontFeatureSettings = "tnum", fontWeight = if (committed != null) FontWeight.Medium else FontWeight.Normal)
                Rolling(
                    committedWords, committedDirection, style, if (committed != null) c.foreground else c.textSecondary, em, reduced,
                    Modifier.flightSlot(flight, 0, { !open }, scope),
                )
                ArcIconView(ArcIcon.ChevronDown, quietMod, size = 16.dp, color = c.textMuted, strokeWidth = 1.75f)
            }
        }
    }

    // The root holds the trigger's place in the page. While the surface is out, it floats above the page in the overlay layer.
    Box(
        modifier
            .onGloballyPositioned { rootCoords[0] = it }
            .layout { m, cs ->
                val p = m.measure(Constraints())
                val w = if (ready[0]) rootW.value.roundToInt() else p.width
                layout(w.coerceIn(cs.minWidth, cs.maxWidth), with(density) { 44.dp.roundToPx() }) { p.place(0, 0) }
            },
    ) {
        // Until the overlay has drawn its copy, the trigger keeps drawing in place, so no frame is ever empty.
        if (!floating || !portalShown) visual()
    }
    if (floating) Portal(30f) {
        Box(Modifier.fillMaxSize().layout { m, cs ->
            val p = m.measure(Constraints())
            val a = host?.boundsOf(rootCoords[0]) ?: Rect.Zero
            layout(cs.maxWidth, cs.maxHeight) { p.place(IntOffset(a.left.roundToInt(), a.top.roundToInt())) }
        }.onPlaced { if (!portalShown) portalShown = true }) { visual() }
    }
}

/** Panel faces arrive just behind the growing surface and leave ahead of it. */
private class Face(reduced: Boolean) {
    val inP = Animatable(0f)
    val outP = Animatable(0f)
    fun frame(reduced: Boolean): MotionFrame {
        val i = inP.value; val o = outP.value
        if (reduced) return MotionFrame(alpha = i * (1f - o))
        val y0 = -4f * (1f - i); val b0 = 4f * (1f - i)
        val y = y0 + (-2f - y0) * o
        val blur = b0 + (4f - b0) * o
        return MotionFrame(alpha = i * (1f - o), y = y.dp, blur = blur.dp)
    }
}

@Composable
private fun Panel(
    open: Boolean, compact: Boolean, panelWidth: Dp, view: LocalDate, count: Int, direction: Int,
    shown: ArcDateRange?, anchor: LocalDate?, hover: LocalDate?, today: LocalDate, minDate: LocalDate?, maxDate: LocalDate?,
    weekStartsOn: Int, presets: List<ArcDateRangePreset>, activePreset: Int, days: Int, shownDirection: Int,
    focusKey: LocalDate?, flight: Flight, flightScope: kotlinx.coroutines.CoroutineScope, em: Dp, focusRequester: FocusRequester,
    onKey: (Key, Boolean) -> Boolean, onPick: (LocalDate) -> Unit, onHover: (LocalDate) -> Unit, onLeave: () -> Unit,
    onPreset: (ArcDateRangePreset) -> Unit, onNav: (Int) -> Unit, onCancel: () -> Unit, onApply: () -> Unit,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val face = remember { Face(reduced) }
    LaunchedEffect(open) {
        if (open) {
            if (reduced) face.inP.animateTo(1f, mtween(120))
            else face.inP.animateTo(1f, tween(260, delayMillis = 70, easing = ArcMotion.Ease.enter))
        } else face.outP.animateTo(1f, if (reduced) mtween(80) else tween(120, easing = ArcMotion.Ease.standard))
    }
    val faceMod = Modifier.motionFrame({ face.frame(reduced) })
    val cell = if (compact && panelWidth > 0.dp) floor(((panelWidth.value - 24f) / 7f)).coerceIn(32f, 42f).dp else WideCell
    val pad = if (compact) 8.dp else 10.dp

    val body: @Composable () -> Unit = {
        val bodyContent: @Composable () -> Unit = {
            PresetRail(presets, activePreset, compact, open, pad, onPreset)
            Calendars(
                view, count, direction, shown, today, minDate, maxDate, weekStartsOn, cell, focusKey, compact,
                onPick, onHover, onLeave, onNav,
            )
        }
        if (compact) Column(faceMod, verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) { bodyContent() }
        else {
            val border = c.borderSubtle
            Row(
                faceMod.drawBehind { val x = 148.dp.toPx() - .5.dp.toPx(); drawLine(border, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx()) },
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) { bodyContent() }
        }
    }

    val footer: @Composable () -> Unit = {
        val border = c.borderSubtle
        Row(
            Modifier
                .padding(top = if (compact) 6.dp else 10.dp)
                .drawBehind { drawLine(border, Offset(0f, .5.dp.toPx()), Offset(size.width, .5.dp.toPx()), 1.dp.toPx()) }
                .padding(start = if (compact) 11.dp else 12.dp, end = 2.dp, top = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                val words = shown?.let { rangeWords(it) } ?: listOf("No", "dates")
                Rolling(
                    words, shownDirection, ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium).copy(fontFeatureSettings = "tnum"), c.foreground, em, reduced,
                    Modifier.flightSlot(flight, 1, { true }, flightScope),
                )
                val xs = ArcTheme.fonts.body(ArcTextSize.xs).copy(letterSpacing = (-.14).sp, fontFeatureSettings = "tnum")
                Box(faceMod.defaultMinSize(minHeight = with(density) { (xs.fontSize * 1.4f).toDp() })) {
                    if (shown != null) {
                        val text = if (anchor != null && anchor == hover) "Pick an end date" else "$days ${if (days == 1) "day" else "days"}"
                        Rolling(text.split(' '), shownDirection, xs, c.textMuted, with(density) { xs.fontSize.toDp() }, reduced)
                    }
                }
            }
            Row(faceMod, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                ActionButton("Cancel", primary = false, enabled = true, onClick = onCancel)
                ActionButton("Apply", primary = true, enabled = shown != null, onClick = onApply)
            }
        }
    }

    // The footer never widens the panel: it takes the body's width (CSS `width: 0; min-width: 100%`).
    Layout(
        { Box { body() }; Box { footer() } },
        Modifier
            .then(if (compact && panelWidth > 0.dp) Modifier.width(panelWidth) else Modifier)
            .focusRequester(focusRequester)
            .onKeyEvent { e -> if (e.type == KeyEventType.KeyDown) onKey(e.key, e.isShiftPressed) else false }
            .focusable()
            .padding(pad),
    ) { ms, cs ->
        val b = ms[0].measure(Constraints(maxWidth = cs.maxWidth))
        val w = max(b.width, cs.minWidth)
        val f = ms[1].measure(Constraints.fixedWidth(w))
        layout(w, b.height + f.height) {
            b.place((w - b.width) / 2, 0)
            f.place(0, b.height)
        }
    }
}

@Composable
private fun PresetRail(presets: List<ArcDateRangePreset>, active: Int, compact: Boolean, open: Boolean, pad: Dp, onPreset: (ArcDateRangePreset) -> Unit) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val scope = rememberCoroutineScope()
    val bounds = remember { arrayOfNulls<Rect>(presets.size) }
    val gx = remember { SpringValue(0f) }; val gy = remember { SpringValue(0f) }
    val gw = remember { SpringValue(0f) }; val gh = remember { SpringValue(0f) }
    val go = remember { Animatable(0f) }
    val scroll = rememberScrollState()
    var placed by remember { mutableStateOf(false) }
    LaunchedEffect(active, placed, compact) {
        val b = bounds.getOrNull(active)
        if (active < 0 || b == null) { go.animateTo(0f, mtween(if (reduced) 0 else 140)); return@LaunchedEffect }
        if (go.value < .05f || reduced) { gx.jump(b.left); gy.jump(b.top); gw.jump(b.width); gh.jump(b.height) }
        else { val s = Glide.spec<Float>(.01f); gx.animateTo(this, b.left, s); gy.animateTo(this, b.top, s); gw.animateTo(this, b.width, s); gh.animateTo(this, b.height, s) }
        scope.launch { go.animateTo(1f, mtween(if (reduced) 0 else 160)) }
        if (compact && (b.left < scroll.value || b.right > scroll.value + scroll.viewportSize)) scroll.animateScrollTo((b.left - 12f).roundToInt().coerceAtLeast(0))
    }
    val border = c.borderSubtle
    val highlight = c.foreground.copy(alpha = .065f)
    val drawHighlight = Modifier.drawBehind {
        val r = 12.dp.toPx()
        if (go.value > 0f) drawRoundRect(highlight.copy(alpha = highlight.alpha * go.value), Offset(gx.value, gy.value), Size(gw.value, gh.value), CornerRadius(r))
    }
    val items: @Composable () -> Unit = {
        presets.forEachIndexed { i, p ->
            PresetButton(p.label, i == active, compact, Modifier.onPlaced { co ->
                val pos = co.positionInParent(); bounds[i] = Rect(pos, Size(co.size.width.toFloat(), co.size.height.toFloat()))
                if (!placed) placed = true
            }) { onPreset(p) }
        }
    }
    if (compact) {
        Box(
            Modifier
                .layout { m, cs ->
                    // margin: 0 -8px: the row reaches the panel's edges.
                    val e = 8.dp.roundToPx()
                    val p = m.measure(cs.copy(maxWidth = cs.maxWidth + 2 * e, minWidth = 0))
                    layout(cs.maxWidth, p.height) { p.place(-e, 0) }
                }
                .drawBehind { drawLine(border, Offset(0f, size.height - .5.dp.toPx()), Offset(size.width, size.height - .5.dp.toPx()), 1.dp.toPx()) },
        ) {
            Row(
                Modifier.horizontalScroll(scroll).padding(start = 8.dp, end = 8.dp, bottom = 8.dp).then(drawHighlight),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) { items() }
        }
    } else {
        Box(
            Modifier
                .width(148.dp)
                .padding(end = 11.dp),
        ) {
            Column(Modifier.then(drawHighlight), verticalArrangement = Arrangement.spacedBy(2.dp)) { items() }
        }
    }
}


@Composable
private fun PresetButton(text: String, pressed: Boolean, compact: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val fast = ArcMotion.tween<Float>(ArcMotion.Duration.fast)
    val fg by animateCssColorAsState(if (pressed || hovered) c.foreground else c.textSecondary, fast)
    val bg by animateCssColorAsState(if (hovered && !pressed) c.foreground.copy(alpha = .04f) else c.foreground.copy(alpha = 0f), fast)
    Box(
        modifier
            .height(32.dp)
            .then(if (compact) Modifier else Modifier.fillMaxWidth())
            .background(bg, RoundedCornerShape(12.dp))
            .hoverable(src)
            .clickable(src, null, role = Role.Button) { onClick() }
            .semantics { selected = pressed }
            .padding(horizontal = if (compact) 11.dp else 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        ArcText(text, style = ArcTheme.fonts.body(ArcTextSize.sm, if (pressed) FontWeight.Medium else FontWeight.Normal).copy(letterSpacing = 0.em), color = fg, maxLines = 1)
    }
}


@Composable
private fun Calendars(
    view: LocalDate, count: Int, direction: Int, shown: ArcDateRange?, today: LocalDate, minDate: LocalDate?, maxDate: LocalDate?,
    weekStartsOn: Int, cell: Dp, focusKey: LocalDate?, compact: Boolean,
    onPick: (LocalDate) -> Unit, onHover: (LocalDate) -> Unit, onLeave: () -> Unit, onNav: (Int) -> Unit,
) {
    val reduced = ArcTheme.reducedMotion
    val dir = remember { intArrayOf(0) }
    dir[0] = direction
    Box(
        Modifier
            .padding(horizontal = 2.dp)
            .pointerInput(Unit) {
                awaitPointerEventScope { while (true) { val e = awaitPointerEvent(); if (e.type == PointerEventType.Exit) onLeave() } }
            },
    ) {
        // The viewport keeps a fixed six-week height and stacks the leaving and arriving months in one cell.
        Box(
            Modifier
                .height(60.dp + cell * 6)
                .clipWithMargin(2.dp),
        ) {
            PopSwap(view.monthIndex * 10 + count) { k ->
                val v = monthFromIndex(k / 10)
                val d = dir[0]
                val m = if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(mtween(120)), MotionSpecs.all(mtween(80)))
                else presence(
                    MotionFrame(alpha = 0f, x = (48 * d).dp),
                    MotionFrame(alpha = 0f, x = (-36 * d).dp),
                    MotionSpecs(opacity = tween(220, easing = ArcMotion.Ease.enter), transform = Slide.spec(.001f), blur = snapSpec()),
                    MotionSpecs(opacity = tween(140, easing = ArcMotion.Ease.standard), transform = Slide.spec(.001f), blur = snapSpec()),
                )
                Row(m, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    for (i in 0 until k % 10) {
                        val month = v.addMonths(i)
                        key(month.monthIndex) {
                            RangeMonth(month, shown, today, minDate, maxDate, weekStartsOn, cell, focusKey, onPick, onHover)
                        }
                    }
                }
            }
        }
        RangeNav(ArcIcon.ChevronLeft, "Previous month", minDate != null && monthDiff(view, minDate) <= 0, Modifier.align(Alignment.TopStart)) { onNav(-1) }
        RangeNav(ArcIcon.ChevronRight, "Next month", maxDate != null && monthDiff(view.addMonths(count - 1), maxDate) >= 0, Modifier.align(Alignment.TopEnd)) { onNav(1) }
    }
}

private fun snapSpec(): FiniteAnimationSpec<Float> = androidx.compose.animation.core.snap()

/** `overflow: clip` with `overflow-clip-margin`: content may paint [margin] past the box, no further. */
private fun Modifier.clipWithMargin(margin: Dp): Modifier = this.drawWithContent {
    val m = margin.toPx()
    clipRect(-m, -m, size.width + m, size.height + m) { this@drawWithContent.drawContent() }
}

@Composable
private fun RangeNav(icon: ArcIcon, label: String, disabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val scale by rememberPressScale(src, PressSpec.css(.92f), enabled = !disabled)
    val fast = ArcMotion.tween<Float>(ArcMotion.Duration.fast)
    val lit = hovered && !disabled
    val bg by animateCssColorAsState(if (lit) c.foreground.copy(alpha = .065f) else c.foreground.copy(alpha = 0f), fast)
    val fg by animateCssColorAsState(if (lit) c.foreground else c.textSecondary, fast)
    Box(
        modifier
            .size(32.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (disabled) .35f else 1f }
            .background(bg, CircleShape)
            .hoverable(src, !disabled)
            .clickable(src, null, enabled = !disabled, role = Role.Button) { onClick() }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { ArcIconView(icon, size = 16.dp, color = fg, strokeWidth = 1.75f) }
}

/** One week's slice of the highlight, in fractions of the row. */
private class BarAnim(seg: Pair<Float, Float>?) {
    val left = SpringValue(seg?.first ?: 0f)
    val width = SpringValue(seg?.second ?: 0f)
    val opacity = Animatable(if (seg != null) 1f else 0f)
    var empty = seg == null
    var last: Pair<Float, Float>? = seg
}

/** A solid end of the range, placed in cells. */
private class ThumbAnim(cell: Pair<Int, Int>?) {
    val x = SpringValue((cell?.second ?: 0).toFloat())
    val y = SpringValue((cell?.first ?: 0).toFloat())
    val opacity = Animatable(if (cell != null) 1f else 0f)
    val scale = SpringValue(if (cell != null) 1f else .8f)
    var hidden = cell == null
    var last: Pair<Int, Int>? = cell
}

@Composable
private fun RangeMonth(
    month: LocalDate, range: ArcDateRange?, today: LocalDate, minDate: LocalDate?, maxDate: LocalDate?, weekStartsOn: Int, cell: Dp,
    focusKey: LocalDate?, onPick: (LocalDate) -> Unit, onHover: (LocalDate) -> Unit,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val scope = rememberCoroutineScope()
    val first = month.addDays(-((month.weekday - weekStartsOn + 7) % 7))
    val rows = List(6) { r -> List(7) { col -> first.addDays(r * 7 + col) } }
    val lo = range?.start; val hi = range?.end
    fun colOf(d: LocalDate) = first.daysUntil(d) % 7
    val segments: List<Pair<Float, Float>?> = rows.map { row ->
        if (lo == null || hi == null) return@map null
        val days = row.filter { it.sameMonth(month) }
        if (days.isEmpty()) return@map null
        val rf = days.first(); val rl = days.last()
        val from = if (lo > rf) lo else rf; val to = if (hi < rl) hi else rl
        val unit = 1f / 7f
        when {
            from <= to -> colOf(from) * unit to (colOf(to) - colOf(from) + 1) * unit
            rl < lo -> (colOf(rl) + 1) * unit to 0f
            else -> colOf(rf) * unit to 0f
        }
    }
    fun cellIn(d: LocalDate): Pair<Int, Int> { val i = first.daysUntil(d); return (i / 7) to (i % 7) }
    val startCell = if (lo != null && lo.sameMonth(month)) cellIn(lo) else null
    val endCell = if (hi != null && hi != lo && hi.sameMonth(month)) cellIn(hi) else null

    val bars = remember { List(6) { BarAnim(segments[it]) } }
    val thumbs = remember { listOf(ThumbAnim(startCell), ThumbAnim(endCell)) }
    SideEffect {
        bars.forEachIndexed { i, b ->
            val seg = segments[i]
            if (seg == b.last && (seg == null) == b.empty) return@forEachIndexed
            b.last = seg
            if (seg == null) { b.empty = true; scope.launch { b.opacity.animateTo(0f, mtween(if (reduced) 0 else 140)) }; return@forEachIndexed }
            if (b.empty || reduced) { b.left.jump(seg.first); b.width.jump(seg.second) }
            else { b.left.animateTo(scope, seg.first, Stretch.spec(.0005f)); b.width.animateTo(scope, seg.second, Stretch.spec(.0005f)) }
            b.empty = false
            scope.launch { b.opacity.animateTo(1f, mtween(if (reduced) 0 else 160)) }
        }
        listOf(startCell, endCell).forEachIndexed { i, cl ->
            val t = thumbs[i]
            if (cl == t.last && (cl == null) == t.hidden) return@forEachIndexed
            t.last = cl
            if (cl == null) {
                t.hidden = true
                scope.launch { t.opacity.animateTo(0f, mtween(if (reduced) 0 else 120)) }
                t.scale.animateTo(scope, .8f, mtween(if (reduced) 0 else 120))
                return@forEachIndexed
            }
            if (t.hidden || reduced) { t.x.jump(cl.second.toFloat()); t.y.jump(cl.first.toFloat()) }
            else { t.x.animateTo(scope, cl.second.toFloat(), Glide.spec(.001f)); t.y.animateTo(scope, cl.first.toFloat(), Glide.spec(.001f)) }
            t.hidden = false
            scope.launch { t.opacity.animateTo(1f, mtween(if (reduced) 0 else 160)) }
            if (reduced) t.scale.jump(1f) else t.scale.animateTo(scope, 1f, Glide.spec(.001f))
        }
    }

    val body = ArcTheme.fonts.body(ArcTextSize.sm)
    Column(Modifier.width(cell * 7)) {
        Box(Modifier.width(cell * 7).height(32.dp), contentAlignment = Alignment.Center) {
            ArcText(month.monthYearLabel(), style = body.copy(fontWeight = FontWeight.Medium), color = c.foreground, maxLines = 1)
        }
        Row(Modifier.height(28.dp), verticalAlignment = Alignment.CenterVertically) {
            rows[0].forEach { d ->
                Box(Modifier.width(cell), contentAlignment = Alignment.Center) {
                    ArcText(weekdayShort(d.weekday), style = ArcTheme.fonts.body(ArcTextSize.xs).copy(letterSpacing = (-.14).sp), color = c.textMuted, maxLines = 1)
                }
            }
        }
        val barColor = c.accentSubtle
        val thumbColor = c.accent
        Column(
            Modifier.drawBehind {
                val cp = cell.toPx(); val w = size.width; val inset = 3.dp.toPx()
                bars.forEachIndexed { r, b ->
                    val a = b.opacity.value
                    if (a <= 0f) return@forEachIndexed
                    val h = cp - 6.dp.toPx()
                    drawRoundRect(barColor.copy(alpha = barColor.alpha * a), Offset(b.left.value * w, r * cp + inset), Size(max(0f, b.width.value * w), h), CornerRadius(h / 2))
                }
                thumbs.forEach { t ->
                    val a = t.opacity.value
                    if (a <= 0f) return@forEach
                    val cx = (t.x.value + .5f) * cp; val cy = (t.y.value + .5f) * cp
                    drawCircle(thumbColor.copy(alpha = thumbColor.alpha * a), (cp / 2 - inset) * t.scale.value, Offset(cx, cy))
                }
            },
        ) {
            rows.forEach { row ->
                Row(Modifier.height(cell)) {
                    row.forEach { d ->
                        if (!d.sameMonth(month)) Box(Modifier.size(cell))
                        else {
                            val disabled = (minDate != null && d < minDate) || (maxDate != null && d > maxDate)
                            val edge = d == lo || d == hi
                            RangeDay(d, cell, edge, d == today, disabled, focusKey == d, onPick, onHover)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RangeDay(d: LocalDate, cell: Dp, edge: Boolean, isToday: Boolean, disabled: Boolean, focused: Boolean, onPick: (LocalDate) -> Unit, onHover: (LocalDate) -> Unit) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    LaunchedEffect(hovered) { if (hovered && !disabled) onHover(d) }
    val press by rememberPressScale(src, PressSpec.css(.9f), enabled = !disabled)
    val ink = when { disabled -> c.textMuted; edge -> c.accentForeground; else -> c.foreground }
    val color by animateCssColorAsState(ink, if (reduced) tween(0) else tween(ArcMotion.Duration.fast, delayMillis = if (edge) 40 else 0, easing = ArcMotion.Ease.standard))
    val washOn = !disabled && !edge && (hovered || focused)
    val wash by animateCssColorAsState(if (washOn) c.foreground.copy(alpha = .07f) else c.foreground.copy(alpha = 0f), if (reduced) tween(0) else ArcMotion.tween(ArcMotion.Duration.fast))
    val dot = if (edge) c.accentForeground else c.accent
    Box(
        Modifier
            .size(cell)
            .graphicsLayer { alpha = if (disabled) .5f else 1f }
            .hoverable(src, !disabled)
            .clickable(src, null, enabled = !disabled, role = Role.Button) { onPick(d) }
            .semantics { contentDescription = d.fullLabel(); selected = edge }
            .then(if (isToday) Modifier.drawBehind { drawCircle(dot, 2.dp.toPx(), Offset(size.width / 2, size.height - 5.dp.toPx() - 2.dp.toPx())) } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(cell - 6.dp).graphicsLayer { scaleX = press; scaleY = press }.background(wash, CircleShape), contentAlignment = Alignment.Center) {
            val style = ArcTheme.fonts.body(ArcTextSize.sm, if (edge) FontWeight.Medium else FontWeight.Normal)
                .copy(lineHeight = TextUnit.Unspecified, fontFeatureSettings = "tnum", letterSpacing = 0.em)
            ArcText("${d.dayOfMonth}", style = style, color = color, maxLines = 1)
        }
    }
}

@Composable
private fun ActionButton(text: String, primary: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val scale by rememberPressScale(src, PressSpec.css(.97f), enabled)
    val fast = ArcMotion.tween<Float>(ArcMotion.Duration.fast)
    val lit = hovered && enabled
    val bg by animateCssColorAsState(
        if (primary) (if (lit) c.accentStrong else c.accent) else if (lit) c.surfaceMuted else c.surfaceMuted.copy(alpha = 0f), fast,
    )
    val fg by animateCssColorAsState(if (primary) c.accentForeground else if (lit) c.foreground else c.textSecondary, fast)
    val alpha by animateFloatAsState(if (enabled) 1f else .45f, fast)
    Box(
        Modifier
            .height(36.dp)
            .then(if (primary) Modifier.defaultMinSize(minWidth = 76.dp) else Modifier)
            .graphicsLayer { scaleX = scale; scaleY = scale; this.alpha = alpha }
            .background(bg, RoundedCornerShape(ArcRadius.control))
            .hoverable(src, enabled)
            .clickable(src, null, enabled = enabled, role = Role.Button) { onClick() }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        ArcText(text, style = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium).copy(letterSpacing = 0.em), color = fg, maxLines = 1)
    }
}
