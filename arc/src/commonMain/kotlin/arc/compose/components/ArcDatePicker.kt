package arc.compose.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import arc.compose.color.animateCssColorAsState
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.PressSpec
import arc.compose.motion.frameDelay
import arc.compose.motion.layoutPosition
import arc.compose.motion.presence
import arc.compose.motion.rememberPressScale
import arc.compose.overlay.DismissOnOutsidePress
import arc.compose.overlay.LocalOverlayHost
import arc.compose.overlay.Portal
import arc.compose.theme.ArcControlHeight
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlin.math.roundToInt

/** "Mar 12, 2025" as parts, the way Intl's formatToParts splits it, so each part can roll on its own. */
private fun dateParts(d: LocalDate): List<Pair<Boolean, String>> {
    val m = d.monthYearLabel().substringBefore(' ').take(3)
    return listOf(true to m, false to " ", true to "${d.dayOfMonth}", false to ", ", true to "${d.year}")
}

/** Each part rolls with time: a later date rises from below, an earlier one drops from above. */
@Composable
internal fun androidx.compose.animation.AnimatedVisibilityScope.valueRoll(direction: Int, em: Dp, reduced: Boolean, exitMs: Int = 140): Modifier =
    if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)))
    else presence(
        MotionFrame(alpha = 0f, y = em * (.35f * direction), blur = ArcMotion.Blur.soft.dp),
        MotionFrame(alpha = 0f, y = em * (-.3f * direction), blur = ArcMotion.Blur.subtle.dp),
        MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)),
        MotionSpecs.all(tween(exitMs, easing = ArcMotion.Ease.standard)),
    )

/** The footer confirms the pick: new copy rises in with a soft blur while the old line lifts away. */
@Composable
internal fun androidx.compose.animation.AnimatedVisibilityScope.statusRise(em: Dp, reduced: Boolean): Modifier =
    if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)))
    else presence(
        MotionFrame(alpha = 0f, y = em * .3f, blur = ArcMotion.Blur.soft.dp),
        MotionFrame(alpha = 0f, y = em * -.3f, blur = ArcMotion.Blur.subtle.dp),
        MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)),
        MotionSpecs.all(tween(140, easing = ArcMotion.Ease.standard)),
    )

/** The field trigger shared by the date pickers: a bordered button with a leading icon, its value, and a chevron that turns when open. */
@Composable
internal fun PickerTrigger(
    icon: ArcIcon,
    open: Boolean,
    disabled: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    strokeWidth: Float = 1.75f,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val pressed by src.collectIsPressedAsState()
    val lit = !disabled && (hovered || pressed || open)
    val fast = if (reduced) tween<Float>(0) else ArcMotion.tween(ArcMotion.Duration.fast)
    val edge by animateCssColorAsState(if (lit) c.borderStrong else c.border, fast)
    val bg by animateCssColorAsState(if (lit) c.surfaceMuted else c.surface, fast)
    val turn by animateFloatAsState(if (open) 180f else 0f, if (reduced) tween(0) else tween(ArcMotion.Duration.spring, easing = ArcMotion.Ease.spring))
    val shape = RoundedCornerShape(ArcRadius.control)
    Row(
        modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = ArcControlHeight.md)
            .alpha(if (disabled) .5f else 1f)
            .background(bg, shape)
            .border(1.dp, edge, shape)
            .hoverable(src, !disabled)
            .clickable(src, null, enabled = !disabled, role = Role.Button) { onClick() }
            .semantics { contentDescription = label }
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArcIconView(icon, size = 16.dp, color = c.textMuted, strokeWidth = strokeWidth)
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) { content() }
        ArcIconView(ArcIcon.ChevronDown, Modifier.graphicsLayer { rotationZ = turn }, size = 16.dp, color = c.textMuted, strokeWidth = strokeWidth)
    }
}

/** A raised panel 8dp under [anchor], left aligned, growing from [origin] (px from its top left) on the snappy spring. */
@Composable
internal fun PickerPopover(
    open: Boolean,
    anchor: () -> LayoutCoordinates?,
    width: (Float) -> Float,
    originPx: Offset,
    onPanel: (LayoutCoordinates) -> Unit,
    content: @Composable () -> Unit,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val host = LocalOverlayHost.current
    val density = LocalDensity.current
    var mounted by remember { mutableStateOf(open) }
    val alpha = remember { Animatable(if (open) 1f else 0f) }
    val y = remember { Animatable(0f) }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(open) {
        if (open) {
            mounted = true
            coroutineScope {
                if (reduced) { y.snapTo(0f); scale.snapTo(1f); alpha.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.instant)); return@coroutineScope }
                if (alpha.value == 0f) { y.snapTo(with(density) { (-8).dp.toPx() }); scale.snapTo(.95f) }
                launch { alpha.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.enter)) }
                launch { y.animateTo(0f, ArcMotion.Spring.snappy.spec()) }
                launch { scale.animateTo(1f, ArcMotion.Spring.snappy.spec()) }
            }
        } else if (mounted) {
            val t = tween<Float>(if (reduced) ArcMotion.Duration.instant else 140, easing = ArcMotion.Ease.standard)
            coroutineScope {
                launch { alpha.animateTo(0f, t) }
                if (!reduced) { launch { y.animateTo(with(density) { (-6).dp.toPx() }, t) }; launch { scale.animateTo(.97f, t) } }
            }
            mounted = false
        }
    }
    if (!mounted) return
    val shape = RoundedCornerShape(ArcRadius.panel)
    Portal(60f) {
        Box(Modifier.layout { m, cs ->
            val a = host?.boundsOf(anchor()) ?: Rect.Zero
            val w = width(cs.maxWidth.toFloat()).roundToInt()
            val p = m.measure(androidx.compose.ui.unit.Constraints.fixedWidth(w))
            layout(cs.maxWidth, cs.maxHeight) { p.place(IntOffset(a.left.roundToInt(), (a.bottom + 8.dp.toPx()).roundToInt())) }
        }) {
            Column(
                Modifier
                    .onGloballyPositioned(onPanel)
                    .graphicsLayer {
                        this.alpha = alpha.value; translationY = y.value; scaleX = scale.value; scaleY = scale.value
                        transformOrigin = TransformOrigin(originPx.x / size.width, originPx.y / size.height)
                    }
                    .boxShadow(ArcTheme.shadows.floating, shape)
                    .background(c.surfaceRaised, shape)
                    .border(1.dp, c.border, shape)
                    .padding(17.dp),
            ) { content() }
        }
    }
}

/** The quiet text button of a picker footer. */
@Composable
internal fun FooterButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val press by rememberPressScale(src, PressSpec.css(.97f), enabled)
    val fast = ArcMotion.tween<Float>(ArcMotion.Duration.fast)
    val bg by animateCssColorAsState(if (hovered && enabled) c.surfaceMuted else c.surfaceMuted.copy(alpha = 0f), fast)
    val fg by animateCssColorAsState(if (hovered && enabled) c.foreground else c.textSecondary, fast)
    ArcText(
        text,
        Modifier
            .graphicsLayer { scaleX = press; scaleY = press }
            .alpha(if (enabled) 1f else .4f)
            .background(bg, RoundedCornerShape(ArcRadius.control))
            .hoverable(src, enabled)
            .clickable(src, null, enabled = enabled, role = Role.Button) { onClick() }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        style = ArcTheme.fonts.body(ArcTextSize.xs).copy(letterSpacing = 0.em),
        color = fg, maxLines = 1,
    )
}

/**
 * Port of registry/components/date-picker. A field that opens a calendar under it. Each part of the shown date rolls with time (a later
 * date rises, an earlier one drops) and the parts after a wider one slide along; a pick lets the disc glide onto it and the footer
 * confirm it, then the calendar returns to the field.
 */
@Composable
fun ArcDatePicker(
    label: String,
    modifier: Modifier = Modifier,
    value: LocalDate? = null,
    onChange: ((LocalDate?) -> Unit)? = null,
    description: String? = null,
    placeholder: String = "Select a date",
    minDate: LocalDate? = null,
    maxDate: LocalDate? = null,
    disabledDates: ((LocalDate) -> Boolean)? = null,
    showToday: Boolean = false,
    disabled: Boolean = false,
    defaultOpen: Boolean = false,
    today: LocalDate? = remember { todayLocal() },
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val host = LocalOverlayHost.current
    var open by remember { mutableStateOf(defaultOpen) }
    var month by remember { mutableStateOf((value ?: today ?: todayLocal()).monthStart()) }
    val closeJob = remember { arrayOfNulls<Job>(1) }
    val trigger = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var panel by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val dirState = remember { arrayOf<Any?>(value, 1) }
    if (dirState[0] != value) { val prev = dirState[0] as LocalDate?; dirState[1] = if (value == null || prev == null || value >= prev) 1 else -1; dirState[0] = value }
    val direction = dirState[1] as Int

    fun close() { closeJob[0]?.cancel(); open = false }
    fun show() { closeJob[0]?.cancel(); month = (value ?: today ?: todayLocal()).monthStart(); open = true }
    fun select(d: LocalDate?) {
        onChange?.invoke(d)
        closeJob[0]?.cancel()
        if (reduced || d == null) close() else closeJob[0] = scope.launch { frameDelay(300); open = false }
    }
    if (open) DismissOnOutsidePress({ listOfNotNull(host?.boundsOf(panel), host?.boundsOf(trigger[0])) }) { close() }

    val body = ArcTheme.fonts.body(ArcTextSize.sm)
    val em = with(density) { body.fontSize.toDp() }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        ArcText(label, style = body.copy(fontWeight = FontWeight.Medium), color = c.foreground)
        PickerTrigger(ArcIcon.CalendarDays, open, disabled, value?.shortLabel() ?: placeholder, { if (open) close() else show() }, Modifier.onGloballyPositioned { trigger[0] = it }) {
            val style = body.copy(letterSpacing = 0.em, fontFeatureSettings = "tnum")
            PopSwap(value != null, Modifier.weight(1f), Alignment.CenterStart) { has ->
                if (has && value != null) Row(valueRoll(1, em, reduced)) {
                    dateParts(value).forEachIndexed { i, (rolls, text) ->
                        key(i) {
                            Box(Modifier.layoutPosition(if (reduced) tween(0) else ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter))) {
                                if (!rolls) ArcText(text, style = style, color = c.foreground, maxLines = 1)
                                else PopSwap(text) { t -> ArcText(t, valueRoll(direction, em, reduced), style = style, color = c.foreground, maxLines = 1) }
                            }
                        }
                    }
                } else ArcText(placeholder, valueRoll(-1, em, reduced), style = style, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (description != null) {
            val a by animateFloatAsState(if (open) 0f else 1f, if (reduced) tween(0) else ArcMotion.tween(ArcMotion.Duration.fast))
            ArcText(description, Modifier.alpha(a), style = ArcTheme.fonts.body(ArcTextSize.xs), color = c.textMuted)
        }
    }

    PickerPopover(open, { trigger[0] }, { vw -> minOf(with(density) { 320.dp.toPx() }, vw - with(density) { 32.dp.toPx() }) }, with(density) { Offset(22.dp.toPx(), (-8).dp.toPx()) }, { panel = it }) {
        ArcCalendar(
            value = value, onChange = { select(it) }, month = month, onMonthChange = { month = it },
            minDate = minDate, maxDate = maxDate, disabledDates = disabledDates, showToday = showToday, today = today,
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 14.dp).drawBehind { drawLine(c.borderSubtle, Offset(0f, .5.dp.toPx()), Offset(size.width, .5.dp.toPx()), 1.dp.toPx()) }.padding(top = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
        ) {
            FooterButton("Clear", value != null) { select(null) }
            val xs = ArcTheme.fonts.body(ArcTextSize.xs)
            val xem = with(density) { xs.fontSize.toDp() }
            PopSwap(value, Modifier.weight(1f, fill = false), Alignment.CenterEnd) { v ->
                ArcText(if (v != null) "Selected ${v.shortLabel()}" else "Choose a day", statusRise(xem, reduced), style = xs, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
