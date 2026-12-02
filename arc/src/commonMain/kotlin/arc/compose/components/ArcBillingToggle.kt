package arc.compose.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import arc.compose.color.mixOklab
import arc.compose.color.oklch
import arc.compose.components.text.ArcAnimatedCounter
import arc.compose.motion.ArcMotion
import arc.compose.motion.ArcSpring
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.PressSpec
import arc.compose.motion.presence
import arc.compose.motion.rememberPressScale
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcShadow
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.ShadowLayer
import arc.compose.theme.boxShadow
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

@Immutable
data class ArcBillingOption(
    val value: String,
    val label: String,
    /** Short savings note, e.g. "Save 20%". */
    val badge: String? = null,
    /** Badge text once this option is selected, e.g. "You save $48". Defaults to [badge]. */
    val activeBadge: String? = null,
)

enum class ArcBillingSize { Md, Lg }

val ArcDefaultBillingOptions = listOf(ArcBillingOption("monthly", "Monthly"), ArcBillingOption("yearly", "Yearly", badge = "Save 20%"))

/** Critically damped: the thumb glides and lands without overshoot. */
private val Glide = ArcSpring.visual(.34f)
private val Clip = ArcSpring.visual(.36f)

/**
 * Port of registry/components/billing-toggle. One thumb glides between the options on a critically damped spring, and
 * the savings note on the cheaper period tints and rewrites itself in place once it is chosen.
 */
@Composable
fun ArcBillingToggle(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    options: List<ArcBillingOption> = ArcDefaultBillingOptions,
    size: ArcBillingSize = ArcBillingSize.Md,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val lg = size == ArcBillingSize.Lg
    val h = if (lg) 42.dp else 34.dp
    val pad = if (lg) 4.dp else 3.dp
    val style = ArcTheme.fonts.body(if (lg) ArcTextSize.base else ArcTextSize.sm).copy(lineHeight = 1.em)
    val slots = remember { mutableStateMapOf<String, Pair<Float, Float>>() }
    val selected = options.getOrNull(max(0, options.indexOfFirst { it.value == value }))?.value
    val x = remember { Animatable(0f) }
    val w = remember { Animatable(0f) }
    var placed by remember { mutableStateOf(false) }
    val target = selected?.let { slots[it] }
    LaunchedEffect(target, reduced) {
        val t = target ?: return@LaunchedEffect
        if (!placed || reduced) { x.snapTo(t.first); w.snapTo(t.second); placed = true }
        else {
            launch { x.animateTo(t.first, Glide.spec(.1f)) }
            launch { w.animateTo(t.second, Glide.spec(.1f)) }
        }
    }
    val pill = ArcRadius.pill
    val thumbShadow = if (c.isDark) ArcShadow(listOf(ShadowLayer(0.dp, 0.dp, c.border, spread = 1.dp), ShadowLayer(1.dp, 2.dp, oklch(0f, 0f, 0f, .3f))))
    else ArcShadow(listOf(ShadowLayer(0.dp, 0.dp, c.borderSubtle, spread = 1.dp), ShadowLayer(1.dp, 2.dp, oklch(0f, 0f, 0f, .06f)), ShadowLayer(2.dp, 6.dp, oklch(0f, 0f, 0f, .04f))))
    Box(modifier.border(1.dp, c.borderSubtle, pill).background(c.surfaceMuted, pill).padding(1.dp + pad)) {
        if (placed) {
            Box(
                Modifier
                    .graphicsLayer { translationX = x.value }
                    .width(with(density) { w.value.toDp() })
                    .height(h)
                    .boxShadow(thumbShadow, pill)
                    .background(c.surfaceRaised, pill)
                    .then(if (c.isDark) Modifier.innerShadow(pill, Shadow(0.dp, oklch(1f, 0f, 0f, .05f), offset = DpOffset(0.dp, 1.dp))) else Modifier),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            options.forEach { option ->
                val on = option.value == selected
                BillingOptionView(option, on, h, lg, style, reduced, Modifier.onPlaced { slots[option.value] = it.positionInParent().x to it.size.width.toFloat() }) {
                    onValueChange(option.value)
                }
            }
        }
    }
}

@Composable
private fun BillingOptionView(option: ArcBillingOption, on: Boolean, h: Dp, lg: Boolean, style: TextStyle, reduced: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val color by animateColorAsState(
        when { on -> c.foreground; hovered -> c.textSecondary; else -> c.textMuted },
        if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast),
    )
    val fast = ArcMotion.tween<Float>(ArcMotion.Duration.fast)
    val press by rememberPressScale(source, PressSpec(.97f, fast, fast), enabled = !on)
    val badgeText = if (on) option.activeBadge ?: option.badge else option.badge
    val side = if (lg) 18.dp else 14.dp
    val end = if (badgeText != null) (if (lg) 6.dp else 5.dp) else side
    Box(
        modifier
            .height(h)
            .hoverable(source)
            .clickable(source, indication = null, role = Role.RadioButton, onClick = onClick)
            .semantics { selected = on }
            .padding(start = side, end = end),
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.graphicsLayer { scaleX = press; scaleY = press }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ArcText(option.label, style = style.copy(fontWeight = FontWeight.Medium), color = color, maxLines = 1)
            if (badgeText != null) BillingBadge(badgeText, listOfNotNull(option.badge, option.activeBadge).distinct(), on, h, reduced)
        }
    }
}

@Composable
private fun BillingBadge(text: String, candidates: List<String>, active: Boolean, h: Dp, reduced: Boolean) {
    val c = ArcTheme.colors
    val accent = c.success
    val std = if (reduced) snap<androidx.compose.ui.graphics.Color>() else ArcMotion.tween(ArcMotion.Duration.standard)
    val bg by animateColorAsState(
        if (active) accent.copy(alpha = if (c.isDark) .18f else .13f) else c.foreground.copy(alpha = .06f), std,
    )
    val fg by animateColorAsState(if (!active) c.textSecondary else if (c.isDark) accent else mixOklab(accent, c.foreground, .88f), std)
    val style = ArcTheme.fonts.body(ArcTextSize.xs, FontWeight.Medium).copy(lineHeight = 1.em, fontFeatureSettings = "tnum")
    Box(Modifier.height(h - 10.dp).background(bg, ArcRadius.pill).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
        StableSwap(text, candidates, style, fg, reduced)
    }
}

/** Every candidate reserves the cell, so the box keeps the widest one's width; the visible text crossfades on top. */
@Composable
private fun StableSwap(text: String, candidates: List<String>, style: TextStyle, color: androidx.compose.ui.graphics.Color, reduced: Boolean) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val width = remember(candidates, style) { candidates.maxOf { measurer.measure(it, style).size.width } }
    val em = with(density) { style.fontSize.toDp() }
    Box(
        Modifier
            .width(with(density) { width.toDp() })
            .clipVertical(2.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        PopSwap(text, alignment = Alignment.TopCenter) { t -> ArcText(t, swapMotion(em, reduced), style = style, color = color, maxLines = 1) }
    }
}

/** `overflow-y: clip; overflow-clip-margin: 2px`. */
private fun Modifier.clipVertical(margin: Dp) = drawWithContent {
    val m = margin.toPx()
    clipRect(left = -1e5f, top = -m, right = 1e5f, bottom = size.height + m) { this@drawWithContent.drawContent() }
}

@Composable
private fun androidx.compose.animation.AnimatedVisibilityScope.swapMotion(em: Dp, reduced: Boolean): Modifier =
    if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast)), MotionSpecs.all(snap()))
    else presence(
        MotionFrame(alpha = 0f, y = em * .45f, blur = ArcMotion.Blur.subtle.dp),
        MotionFrame(alpha = 0f, y = em * -.45f, blur = ArcMotion.Blur.subtle.dp),
        MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)),
        MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast)),
    )

/**
 * Port of BillingPrice: a price that rolls to its new amount. The old price and the period ease their width, so
 * nothing beside them jumps.
 */
@Composable
fun ArcBillingPrice(
    amount: Double,
    modifier: Modifier = Modifier,
    currency: String = "$",
    period: String? = null,
    was: Double? = null,
    decimals: Int = 0,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val amountStyle = ArcTheme.fonts.display(ArcTextSize.xxxl, FontWeight.Normal).copy(lineHeight = 1.em, fontFeatureSettings = "tnum")
    val asideStyle = ArcTheme.fonts.body(ArcTextSize.sm)
    val showWas = was != null && was > amount
    Row(modifier, verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            val cs = amountStyle.copy(fontSize = amountStyle.fontSize * .55f)
            val csEm = with(density) { cs.fontSize.toDp() }
            ArcText(currency, Modifier.padding(top = csEm * .12f, end = csEm * .04f), style = cs, color = c.textSecondary)
            ArcAnimatedCounter(amount, decimals = decimals, style = amountStyle)
        }
        Row(Modifier.padding(bottom = with(density) { asideStyle.fontSize.toDp() } * .3f)) {
            val lastWas = remember { mutableStateOf(was) }
            if (was != null) lastWas.value = was
            val state = remember { MutableTransitionState(showWas) }
            state.targetState = showWas
            val clipSpec = Clip.spec(IntSize(1, 1))
            AnimatedVisibility(
                state,
                enter = if (reduced) fadeIn(ArcMotion.tween(ArcMotion.Duration.fast)) else expandHorizontally(clipSpec, Alignment.Start) + fadeIn(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)),
                exit = if (reduced) ExitTransition.None else shrinkHorizontally(clipSpec, Alignment.Start) + fadeOut(ArcMotion.tween(ArcMotion.Duration.fast)),
            ) {
                val v = lastWas.value ?: 0.0
                ArcText(
                    currency + formatFixed(v, decimals), Modifier.padding(end = 6.dp),
                    style = asideStyle.copy(textDecoration = TextDecoration.LineThrough, fontFeatureSettings = "tnum"), color = c.textMuted, maxLines = 1,
                )
            }
            if (period != null) {
                val measurer = rememberTextMeasurer()
                val target = remember(period, asideStyle) { measurer.measure(period, asideStyle).size.width.toFloat() }
                val wAnim = remember { Animatable(-1f) }
                LaunchedEffect(target, reduced) {
                    if (wAnim.value < 0f || reduced) wAnim.snapTo(target) else wAnim.animateTo(target, Clip.spec(.5f))
                }
                val em = with(density) { asideStyle.fontSize.toDp() }
                Box(
                    Modifier
                        .layout { m, cons ->
                            val p = m.measure(cons.copy(minWidth = 0, maxWidth = Int.MAX_VALUE))
                            val ww = if (wAnim.value < 0f) target.roundToInt() else wAnim.value.roundToInt()
                            layout(ww, p.height) { p.place(0, 0) }
                        }
                        .clipHorizontal(2.dp),
                ) {
                    PopSwap(period) { t -> ArcText(t, swapMotion(em, reduced), style = asideStyle, color = c.textMuted, maxLines = 1) }
                }
            }
        }
    }
}

private fun Modifier.clipHorizontal(margin: Dp) = drawWithContent {
    val m = margin.toPx()
    clipRect(left = -m, top = -1e5f, right = size.width + m, bottom = 1e5f) { this@drawWithContent.drawContent() }
}

private fun formatFixed(v: Double, decimals: Int): String {
    if (decimals <= 0) return v.roundToInt().toString()
    var f = 1L; repeat(decimals) { f *= 10 }
    val n = kotlin.math.round(v * f).toLong()
    return "${n / f}.${(n % f).toString().padStart(decimals, '0')}"
}
