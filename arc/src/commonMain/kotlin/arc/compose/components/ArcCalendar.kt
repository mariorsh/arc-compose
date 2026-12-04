package arc.compose.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import arc.compose.color.animateCssColorAsState
import arc.compose.motion.ArcMotion
import arc.compose.motion.ArcSpring
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.PressSpec
import arc.compose.motion.presence
import arc.compose.motion.rememberPressScale
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign

/* ---- Dates, shared with the pickers ---- */

private val MonthNames = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
private val WeekdayNames = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")

/** Sunday is 0, as JavaScript's getDay(). */
val LocalDate.weekday: Int get() = dayOfWeek.isoDayNumber % 7
fun LocalDate.monthStart(): LocalDate = LocalDate(year, monthNumber, 1)
fun LocalDate.addDays(n: Int): LocalDate = plus(n, DateTimeUnit.DAY)
fun LocalDate.addMonths(n: Int): LocalDate = monthStart().plus(n, DateTimeUnit.MONTH)
/** Moves by whole months and keeps the day, clamped to the shorter month: January 31 plus one month is February 28. */
fun LocalDate.shiftMonths(n: Int): LocalDate = plus(n, DateTimeUnit.MONTH)
fun LocalDate.sameMonth(other: LocalDate?) = other != null && year == other.year && monthNumber == other.monthNumber
val LocalDate.monthIndex: Int get() = year * 12 + monthNumber - 1
fun monthFromIndex(index: Int): LocalDate = LocalDate(Math.floorDiv(index, 12), Math.floorMod(index, 12) + 1, 1)
fun LocalDate.monthYearLabel() = "${MonthNames[monthNumber - 1]} $year"
fun LocalDate.fullLabel() = "${WeekdayNames[weekday]}, ${MonthNames[monthNumber - 1]} $dayOfMonth, $year"
fun LocalDate.shortLabel() = "${MonthNames[monthNumber - 1].take(3)} $dayOfMonth, $year"
fun weekdayShort(index: Int) = WeekdayNames[index].take(2)
/** Every month shows six weeks, so the grid keeps one height and never jumps while months change. */
fun makeWeeks(month: LocalDate): List<List<LocalDate>> {
    val start = month.addDays(-month.weekday)
    return List(6) { w -> List(7) { d -> start.addDays(w * 7 + d) } }
}
fun todayLocal(): LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault())

private object Math {
    fun floorDiv(a: Int, b: Int) = floor(a.toDouble() / b).toInt()
    fun floorMod(a: Int, b: Int) = a - floorDiv(a, b) * b
}

/* ---- Calendar ---- */

/** Months sit side by side on one strip. Rapid clicks retarget the same spring, so the strip never queues or stacks panes. */
private val StripSpring = ArcSpring.visual(.36f)

/**
 * Port of registry/components/calendar. Months slide on one strip, the selected disc glides between days on a straight line (and keeps
 * gliding while the strip moves), and each number flips colour as the disc actually passes it. The title crossfades toward the side the
 * strip travels to.
 */
@Composable
fun ArcCalendar(
    modifier: Modifier = Modifier,
    value: LocalDate? = null,
    onChange: ((LocalDate) -> Unit)? = null,
    month: LocalDate? = null,
    onMonthChange: ((LocalDate) -> Unit)? = null,
    minDate: LocalDate? = null,
    maxDate: LocalDate? = null,
    disabledDates: ((LocalDate) -> Boolean)? = null,
    showToday: Boolean = false,
    today: LocalDate? = remember { todayLocal() },
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    var internalMonth by remember { mutableStateOf((value ?: today ?: todayLocal()).monthStart()) }
    val shown = month?.monthStart() ?: internalMonth
    var focused by remember { mutableStateOf(value) }
    var keyboard by remember { mutableStateOf(false) }
    var hasFocus by remember { mutableStateOf(false) }

    // Direction is read from the month itself, so arrows, keys, Today and a controlled month all travel the same way.
    val dirState = remember { intArrayOf(shown.monthIndex, 0) }
    if (dirState[0] != shown.monthIndex) { dirState[1] = if (shown.monthIndex > dirState[0]) 1 else -1; dirState[0] = shown.monthIndex }
    val direction = dirState[1]

    val target = shown.monthIndex
    val position = remember { Animatable(target.toFloat()) }
    LaunchedEffect(target, reduced) {
        val from = position.value
        if (from == target.toFloat()) return@LaunchedEffect
        if (reduced) { position.snapTo(target.toFloat()); return@LaunchedEffect }
        // Long jumps (Today, a year with Shift) start one month away, so the strip never scrolls through the months between.
        if (abs(target - from) > 2) position.snapTo(target - sign(target - from))
        position.animateTo(target.toFloat(), StripSpring.spec(.002f))
    }
    val span by remember { derivedStateOf { floor(position.value + 1e-3f).toInt() to ceil(position.value - 1e-3f).toInt() } }
    val panes = setOf(span.first, span.second, target).sorted()

    fun isDisabled(d: LocalDate) = (minDate != null && d < minDate) || (maxDate != null && d > maxDate) || disabledDates?.invoke(d) == true
    fun changeMonth(m: LocalDate) { val n = m.monthStart(); if (month == null) internalMonth = n; onMonthChange?.invoke(n) }
    val prev = shown.addMonths(-1); val next = shown.addMonths(1)
    val prevDisabled = minDate != null && prev < minDate.monthStart()
    val nextDisabled = maxDate != null && next > maxDate.monthStart()
    val todaySelectable = today != null && !isDisabled(today) && onChange != null
    val todayIdle = today != null && shown.sameMonth(today) && (!todaySelectable || value == today)

    // The disc glides between days, so each number flips colour as the disc passes it: the day it leaves waits longer on short hops,
    // the day it lands on waits longer on long ones.
    val handoff = remember { arrayOf<Any?>(value, null, null, 0f) }
    if (handoff[0] != value) {
        val last = handoff[0] as LocalDate?
        val dist = if (last != null && value != null) {
            val days = last.daysUntil(value); val cols = value.weekday - last.weekday
            hypot(cols.toFloat(), (days - cols) / 7f)
        } else 0f
        handoff[1] = last; handoff[2] = value; handoff[3] = dist; handoff[0] = value
    }
    fun numberDelay(d: LocalDate): Int {
        val dist = handoff[3] as Float
        if (dist == 0f || reduced) return 0
        return when (d) {
            handoff[2] -> min(260f, 95f + 85f * ln(dist)).roundToInt()
            handoff[1] -> max(20f, 130f / dist).roundToInt()
            else -> 0
        }
    }

    fun moveFocus(from: LocalDate, to: LocalDate, step: Int) {
        var n = when { minDate != null && to < minDate -> minDate; maxDate != null && to > maxDate -> maxDate; else -> to }
        var tries = 0
        while (tries < 42 && isDisabled(n)) { n = n.addDays(step); tries++ }
        if (isDisabled(n) || n == from) return
        focused = n
        if (!n.sameMonth(shown)) changeMonth(n)
    }
    val tabbable = listOf(focused, value, today).firstOrNull { it != null && it.sameMonth(shown) && !isDisabled(it) }
        ?: makeWeeks(shown).flatten().firstOrNull { it.sameMonth(shown) && !isDisabled(it) }

    BoxWithConstraints(modifier) {
        val width = if (maxWidth < 328.dp) maxWidth else 328.dp
        Column(Modifier.width(width)) {
            // Header: the title crossfades in place, the controls stay put.
            Row(Modifier.fillMaxWidth().padding(bottom = 14.dp).defaultMinSize(minHeight = 34.dp), verticalAlignment = Alignment.CenterVertically) {
                val title = ArcTheme.fonts.body(ArcTextSize.base, FontWeight.Medium).copy(fontFeatureSettings = "tnum")
                PopSwap(shown, Modifier.weight(1f).semantics { contentDescription = shown.monthYearLabel() }, Alignment.CenterStart) { m ->
                    val dir = if (reduced) 0 else direction
                    val enter = if (dir == 0) MotionSpecs.Instant else MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter))
                    val exit = if (dir == 0) MotionSpecs.Instant else MotionSpecs.all(tween(140, easing = ArcMotion.Ease.standard))
                    ArcText(m.monthYearLabel(), presence(MotionFrame(alpha = if (dir == 0) 1f else 0f, x = (dir * 12).dp), MotionFrame(alpha = 0f, x = (dir * -12).dp), enter, exit), style = title, maxLines = 1)
                }
                Row(Modifier.offset(x = 6.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (showToday) NavButton(null, "Today", todayIdle) {
                        if (today != null && !todayIdle) {
                            focused = today
                            if (!today.sameMonth(shown)) changeMonth(today)
                            if (todaySelectable && value != today) onChange?.invoke(today)
                        }
                    }
                    NavButton(ArcIcon.ChevronLeft, "Previous month", prevDisabled) { if (!prevDisabled) changeMonth(prev) }
                    NavButton(ArcIcon.ChevronRight, "Next month", nextDisabled) { if (!nextDisabled) changeMonth(next) }
                }
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val wd = ArcTheme.fonts.body(ArcTextSize.xs, FontWeight.Medium).copy(lineHeight = 24.sp(), textAlign = TextAlign.Center)
                for (i in 0..6) ArcText(weekdayShort(i), Modifier.weight(1f), style = wd, color = c.textMuted, maxLines = 1)
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .clipToBounds()
                    .onFocusChanged { hasFocus = it.hasFocus; if (!it.hasFocus) keyboard = false }
                    .focusable()
                    .onKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                        val d = focused?.takeIf { it.sameMonth(shown) } ?: tabbable ?: return@onKeyEvent false
                        if (e.key == Key.Enter || e.key == Key.Spacebar) { keyboard = true; if (!isDisabled(d)) onChange?.invoke(d); return@onKeyEvent true }
                        val move = when (e.key) {
                            Key.DirectionLeft -> d.addDays(-1) to -1; Key.DirectionRight -> d.addDays(1) to 1
                            Key.DirectionUp -> d.addDays(-7) to -1; Key.DirectionDown -> d.addDays(7) to 1
                            Key.MoveHome -> d.addDays(-d.weekday) to 1; Key.MoveEnd -> d.addDays(6 - d.weekday) to -1
                            Key.PageUp -> d.shiftMonths(if (e.isShiftPressed) -12 else -1) to -1
                            Key.PageDown -> d.shiftMonths(if (e.isShiftPressed) 12 else 1) to 1
                            else -> return@onKeyEvent false
                        }
                        keyboard = true
                        if (focused == null) focused = d
                        moveFocus(d, move.first, move.second)
                        true
                    },
            ) {
                val px = with(androidx.compose.ui.platform.LocalDensity.current) { (width + 16.dp).toPx() }
                for (idx in panes) key(idx) {
                    val paneMonth = monthFromIndex(idx)
                    val present = idx == target
                    Box(Modifier.graphicsLayer {
                        val off = idx - position.value
                        translationX = off * px
                        alpha = 1f - min(1f, abs(off)) * .6f
                    }) {
                        MonthPane(
                            paneMonth, value, today, ::isDisabled, if (present) ::numberDelay else { _ -> 0 }, reduced,
                            focusRing = if (present && keyboard && hasFocus) focused ?: tabbable else null,
                            enabled = present,
                        ) { d -> focused = d; keyboard = false; onChange?.invoke(d) }
                    }
                }
            }
        }
    }
}

private fun Int.sp() = androidx.compose.ui.unit.TextUnit(this.toFloat(), androidx.compose.ui.unit.TextUnitType.Sp)

@Composable
private fun NavButton(icon: ArcIcon?, label: String, disabled: Boolean, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val scale by rememberPressScale(src, PressSpec.css(.96f), enabled = !disabled)
    val fast = ArcMotion.tween<Float>(ArcMotion.Duration.fast)
    val bg by animateCssColorAsState(if (hovered && !disabled) c.surfaceMuted else c.surfaceMuted.copy(alpha = 0f), fast)
    val fg by animateCssColorAsState(if (hovered && !disabled) c.foreground else c.textSecondary, fast)
    val alpha by animateFloatAsState(if (disabled) .36f else 1f, ArcMotion.tween(ArcMotion.Duration.fast))
    Box(
        Modifier
            .height(32.dp)
            .then(if (icon != null) Modifier.width(32.dp) else Modifier.padding(horizontal = 11.dp))
            .graphicsLayer { scaleX = scale; scaleY = scale; this.alpha = alpha }
            .background(bg, CircleShape)
            .hoverable(src)
            .clickable(src, null, onClickLabel = label, role = Role.Button) { onClick() }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) ArcIconView(icon, size = 16.dp, color = fg, strokeWidth = 1.75f)
        else ArcText(label, style = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium).copy(lineHeight = 1.em), color = fg, maxLines = 1)
    }
}

/** One month of six weeks, with its own selection disc placed by week and weekday under the day numbers. */
@Composable
private fun MonthPane(
    paneMonth: LocalDate,
    value: LocalDate?,
    today: LocalDate?,
    isDisabled: (LocalDate) -> Boolean,
    numberDelay: (LocalDate) -> Int,
    reduced: Boolean,
    focusRing: LocalDate?,
    enabled: Boolean,
    onPick: (LocalDate) -> Unit,
) {
    val c = ArcTheme.colors
    val weeks = remember(paneMonth) { makeWeeks(paneMonth) }
    val first = weeks[0][0]
    val cell = value?.let { first.daysUntil(it) }?.takeIf { it in 0 until 42 } ?: -1
    val selSource = remember { MutableInteractionSource() }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val size = (maxWidth - 24.dp) / 7
        SelectionDisc(cell, size, reduced, selSource)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (week in weeks) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (d in week) key(d.toEpochDays()) {
                    DayCell(
                        d, size, outside = !d.sameMonth(paneMonth), selected = d == value, isToday = d == today, disabled = isDisabled(d),
                        delay = numberDelay(d), reduced = reduced, ring = d == focusRing, enabled = enabled,
                        source = if (d == value) selSource else null,
                    ) { onPick(d) }
                }
            }
        }
    }
}

/**
 * The selected disc of one month. It is positioned by week and weekday rather than measured, so it glides on a straight line between any
 * two days, keeps gliding while the strip slides, and retargets mid-flight on a new pick. It only grows in or fades out when the
 * selection enters or leaves this month.
 */
@Composable
private fun SelectionDisc(cell: Int, size: Dp, reduced: Boolean, selSource: MutableInteractionSource) {
    val c = ArcTheme.colors
    val visible = cell >= 0
    val col = remember { Animatable(if (visible) (cell % 7).toFloat() else 0f) }
    val row = remember { Animatable(if (visible) (cell / 7).toFloat() else 0f) }
    val alpha = remember { Animatable(if (visible) 1f else 0f) }
    val scale = remember { Animatable(if (visible) 1f else .6f) }
    val hidden = remember { booleanArrayOf(!visible) }
    LaunchedEffect(cell, reduced) {
        if (!visible) {
            hidden[0] = true
            val fade = if (reduced) tween<Float>(0) else tween(140, easing = ArcMotion.Ease.standard)
            kotlinx.coroutines.coroutineScope { launch { alpha.animateTo(0f, fade) }; launch { scale.animateTo(.6f, fade) } }
            return@LaunchedEffect
        }
        val nc = (cell % 7).toFloat(); val nr = (cell / 7).toFloat()
        kotlinx.coroutines.coroutineScope {
            if (hidden[0] || reduced) { col.snapTo(nc); row.snapTo(nr) }
            else { launch { col.animateTo(nc, ArcMotion.Spring.morph.spec()) }; launch { row.animateTo(nr, ArcMotion.Spring.morph.spec()) } }
            hidden[0] = false
            launch { if (reduced) alpha.snapTo(1f) else alpha.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.enter)) }
            launch { if (reduced) scale.snapTo(1f) else scale.animateTo(1f, ArcMotion.Spring.snappy.spec()) }
        }
    }
    val hovered by selSource.collectIsHoveredAsState()
    val press by rememberPressScale(selSource, PressSpec.css(.94f))
    val fill by animateCssColorAsState(if (hovered) c.accentStrong else c.accent, ArcMotion.tween(ArcMotion.Duration.fast))
    Box(
        Modifier
            .size(size)
            .graphicsLayer {
                val step = size.toPx() + 4.dp.toPx()
                translationX = col.value * step; translationY = row.value * step
                scaleX = scale.value; scaleY = scale.value
                this.alpha = alpha.value
            }
            .graphicsLayer { scaleX = press; scaleY = press }
            .background(fill, CircleShape),
    )
}


@Composable
private fun DayCell(
    d: LocalDate, size: Dp, outside: Boolean, selected: Boolean, isToday: Boolean, disabled: Boolean,
    delay: Int, reduced: Boolean, ring: Boolean, enabled: Boolean, source: MutableInteractionSource?, onClick: () -> Unit,
) {
    val c = ArcTheme.colors
    val own = remember { MutableInteractionSource() }
    val src = source ?: own
    val hovered by src.collectIsHoveredAsState()
    val press by rememberPressScale(src, PressSpec.css(.94f), enabled = !disabled)
    val ink = when { selected -> c.accentForeground; disabled || outside -> c.textMuted; else -> c.foreground }
    val color by animateCssColorAsState(ink, if (reduced) tween(0) else tween(ArcMotion.Duration.fast, delayMillis = delay, easing = ArcMotion.Ease.standard))
    val wash by animateCssColorAsState(if (hovered && !disabled && !selected) c.surfaceMuted else c.surfaceMuted.copy(alpha = 0f), if (reduced) tween(0) else ArcMotion.tween(ArcMotion.Duration.fast))
    val numberAlpha = when { disabled && outside -> .3f; disabled -> .42f; outside && !selected -> .8f; else -> 1f }
    val alpha by animateFloatAsState(numberAlpha, if (reduced) tween(0) else tween(ArcMotion.Duration.fast, delayMillis = delay, easing = ArcMotion.Ease.standard))
    val focusColor = c.focusOutline
    Box(
        Modifier
            .size(size)
            .then(if (ring) Modifier.drawBehind {
                val w = 2.dp.toPx(); val o = 2.dp.toPx()
                drawCircle(focusColor, radius = this.size.width / 2 + o + w / 2, style = androidx.compose.ui.graphics.drawscope.Stroke(w))
            } else Modifier)
            .hoverable(src, enabled = enabled)
            .then(if (enabled && !disabled) Modifier.clickable(src, null, role = Role.Button) { onClick() } else Modifier)
            .semantics { contentDescription = d.fullLabel(); this.selected = selected },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(size).graphicsLayer { scaleX = press; scaleY = press }.background(wash, CircleShape))
        val style = ArcTheme.fonts.body(ArcTextSize.sm, if (selected || isToday) FontWeight.Medium else FontWeight.Normal)
            .copy(lineHeight = androidx.compose.ui.unit.TextUnit.Unspecified, fontFeatureSettings = "tnum", letterSpacing = 0.em)
        Box(Modifier.graphicsLayer { scaleX = press; scaleY = press; this.alpha = alpha }.then(if (isToday) Modifier.drawBehind {
            // Today is a small dot under the number, in the number's colour.
            drawCircle(color, 2.dp.toPx(), Offset(this.size.width / 2, this.size.height + 4.dp.toPx() + 2.dp.toPx()))
        } else Modifier)) {
            ArcText("${d.dayOfMonth}", style = style, color = color, maxLines = 1)
        }
    }
}
