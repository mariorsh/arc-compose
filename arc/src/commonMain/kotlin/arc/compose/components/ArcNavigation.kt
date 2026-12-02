package arc.compose.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PressSpec
import arc.compose.motion.presence
import arc.compose.motion.rememberPressScale
import arc.compose.theme.ArcControlHeight
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow
import kotlinx.coroutines.launch

data class ArcBreadcrumbItem(val label: String, val onClick: (() -> Unit)? = null)

/**
 * Port of registry/components/breadcrumb. Crumbs present at first stay still; crumbs added later slide in from the path
 * before them. Each crumb reserves the width of its medium-weight label, so becoming the current page never shifts the path.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArcBreadcrumb(items: List<ArcBreadcrumbItem>, modifier: Modifier = Modifier, label: String = "Breadcrumb") {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val first = remember { items.size }
    var everShown by remember { mutableStateOf(items.size) }
    if (items.size > everShown) everShown = items.size
    val last = remember { mutableStateListOf<ArcBreadcrumbItem>().apply { addAll(items) } }
    items.forEachIndexed { i, it -> if (i < last.size) last[i] = it else last.add(it) }
    FlowRow(modifier.semantics { contentDescription = label }, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        for (index in 0 until everShown) {
            val present = index < items.size
            val item = last.getOrNull(index) ?: continue
            val state = remember { MutableTransitionState(index < first) }
            state.targetState = present
            AnimatedVisibility(state, enter = EnterTransition.None, exit = ExitTransition.None) {
                val m = if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.Instant, MotionSpecs.Instant)
                else presence(
                    MotionFrame(alpha = 0f, x = (-8).dp, blur = ArcMotion.Blur.subtle.dp), MotionFrame(alpha = 0f, x = (-4).dp, blur = ArcMotion.Blur.subtle.dp),
                    MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)),
                )
                Row(m, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (index > 0) ArcIconView(ArcIcon.ChevronRight, size = 16.dp, color = c.borderStrong, strokeWidth = 1.75f)
                    Crumb(item, current = index == items.size - 1)
                }
            }
        }
    }
}

@Composable
private fun Crumb(item: ArcBreadcrumbItem, current: Boolean) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val link = !current && item.onClick != null
    val color by animateColorAsState(
        if (current || (link && hovered)) c.accentStrong else if (link) c.textSecondary else c.textMuted,
        if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast),
    )
    val underline by animateColorAsState(if (link && hovered) mixOklab(color, Color.Transparent, .45f) else Color.Transparent, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    val style = ArcTheme.fonts.body(ArcTextSize.sm, if (current) FontWeight.Medium else FontWeight.Normal)
    var baseline by remember { mutableStateOf(0) }
    Box(
        Modifier.then(if (link) Modifier.hoverable(source).clickable(source, indication = null, role = Role.Button) { item.onClick?.invoke() } else Modifier)
            .padding(horizontal = 2.dp, vertical = 4.dp),
    ) {
        // The medium-weight label reserves the width; the visible label sits over it.
        ArcText(item.label, Modifier.alpha(0f).layout { m, cs -> val p = m.measure(cs); layout(p.width, 0) {} }, style = style.copy(fontWeight = FontWeight.Medium), maxLines = 1)
        ArcText(
            item.label,
            Modifier.layout { m, cs -> val p = m.measure(cs); baseline = p[FirstBaseline]; layout(p.width, p.height) { p.place(0, 0) } }
                // text-decoration: underline 1px, offset 4px below the baseline.
                .drawBehind { if (underline.alpha > 0f) { val y = baseline + 4.dp.toPx() + .5.dp.toPx(); drawLine(underline, Offset(0f, y), Offset(size.width, y), 1.dp.toPx()) } },
            style = style, color = color, maxLines = 1,
        )
    }
}

/**
 * Port of registry/components/pagination. A five-page window; when it shifts, numbers travel like a belt (each by the same
 * number of slots) on the smooth spring, while one shared mark glides to the current page on the morph spring.
 */
@Composable
fun ArcPagination(page: Int, pageCount: Int, onPageChange: (Int) -> Unit, modifier: Modifier = Modifier, label: String = "Pagination") {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val count = pageCount.coerceAtLeast(0)
    if (count == 0) { Row(modifier.semantics { contentDescription = label }) {}; return }
    val current = page.coerceIn(1, count)
    val start = (current - 2).coerceAtMost(count - 4).coerceAtLeast(1)
    val visible = (start until start + minOf(count, 5)).toList()
    val slot = ArcControlHeight.sm + 4.dp
    val shape = RoundedCornerShape(ArcRadius.control)

    // Each number keeps its own x (in slots) and opacity, so a shifted window slides instead of re-rendering.
    class Num(val x: Animatable<Float, *>, val alpha: Animatable<Float, *>)
    val nums = remember { mutableMapOf<Int, Num>() }
    val shown = remember { mutableStateListOf<Int>().apply { addAll(visible) } }
    var prevStart by remember { mutableStateOf(start) }
    val shift = start - prevStart
    visible.forEachIndexed { i, n -> if (n !in nums) nums[n] = Num(Animatable((i + if (prevStart == start) 0 else shift).toFloat()), Animatable(if (prevStart == start) 1f else 0f)) }
    for (n in visible) if (n !in shown) shown.add(n)
    LaunchedEffect(start) {
        val s = start - prevStart
        prevStart = start
        visible.forEachIndexed { i, n ->
            val num = nums.getValue(n)
            if (reduced) { launch { num.x.snapTo(i.toFloat()); num.alpha.snapTo(1f) } }
            else { launch { num.x.animateTo(i.toFloat(), ArcMotion.Spring.smooth.spec()) }; launch { num.alpha.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)) } }
        }
        val leaving = shown.filter { it !in visible }
        leaving.forEach { n ->
            val num = nums.getValue(n)
            launch {
                if (!reduced) {
                    launch { num.alpha.animateTo(0f, ArcMotion.tween(ArcMotion.Duration.instant)) }
                    num.x.animateTo(num.x.value - s, ArcMotion.Spring.smooth.spec())
                }
                shown.remove(n); nums.remove(n)
            }
        }
    }
    // The mark glides to the current page's slot.
    val markX = remember { Animatable(visible.indexOf(current).toFloat()) }
    LaunchedEffect(current, start) {
        val to = (current - start).toFloat()
        if (reduced) markX.snapTo(to) else markX.animateTo(to, ArcMotion.Spring.morph.spec())
    }

    Row(modifier.semantics { contentDescription = label }, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        StepButton(ArcIcon.ChevronLeft, "Previous page", current > 1) { onPageChange(current - 1) }
        Box(Modifier.size(slot * visible.size - 4.dp, ArcControlHeight.sm)) {
            Box(
                Modifier.offset { IntOffset((markX.value * slot.toPx()).toInt(), 0) }.size(ArcControlHeight.sm)
                    .boxShadow(ArcTheme.shadows.resting, shape).background(c.surface, shape).border(1.dp, c.border, shape),
            )
            for (n in shown.toList()) key(n) {
                val num = nums[n]
                if (num != null) PageButton(n, n == current, Modifier.offset { IntOffset((num.x.value * slot.toPx()).toInt(), 0) }.graphicsLayer { alpha = num.alpha.value }) { onPageChange(n) }
            }
        }
        StepButton(ArcIcon.ChevronRight, "Next page", current < count) { onPageChange(current + 1) }
    }
}

@Composable
private fun PageButton(number: Int, current: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val reduced = ArcTheme.reducedMotion
    val bg by animateColorAsState(if (hovered && !current) c.surfaceMuted else c.surfaceMuted.copy(alpha = 0f), if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    val fg by animateColorAsState(if (current || hovered) c.foreground else c.textSecondary, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    Box(
        modifier.size(ArcControlHeight.sm).background(bg, RoundedCornerShape(ArcRadius.control)).hoverable(source)
            .clickable(source, indication = null, role = Role.Button, onClick = onClick).semantics { contentDescription = "Page $number"; selected = current },
        contentAlignment = Alignment.Center,
    ) { ArcText("$number", style = ArcTheme.fonts.control(ArcTextSize.xs, FontWeight.Normal).copy(fontFeatureSettings = "tnum"), color = fg) }
}

@Composable
private fun StepButton(icon: ArcIcon, description: String, enabled: Boolean, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val press by rememberPressScale(source, PressSpec(.96f, tween(100, easing = androidx.compose.animation.core.CubicBezierEasing(0f, 0f, .58f, 1f)), tween(ArcMotion.Duration.spring, easing = ArcMotion.Ease.spring)), enabled)
    val bg by animateColorAsState(if (hovered && enabled) c.surfaceMuted else c.surfaceMuted.copy(alpha = 0f), if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    val fg by animateColorAsState(if (hovered && enabled) c.foreground else c.textSecondary, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    Box(
        Modifier.size(ArcControlHeight.sm).graphicsLayer { scaleX = press; scaleY = press; alpha = if (enabled) 1f else .4f }
            .background(bg, RoundedCornerShape(ArcRadius.control)).hoverable(source, enabled)
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { ArcIconView(icon, size = 16.dp, color = fg) }
}
