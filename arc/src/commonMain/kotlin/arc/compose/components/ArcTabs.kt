package arc.compose.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.presence
import arc.compose.theme.ArcControlHeight
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.LocalArcContentColor
import arc.compose.theme.LocalArcTextStyle
import arc.compose.theme.boxShadow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

@Immutable
data class ArcTab(val value: String, val label: String, val disabled: Boolean = false)

private val TriggerShape = RoundedCornerShape(ArcRadius.control - 3.dp)
private val EdgeFade = 35.dp
private val EdgeButton = 33.dp

/**
 * Port of registry/components/tabs. The selection glides between triggers on the morph spring; panels slide a few
 * pixels the way the selection moved and crossfade, the outgoing one popping out in place while the incoming one grows
 * or shrinks from its height. A list wider than its parent scrolls, with arrow buttons and faded edges.
 */
@Composable
fun ArcTabs(
    tabs: List<ArcTab>,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (String) -> Unit,
) {
    var direction by remember { mutableIntStateOf(1) }
    val panelHeight = remember { floatArrayOf(-1f) }
    Column(modifier) {
        ArcTabsList(tabs, value, onValueChange = { next ->
            val from = tabs.indexOfFirst { it.value == value }
            val to = tabs.indexOfFirst { it.value == next }
            if (from >= 0 && to >= 0 && from != to) direction = if (to > from) 1 else -1
            onValueChange(next)
        })
        val reduced = ArcTheme.reducedMotion
        PopSwap(value) { tab ->
            val dir = direction
            val motion = if (reduced) presence(
                MotionFrame(alpha = 0f), MotionFrame(alpha = 0f),
                MotionSpecs.all(tween(ArcMotion.Duration.instant)), MotionSpecs.all(tween(100)),
            ) else presence(
                MotionFrame(alpha = 0f, x = (8 * dir).dp), MotionFrame(alpha = 0f, x = (-6 * dir).dp),
                MotionSpecs(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter), ArcMotion.Spring.smooth.spec()),
                MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)),
            )
            Box(Modifier.padding(top = ArcSpace.s4).then(Modifier.panelHeightImpl(this, panelHeight, reduced)).then(motion)) {
                CompositionLocalProvider(
                    LocalArcTextStyle provides ArcTheme.fonts.body(ArcTextSize.sm),
                    LocalArcContentColor provides ArcTheme.colors.textSecondary,
                ) { content(tab) }
            }
        }
    }
}

/**
 * The incoming panel starts at the outgoing panel's height and springs to its own, clipping only while it grows; the
 * active panel keeps [shared] up to date so the next one can start from it.
 */
@Composable
private fun Modifier.panelHeightImpl(scope: AnimatedVisibilityScope, shared: FloatArray, reduced: Boolean): Modifier {
    val from = remember { shared[0] }
    val h = remember { Animatable(-1f) }
    val co = rememberCoroutineScope()
    var growing by remember { mutableStateOf(false) }
    val active = scope.transition.targetState == EnterExitState.Visible
    return this
        .drawWithContent { if (growing) clipRect { this@drawWithContent.drawContent() } else drawContent() }
        .layout { measurable, constraints ->
            val p = measurable.measure(constraints)
            val target = p.height.toFloat()
            if (h.value < 0f && h.targetValue < 0f) {
                if (from >= 0f && abs(from - target) > 1f && !reduced) {
                    growing = target > from
                    co.launch { h.snapTo(from); h.animateTo(target, ArcMotion.Spring.smooth.spec()); growing = false }
                } else co.launch { h.snapTo(target) }
            } else if (h.targetValue != target && h.targetValue >= 0f) {
                if (h.isRunning) co.launch { h.animateTo(target, ArcMotion.Spring.smooth.spec()); growing = false } else co.launch { h.snapTo(target) }
            }
            val shown = when {
                h.value >= 0f && (h.isRunning || h.value == target) -> h.value
                h.value < 0f && from >= 0f && abs(from - target) > 1f && !reduced -> from
                else -> target
            }
            if (active) shared[0] = shown
            layout(p.width, shown.roundToInt()) { p.place(0, 0) }
        }
}

/** The tab list alone: a sunken track whose raised selection glides between triggers. */
@Composable
fun ArcTabsList(tabs: List<ArcTab>, value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    val slots = remember { mutableStateMapOf<String, Triple<Float, Float, Float>>() }
    var viewport by remember { mutableIntStateOf(0) }
    val left = remember { Animatable(0f) }
    val width = remember { Animatable(0f) }
    var placed by remember { mutableStateOf(false) }
    val target = slots[value]
    LaunchedEffect(value, target, reduced) {
        val slot = target ?: return@LaunchedEffect
        if (!placed || reduced) { left.snapTo(slot.first); width.snapTo(slot.second); placed = true }
        else {
            launch { left.animateTo(slot.first, ArcMotion.Spring.morph.spec(.1f)) }
            launch { width.animateTo(slot.second, ArcMotion.Spring.morph.spec(.1f)) }
        }
    }
    val overflow = scroll.maxValue > 0
    val atStart = scroll.value <= 1
    val atEnd = scroll.value >= scroll.maxValue - 1
    // The active trigger is scrolled into view, clear of whichever arrow is showing.
    val first = remember { booleanArrayOf(true) }
    LaunchedEffect(value, target != null, viewport, scroll.maxValue) {
        val slot = target ?: return@LaunchedEffect
        if (viewport <= 0 || scroll.maxValue == 0) { first[0] = false; return@LaunchedEffect }
        val pad = with(density) { ArcSpace.s1.toPx() }
        val button = with(density) { 34.dp.toPx() }
        val cur = scroll.value.toFloat()
        val lo = cur + if (scroll.value > 1) button else 0f
        val hi = cur + viewport - if (scroll.value < scroll.maxValue - 1) button else 0f
        val itemL = slot.first + pad
        val itemR = itemL + slot.second
        val delta = if (itemL < lo) itemL - lo else if (itemR > hi) itemR - hi else 0f
        if (delta != 0f) {
            val to = (cur + delta).roundToInt().coerceIn(0, scroll.maxValue)
            if (first[0] || reduced) scroll.scrollTo(to) else scroll.animateScrollTo(to)
        }
        first[0] = false
    }
    val co = rememberCoroutineScope()
    val shape = RoundedCornerShape(ArcRadius.control)
    Box(modifier.border(1.dp, c.border, shape).background(c.surfaceMuted, shape).padding(1.dp)) {
        Box(
            Modifier
                .clip(RoundedCornerShape(ArcRadius.control - 1.dp))
                .onSizeChanged { viewport = it.width }
                .edgeFade(scroll, with(density) { EdgeFade.toPx() })
                .horizontalScroll(scroll),
        ) {
            Box(Modifier.padding(ArcSpace.s1)) {
                if (placed && target != null) {
                    Box(
                        Modifier
                            .graphicsLayer { translationX = left.value }
                            .width(with(density) { width.value.toDp() })
                            .height(with(density) { target.third.toDp() })
                            .boxShadow(ArcTheme.shadows.resting, TriggerShape)
                            .background(c.surface, TriggerShape)
                            .border(1.dp, c.border, TriggerShape),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(ArcSpace.s1), verticalAlignment = Alignment.CenterVertically) {
                    tabs.forEach { tab ->
                        Trigger(tab, tab.value == value, reduced, Modifier.onPlaced {
                            slots[tab.value] = Triple(it.positionInParent().x, it.size.width.toFloat(), it.size.height.toFloat())
                        }) { if (tab.value != value) onValueChange(tab.value) }
                    }
                }
            }
        }
        if (overflow) Box(Modifier.matchParentSize()) {
            val step = { dir: Int -> co.launch { val to = (scroll.value + dir * viewport * .75f).roundToInt().coerceIn(0, scroll.maxValue); if (reduced) scroll.scrollTo(to) else scroll.animateScrollTo(to) } }
            EdgeArrow(ArcIcon.ChevronLeft, !atStart, Modifier.align(Alignment.CenterStart), RoundedCornerShape(topStart = ArcRadius.control - 1.dp, bottomStart = ArcRadius.control - 1.dp)) { step(-1) }
            EdgeArrow(ArcIcon.ChevronRight, !atEnd, Modifier.align(Alignment.CenterEnd), RoundedCornerShape(topEnd = ArcRadius.control - 1.dp, bottomEnd = ArcRadius.control - 1.dp)) { step(1) }
        }

    }
}

@Composable
private fun EdgeArrow(icon: ArcIcon, enabled: Boolean, modifier: Modifier, shape: RoundedCornerShape, onClick: () -> Unit) {
    val c = ArcTheme.colors
    Box(
        modifier
            .alpha(if (enabled) 1f else 0f)
            .width(EdgeButton)
            .fillMaxHeight()
            .background(c.surfaceMuted, shape)
            .clickable(enabled = enabled, indication = null, interactionSource = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { ArcIconView(icon, size = 17.dp, color = c.foreground) }
}

@Composable
private fun Trigger(tab: ArcTab, selected: Boolean, reduced: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val color by animateColorAsState(
        when { selected -> c.accentStrong; hovered || pressed -> c.foreground; else -> c.textMuted },
        if (reduced) androidx.compose.animation.core.snap() else ArcMotion.tween(ArcMotion.Duration.fast),
    )
    Box(
        modifier
            .alpha(if (tab.disabled) .5f else 1f)
            .defaultMinSize(minWidth = 88.dp, minHeight = ArcControlHeight.sm)
            .clip(TriggerShape)
            .hoverable(source, enabled = !tab.disabled)
            .clickable(source, indication = null, enabled = !tab.disabled, role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = ArcSpace.s3),
        contentAlignment = Alignment.Center,
    ) { ArcText(tab.label, style = ArcTheme.fonts.control(ArcTextSize.sm, FontWeight.Medium), color = color, maxLines = 1) }
}
