package arc.compose.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import arc.compose.color.mixOklab
import arc.compose.components.fields.GhostIconButton
import arc.compose.motion.ArcMotion
import arc.compose.motion.ArcSpring
import arc.compose.motion.PopSwap
import arc.compose.motion.delayed
import arc.compose.motion.frameDelay
import arc.compose.motion.textSwap
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

private val CheckPath = Path().apply { moveTo(4f, 12.5f); lineTo(9f, 17.5f); lineTo(20f, 6.5f) }

/**
 * Port of registry/components/toast. It rises 16dp from its edge on the morph spring while the check draws itself; it
 * closes after [durationMs] (when [onOpenChange] is given) or from its close button by sinking back, and a sideways swipe
 * past 80dp or 480dp/s throws it out with the release velocity (a shorter swipe springs home). A new title or description
 * swaps in place while the height follows.
 */
@Composable
fun ArcToast(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    open: Boolean = true,
    onOpenChange: ((Boolean) -> Unit)? = null,
    durationMs: Long = 4500,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var dismissed by remember { mutableStateOf(false) }
    var lastOpen by remember { mutableStateOf(open) }
    if (open != lastOpen) { lastOpen = open; if (open) dismissed = false }
    val visible = open && !dismissed
    val x = remember { Animatable(0f) }
    val y = remember { Animatable(if (reduced) 0f else 16f) }
    val scale = remember { Animatable(if (reduced) 1f else .96f) }
    val alpha = remember { Animatable(0f) }
    var mounted by remember { mutableStateOf(false) }
    var throwTo by remember { mutableStateOf(0f) }
    var throwVelocity by remember { mutableStateOf(0f) }
    var width by remember { mutableStateOf(320) }

    fun dismiss(to: Float, velocity: Float = 0f) { throwTo = to; throwVelocity = velocity; dismissed = true; onOpenChange?.invoke(false) }

    LaunchedEffect(visible) {
        if (visible) {
            if (!mounted) { x.snapTo(0f); y.snapTo(if (reduced) 0f else 16f); scale.snapTo(if (reduced) 1f else .96f); alpha.snapTo(0f); mounted = true }
            if (reduced) { alpha.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.instant)); return@LaunchedEffect }
            launch { x.animateTo(0f, ArcMotion.Spring.morph.spec()) }
            launch { y.animateTo(0f, ArcMotion.Spring.morph.spec()) }
            launch { scale.animateTo(1f, ArcMotion.Spring.morph.spec()) }
            alpha.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter))
        } else if (mounted) {
            if (reduced) { alpha.animateTo(0f, ArcMotion.tween(ArcMotion.Duration.instant)) }
            else if (throwTo != 0f) {
                // The throw keeps its release velocity and settles loosely: it is invisible once the fade ends.
                launch { x.animateTo(throwTo, ArcSpring.visual(.3f).spec(visibilityThreshold = 2f), initialVelocity = throwVelocity) }
                alpha.animateTo(0f, ArcMotion.tween(ArcMotion.Duration.exit))
            } else {
                launch { y.animateTo(8f, ArcMotion.tween(ArcMotion.Duration.exit)) }
                launch { scale.animateTo(.97f, ArcMotion.tween(ArcMotion.Duration.exit)) }
                alpha.animateTo(0f, ArcMotion.tween(ArcMotion.Duration.exit))
            }
            mounted = false
        }
    }
    LaunchedEffect(visible, onOpenChange, durationMs) {
        if (!visible || onOpenChange == null || durationMs <= 0) return@LaunchedEffect
        frameDelay(durationMs); dismiss(0f)
    }
    if (!mounted && !visible) return

    val shape = RoundedCornerShape(ArcRadius.panel)
    val velocity = remember { VelocityTracker() }
    Row(
        modifier.widthIn(max = 416.dp).onSizeChanged { width = it.width }
            .graphicsLayer { translationX = x.value; translationY = y.value.dp.toPx(); scaleX = scale.value; scaleY = scale.value; this.alpha = alpha.value }
            .then(if (reduced) Modifier else Modifier.pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { velocity.resetTracking() },
                    onHorizontalDrag = { change, amount -> velocity.addPosition(change.uptimeMillis, change.position); scope.launch { x.snapTo(x.value + amount) } },
                    onDragEnd = {
                        val v = velocity.calculateVelocity().x
                        val distance = 80.dp.toPx(); val fast = 480.dp.toPx()
                        if (abs(x.value) < distance && abs(v) < fast) scope.launch { x.animateTo(0f, ArcMotion.Spring.snappy.spec(), initialVelocity = v) }
                        else dismiss(sign(if (x.value != 0f) x.value else v) * (width + 48.dp.toPx()), v)
                    },
                )
            })
            .boxShadow(ArcTheme.shadows.floating, shape).background(mixOklab(c.surface, c.background, .94f), shape).border(1.dp, c.border, shape)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(start = 16.dp + 1.dp, end = 14.dp + 1.dp, top = 14.dp + 1.dp, bottom = 14.dp + 1.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        // The status mark: the check draws itself a beat after the toast arrives.
        val draw = remember { Animatable(if (reduced) 1f else 0f) }
        LaunchedEffect(Unit) { draw.animateTo(1f, delayed(120, ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter))) }
        Box(Modifier.size(30.dp).background(mixOklab(c.success, c.surface, .10f), CircleShape).border(1.dp, mixOklab(c.success, c.border, .24f), CircleShape), contentAlignment = Alignment.Center) {
            val tint = c.success
            val measure = remember { PathMeasure().apply { setPath(CheckPath, false) } }
            Canvas(Modifier.size(16.dp)) {
                val part = Path(); measure.getSegment(0f, measure.length * draw.value, part, true)
                scale(size.width / 24f, size.width / 24f, pivot = Offset.Zero) { drawPath(part, tint, style = Stroke(2.25f, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
            }
        }
        Column(
            Modifier.weight(1f).animateContentSize(if (reduced) snap() else ArcMotion.Spring.smooth.spec(IntSize(1, 1))).padding(top = 5.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            val ts = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium)
            val em = with(density) { ts.fontSize.toDp() }
            PopSwap(title) { t -> ArcText(t, textSwap(em, reduced), style = ts, color = c.foreground, maxLines = 1) }
            PopSwap(description) { d -> if (d != null) ArcText(d, textSwap(em, reduced), style = ArcTheme.fonts.body(ArcTextSize.sm), color = c.textSecondary) }
        }
        Box(Modifier.layout { m, cs -> val p = m.measure(cs); layout(p.width - 2.dp.roundToPx(), p.height - 1.dp.roundToPx()) { p.place(0, -1.dp.roundToPx()) } }) {
            GhostIconButton(ArcIcon.X, 32.dp, 16.dp, "Dismiss notification", .96f, cssRelease = true, pill = true) { dismiss(0f) }
        }
    }
}
