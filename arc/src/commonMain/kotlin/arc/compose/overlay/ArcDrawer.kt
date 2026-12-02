package arc.compose.overlay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.dialog
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import arc.compose.color.mixOklab
import arc.compose.color.oklch
import arc.compose.components.fields.GhostIconButton
import arc.compose.motion.ArcMotion
import arc.compose.motion.ArcSpring
import arc.compose.motion.PopSwap
import arc.compose.motion.textSwap
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow
import kotlinx.coroutines.launch
import kotlin.math.sqrt

/**
 * Port of registry/components/drawer. The page dims and blurs (4dp) while the panel springs fully opaque from its own edge
 * on the smooth spring; it returns faster (240ms) with a late fade so its shadow leaves with it. The header is a drag
 * handle: dragging past the open position resists (square root), and past a third of the panel or a flick faster than
 * 500dp/s toward the edge closes it with the release velocity; otherwise it springs back.
 */
@Composable
fun ArcDrawer(
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    side: ArcSide = ArcSide.Right,
    description: String? = null,
    closeLabel: String = "Close",
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val horizontal = side == ArcSide.Left || side == ArcSide.Right
    val sign = if (side == ArcSide.Right || side == ArcSide.Bottom) 1f else -1f
    val overlay = remember { Animatable(0f) }
    val offset = remember { Animatable(0f) }   // px along the axis, positive toward the edge it is anchored to
    val alpha = remember { Animatable(1f) }
    var size by remember { mutableStateOf(0) }
    var mounted by remember { mutableStateOf(open) }
    var flung by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(open, reduced) {
        if (open) {
            flung = null
            if (!mounted) { overlay.snapTo(0f); alpha.snapTo(if (reduced) 0f else 1f); offset.snapTo(Float.NaN); mounted = true }
            launch { overlay.animateTo(1f, if (reduced) ArcMotion.tween(ArcMotion.Duration.instant) else ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)) }
            if (reduced) { alpha.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.instant)); offset.snapTo(0f) }
            else {
                alpha.snapTo(1f)
                // Wait for the panel's size, then spring in from fully off its edge.
                while (size == 0) androidx.compose.runtime.withFrameMillis { }
                if (offset.value.isNaN()) offset.snapTo(size * sign)
                offset.animateTo(0f, ArcMotion.Spring.smooth.spec())
            }
        } else if (mounted) {
            launch { overlay.animateTo(0f, if (reduced) ArcMotion.tween(ArcMotion.Duration.instant) else ArcMotion.tween(ArcMotion.Duration.fast)) }
            if (reduced) alpha.animateTo(0f, ArcMotion.tween(ArcMotion.Duration.instant))
            else {
                // opacity [1, 1, 0] at times [0, .65, 1], linear, over 240ms.
                launch { alpha.animateTo(0f, keyframes { durationMillis = ArcMotion.Duration.standard; 1f at (ArcMotion.Duration.standard * .65f).toInt() using LinearEasing }) }
                val v = flung
                if (v != null) offset.animateTo(size * sign, ArcSpring.visual(ArcMotion.Duration.standard / 1000f).spec(), initialVelocity = v)
                else offset.animateTo(size * sign, ArcMotion.tween(ArcMotion.Duration.standard))
            }
            mounted = false
        }
    }
    if (!mounted) return
    BackdropBlur { 4.dp * overlay.value }
    Portal(z = 50f) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val narrow = maxWidth <= 640.dp
            val panelSize = if (narrow) maxWidth - ArcSpace.s3 else minOf(480.dp, maxWidth - ArcSpace.s4)
            val radius = if (narrow) 18.dp else 22.dp
            val pad = if (narrow) ArcSpace.s5 else ArcSpace.s6
            Box(Modifier.fillMaxSize().graphicsLayer { this.alpha = overlay.value }.background(oklch(.10f, 0f, 0f, .38f))
                .pointerInput(Unit) { detectTapGestures { if (open) onOpenChange(false) } })
            val shape = when (side) {
                ArcSide.Right -> RoundedCornerShape(topStart = radius, bottomStart = radius)
                ArcSide.Left -> RoundedCornerShape(topEnd = radius, bottomEnd = radius)
                ArcSide.Top -> RoundedCornerShape(bottomStart = radius, bottomEnd = radius)
                ArcSide.Bottom -> RoundedCornerShape(topStart = radius, topEnd = radius)
            }
            val align = when (side) { ArcSide.Right -> Alignment.CenterEnd; ArcSide.Left -> Alignment.CenterStart; ArcSide.Top -> Alignment.TopCenter; ArcSide.Bottom -> Alignment.BottomCenter }
            val velocity = remember { VelocityTracker() }
            Column(
                modifier.align(align).semantics { dialog(); paneTitle = title }
                    .then(if (horizontal) Modifier.width(panelSize).fillMaxHeight() else Modifier.fillMaxWidth().heightIn(max = minOf(512.dp, maxHeight)))
                    .onSizeChanged { size = if (horizontal) it.width else it.height }
                    .graphicsLayer {
                        val o = if (offset.value.isNaN()) size * sign else offset.value
                        if (horizontal) translationX = o else translationY = o
                        this.alpha = alpha.value
                    }
                    .boxShadow(ArcTheme.shadows.floating, shape).background(c.surfaceRaised, shape).border(1.dp, c.border, shape)
                    .pointerInput(Unit) { detectTapGestures { } },
            ) {
                // The header doubles as the drag handle.
                Box(
                    Modifier.fillMaxWidth().pointerInput(side) {
                        var pan = 0f
                        detectDragGestures(
                            onDragStart = { velocity.resetTracking(); pan = offset.value * sign; scope.launch { offset.stop() } },
                            onDrag = { change, amount ->
                                velocity.addPosition(change.uptimeMillis, change.position)
                                pan += (if (horizontal) amount.x else amount.y) * sign
                                // Toward the edge follows the finger; away from it resists.
                                val toward = if (pan >= 0) pan else -sqrt(-pan)
                                scope.launch { offset.snapTo(toward * sign) }
                            },
                            onDragEnd = {
                                val v = velocity.calculateVelocity().let { if (horizontal) it.x else it.y }
                                val toward = offset.value * sign
                                if (toward > size / 3f || (toward > 0 && v * sign > 500.dp.toPx())) { flung = v; onOpenChange(false) }
                                else scope.launch { offset.animateTo(0f, ArcMotion.Spring.snappy.spec()) }
                            },
                        )
                    },
                ) {
                    if (side == ArcSide.Bottom) Box(Modifier.align(Alignment.TopCenter).padding(top = 9.dp).size(36.dp, 4.dp).graphicsLayer { this.alpha = .75f }.background(c.borderStrong, RoundedCornerShape(50)))
                    DrawerHeader(title, description, closeLabel, pad, reduced) { onOpenChange(false) }
                }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(pad + 1.dp), content = content)
            }
        }
    }
}

@Composable
private fun DrawerHeader(title: String, description: String?, closeLabel: String, pad: Dp, reduced: Boolean, onClose: () -> Unit) {
    val c = ArcTheme.colors
    val density = LocalDensity.current
    val titleStyle = ArcTheme.fonts.body(ArcTextSize.lg, FontWeight.Medium)
    Row(
        Modifier.fillMaxWidth().drawBehind { drawLine(c.border, Offset(0f, size.height - .5.dp.toPx()), Offset(size.width, size.height - .5.dp.toPx()), 1.dp.toPx()) }
            .padding(start = pad + 1.dp, end = pad + 1.dp, top = pad + 1.dp, bottom = pad + 1.dp),
        horizontalArrangement = Arrangement.spacedBy(ArcSpace.s5), verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f)) {
            PopSwap(title) { t -> ArcText(t, textSwap(with(density) { titleStyle.fontSize.toDp() }, reduced), style = titleStyle, color = c.foreground) }
            if (description != null) {
                val ds = ArcTheme.fonts.body(ArcTextSize.sm)
                PopSwap(description, Modifier.padding(top = ArcSpace.s2).widthIn(max = 512.dp)) { t -> ArcText(t, textSwap(with(density) { ds.fontSize.toDp() }, reduced), style = ds, color = c.textSecondary) }
            }
        }
        Box(Modifier.layout { m, cs -> val p = m.measure(cs); val dy = ((18.dp * 1.4f - ArcSpace.s8) / 2).roundToPx(); layout(p.width, p.height + dy) { p.place(0, dy) } }) {
            GhostIconButton(ArcIcon.X, ArcSpace.s8, 16.dp, closeLabel, .96f, cssRelease = true, strokeWidth = 1.75f, bordered = true,
                restBackground = mixOklab(c.surfaceMuted, Color.Transparent, .65f), restColor = c.textSecondary, onClick = onClose)
        }
    }
}
