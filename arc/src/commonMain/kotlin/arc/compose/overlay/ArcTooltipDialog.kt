package arc.compose.overlay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.dialog
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import arc.compose.color.mixOklab
import arc.compose.color.oklch
import arc.compose.components.fields.GhostIconButton
import arc.compose.motion.ArcMotion
import arc.compose.motion.PopSwap
import arc.compose.motion.springWidth
import arc.compose.motion.textSwap
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow
import kotlinx.coroutines.Job
import arc.compose.motion.frameDelay
import kotlinx.coroutines.launch
import kotlin.time.TimeSource

/** Shared tooltip warmth: while any tooltip is open, and 300ms after the last closes, the next opens at once without travel. */
private object TooltipWarmth {
    var open by mutableIntStateOf(0)
    var coolUntil = TimeSource.Monotonic.markNow()
    val warm get() = open > 0 || coolUntil.hasNotPassedNow()
}

/**
 * Port of registry/components/tooltip. The first tooltip waits 250ms, then rises 3dp from its trigger; within the skip window
 * the next one only fades. Hover and focus open it on desktop; on touch a long press does, as Android tooltips do.
 */
@Composable
fun ArcTooltip(text: String, modifier: Modifier = Modifier, side: ArcSide = ArcSide.Top, shortcut: String? = null, trigger: @Composable (Modifier) -> Unit) {
    val anchor = rememberAnchor()
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    var pressed by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf(false) }
    var instant by remember { mutableStateOf(false) }
    val want = hovered || pressed
    LaunchedEffect(want) {
        if (want) {
            if (!TooltipWarmth.warm) frameDelay(250) else instant = true
            if (!TooltipWarmth.warm) instant = false
            open = true
        } else open = false
    }
    LaunchedEffect(open) {
        if (open) TooltipWarmth.open++
        else if (TooltipWarmth.open > 0) { TooltipWarmth.open--; TooltipWarmth.coolUntil = TimeSource.Monotonic.markNow() + kotlin.time.Duration.parse("300ms") }
    }
    trigger(anchor.modifier.hoverable(source).pointerInput(Unit) { detectTapGestures(onLongPress = { pressed = true }, onPress = { tryAwaitRelease(); pressed = false }) })
    TooltipBubble(text, open, instant, anchor, side, modifier, shortcut)
}

@Composable
private fun TooltipBubble(text: String, open: Boolean, instant: Boolean, anchor: AnchorState, side: ArcSide, modifier: Modifier, shortcut: String? = null) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    var placedSide by remember { mutableStateOf(side) }
    val d = with(density) { 3.dp.toPx() }
    val fy = if (instant) 0f else if (placedSide == ArcSide.Bottom) -d else d
    val motion = rememberFloatingMotion(
        open, FloatingFrame(0f, 0f, fy, if (instant) 1f else .97f), FloatingFrame(0f, 0f, 0f, .98f),
        ArcMotion.tween(if (instant) ArcMotion.Duration.instant else ArcMotion.Duration.fast, if (instant) ArcMotion.Ease.standard else ArcMotion.Ease.enter),
        ArcMotion.tween(if (instant) ArcMotion.Duration.instant else ArcMotion.Duration.fast, if (instant) ArcMotion.Ease.standard else ArcMotion.Ease.enter),
        ArcMotion.tween(ArcMotion.Duration.instant), reduced,
    )
    if (!motion.mounted && !open) return
    val shape = RoundedCornerShape(ArcRadius.control)
    val style = ArcTheme.fonts.body(ArcTextSize.sm)
    val em = with(density) { style.fontSize.toDp() }
    FloatingPanel(anchor, side, ArcAlign.Center, 8.dp, 12.dp, z = 90f) { s, origin ->
        placedSide = s
        Box(
            modifier.graphicsLayer { alpha = motion.alpha.value; translationY = motion.y.value; scaleX = motion.scale.value; scaleY = motion.scale.value; transformOrigin = origin }
                .widthIn(max = 240.dp).boxShadow(ArcTheme.shadows.raised, shape).background(c.foreground, shape)
                .border(1.dp, mixOklab(c.background, c.foreground, .14f), shape).padding(horizontal = ArcSpace.s4 + 1.dp, vertical = ArcSpace.s3 + 1.dp),
        ) {
            // String content crossfades when it changes while open, and the bubble springs to the new size.
            Box(Modifier.springWidth(ArcMotion.Spring.morph.spec(), !reduced)) {
                PopSwap(text to shortcut) { (t, k) ->
                    // A shortcut hint sits after the label in a quieter ink, with tabular numerals.
                    androidx.compose.foundation.layout.Row(textSwap(em, reduced), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(ArcSpace.s3)) {
                        ArcText(t, style = style, color = c.background)
                        if (k != null) ArcText(k, style = style.copy(fontFeatureSettings = "tnum"), color = mixOklab(c.background, c.foreground, .58f))
                    }
                }
            }
        }
    }
}

/**
 * Port of registry/components/dialog. The page dims and blurs (7dp backdrop blur) while the dialog rises 8dp and scales up
 * from .96 on the smooth spring; closing is shorter and quieter and starts from wherever the entrance is. A changed title or
 * description swaps in place.
 */
@Composable
fun ArcDialog(
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    closeLabel: String = "Close dialog",
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val overlay = remember { Animatable(0f) }
    val alpha = remember { Animatable(0f) }
    val y = remember { Animatable(8f) }
    val scale = remember { Animatable(.96f) }
    var mounted by remember { mutableStateOf(open) }
    LaunchedEffect(open, reduced) {
        if (open) {
            if (!mounted) { overlay.snapTo(0f); alpha.snapTo(0f); y.snapTo(if (reduced) 0f else 8f); scale.snapTo(if (reduced) 1f else .96f); mounted = true }
            val fade = if (reduced) ArcMotion.tween<Float>(ArcMotion.Duration.instant) else ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)
            launch { overlay.animateTo(1f, fade) }
            launch { alpha.animateTo(1f, if (reduced) ArcMotion.tween(ArcMotion.Duration.instant) else ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.enter)) }
            if (!reduced) { launch { y.animateTo(0f, ArcMotion.Spring.smooth.spec()) }; launch { scale.animateTo(1f, ArcMotion.Spring.smooth.spec()) } }
        } else if (mounted) {
            val leave = if (reduced) ArcMotion.tween<Float>(ArcMotion.Duration.instant) else ArcMotion.tween(ArcMotion.Duration.fast)
            val jobs = listOf(launch { overlay.animateTo(0f, leave) }, launch { alpha.animateTo(0f, leave) },
                launch { if (!reduced) y.animateTo(4f, leave) }, launch { if (!reduced) scale.animateTo(.98f, leave) })
            jobs.forEach { it.join() }
            mounted = false
        }
    }
    if (!mounted) return
    // backdrop-filter: blur(7px) on the page behind, fading with the overlay.
    BackdropBlur { 7.dp * overlay.value }
    Portal(z = 50f) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val maxW = maxWidth; val maxH = maxHeight
            Box(Modifier.fillMaxSize().graphicsLayer { this.alpha = overlay.value }.background(oklch(.10f, 0f, 0f, .46f))
                .pointerInput(Unit) { detectTapGestures { if (open) onOpenChange(false) } })
            val shape = RoundedCornerShape(ArcRadius.surface)
            Column(
                modifier.semantics { dialog(); paneTitle = title }
                    .graphicsLayer { this.alpha = alpha.value; translationY = y.value.dp.toPx(); scaleX = scale.value; scaleY = scale.value }
                    .width(minOf(maxW - ArcSpace.s8, 440.dp)).heightIn(max = maxH - ArcSpace.s8)
                    .boxShadow(ArcTheme.shadows.floating, shape).background(c.surfaceRaised, shape).border(1.dp, c.border, shape)
                    .pointerInput(Unit) { detectTapGestures { } }
                    .verticalScroll(rememberScrollState()),
            ) {
                val titleStyle = ArcTheme.fonts.body(ArcTextSize.lg, FontWeight.Medium)
                Row(
                    Modifier.fillMaxWidth().drawBehind { drawLine(c.border, androidx.compose.ui.geometry.Offset(0f, size.height - .5.dp.toPx()), androidx.compose.ui.geometry.Offset(size.width, size.height - .5.dp.toPx()), 1.dp.toPx()) }
                        .padding(start = ArcSpace.s6 + 1.dp, end = ArcSpace.s6 + 1.dp, top = ArcSpace.s6 + 1.dp, bottom = ArcSpace.s6 + 1.dp),
                    horizontalArrangement = Arrangement.spacedBy(ArcSpace.s5),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(Modifier.weight(1f)) {
                        PopSwap(title) { t -> ArcText(t, textSwap(with(density) { titleStyle.fontSize.toDp() }, reduced), style = titleStyle, color = c.foreground) }
                        if (description != null) {
                            val ds = ArcTheme.fonts.body(ArcTextSize.sm)
                            PopSwap(description, Modifier.padding(top = ArcSpace.s2)) { t -> ArcText(t, textSwap(with(density) { ds.fontSize.toDp() }, reduced), style = ds, color = c.textSecondary) }
                        }
                    }
                    // Centred on the title's first line: margin-block (18 × 1.4 − 32) / 2.
                    val lineH = 18.dp * 1.4f
                    Box(Modifier.padding(top = ((lineH - ArcSpace.s8) / 2).coerceAtLeast(0.dp))) {
                        DialogClose(closeLabel) { onOpenChange(false) }
                    }
                }
                Column(Modifier.padding(ArcSpace.s6 + 1.dp), content = content)
            }
        }
    }
}

@Composable
private fun DialogClose(label: String, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val shape = RoundedCornerShape(ArcRadius.control)
    Box(Modifier.layout { m, cs -> val p = m.measure(cs); val dy = ((18.dp * 1.4f - ArcSpace.s8) / 2).roundToPx(); layout(p.width, p.height + 2 * dy) { p.place(0, dy) } }) {
        GhostIconButton(ArcIcon.X, ArcSpace.s8, 16.dp, label, .96f, cssRelease = true, strokeWidth = 1.75f, bordered = true,
            restBackground = mixOklab(c.surfaceMuted, Color.Transparent, .5f), restColor = c.textSecondary, onClick = onClick)
    }
}
