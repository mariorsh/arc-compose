package arc.compose.overlay

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import arc.compose.components.fields.GhostIconButton
import arc.compose.motion.ArcMotion
import arc.compose.motion.PopSwap
import arc.compose.motion.frameDelay
import arc.compose.motion.iconSwap
import arc.compose.motion.textSwap
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class ArcToastType { Success, Info, Warning, Error, Loading }
data class ArcToastAction(val label: String, val onClick: (String) -> Unit)

/** A toast in the stack. [version] restarts its clock when it is updated. */
class ArcToastRecord internal constructor(
    val id: String, type: ArcToastType?, title: String, description: String?, action: ArcToastAction?, duration: Long,
) {
    var type by mutableStateOf(type); var title by mutableStateOf(title); var description by mutableStateOf(description)
    var action by mutableStateOf(action); var duration by mutableStateOf(duration); var version by mutableStateOf(0)
    internal var leaving by mutableStateOf(false)
}

/** The stack's API, like useToastStack(): raise, update and dismiss toasts from anywhere. */
@Stable
class ArcToastStackState(private val defaultDuration: Long = 5000, private val limit: Int = 12) {
    internal val toasts = mutableStateListOf<ArcToastRecord>()   // newest first
    private var counter = 0
    fun toast(title: String, type: ArcToastType? = null, description: String? = null, action: ArcToastAction? = null, duration: Long? = null, id: String? = null): String {
        val key = id ?: "toast-${++counter}"
        toasts.firstOrNull { it.id == key && !it.leaving }?.let { update(key, title, type, description, action, duration); return key }
        toasts.add(0, ArcToastRecord(key, type, title, description, action, duration ?: if (type == ArcToastType.Loading) Long.MAX_VALUE else defaultDuration))
        toasts.filter { !it.leaving }.drop(limit).forEach { it.leaving = true }
        return key
    }
    fun update(id: String, title: String? = null, type: ArcToastType? = null, description: String? = null, action: ArcToastAction? = null, duration: Long? = null) {
        val t = toasts.firstOrNull { it.id == id } ?: return
        title?.let { t.title = it }; type?.let { t.type = it; if (duration == null) t.duration = if (it == ArcToastType.Loading) Long.MAX_VALUE else defaultDuration }
        description?.let { t.description = it }; action?.let { t.action = it }; duration?.let { t.duration = it }; t.version++
    }
    fun dismiss(id: String? = null) { toasts.filter { id == null || it.id == id }.forEach { it.leaving = true } }
    internal fun remove(t: ArcToastRecord) { toasts.remove(t) }
}

@Composable
fun rememberToastStack(defaultDuration: Long = 5000, limit: Int = 12) = remember { ArcToastStackState(defaultDuration, limit) }

private const val PEEK = 14f
private const val GAP = 12f
private const val STEP = .05f

enum class ArcToastPosition { BottomRight, BottomCenter, BottomLeft }

/**
 * Port of registry/components/toast-stack. Tucked toasts peek 14dp above the one in front and step back 5% in scale and
 * a shade in tone; hovering (or tapping) the stack opens it into a list with 12dp gaps on the morph spring. New toasts
 * rise from below, closed ones sink 10dp and fade, swiped ones keep flying. Each toast pauses its clock while the stack
 * is open.
 */
@Composable
fun ArcToastStack(state: ArcToastStackState, modifier: Modifier = Modifier, position: ArcToastPosition = ArcToastPosition.BottomRight, visibleToasts: Int = 3) {
    val heights = remember { mutableStateMapOf<String, Float>() }
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    var tapped by remember { mutableStateOf(false) }
    val expanded = hovered || tapped
    val present = state.toasts.filter { !it.leaving }
    Portal(z = 60f) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val narrow = maxWidth <= 480.dp
            val width = minOf(360.dp, maxWidth - ArcSpace.s8)
            val align = when { narrow || position == ArcToastPosition.BottomCenter -> Alignment.BottomCenter; position == ArcToastPosition.BottomLeft -> Alignment.BottomStart; else -> Alignment.BottomEnd }
            val inset = if (narrow) 0.dp else ArcSpace.s6
            val density = LocalDensity.current
            // The list covers the gaps between open toasts, so hover survives the space between them.
            val front = present.firstOrNull()?.let { heights[it.id] } ?: 0f
            val gapPx = with(density) { GAP.dp.toPx() }; val peekPx = with(density) { PEEK.dp.toPx() }
            val tops = present.runningFold(0f) { acc, t -> acc + (heights[t.id] ?: 0f) + gapPx }
            val listHeight = if (present.isEmpty()) 0f else if (expanded) tops.last() - gapPx else front + peekPx * (minOf(present.size, visibleToasts) - 1)
            Box(
                Modifier.align(align).padding(start = inset, end = inset, bottom = if (narrow) ArcSpace.s4 else ArcSpace.s6).width(width)
                    .height(with(density) { listHeight.toDp() }).hoverable(source)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                state.toasts.toList().forEach { t ->
                    key(t.id) {
                        val index = present.indexOf(t)
                        val visible = index in 0 until visibleToasts
                        val depth = minOf(index.coerceAtLeast(0), visibleToasts)
                        val target = if (expanded) StackTarget(-tops.getOrElse(index) { 0f }, 1f, heights[t.id] ?: 0f, if (visible) 1f else 0f, 1f)
                        else StackTarget(-peekPx * depth, 1f - STEP * depth, if (index == 0) heights[t.id] ?: 0f else front, if (visible) 1f else 0f, if (index == 0) 1f else 0f)
                        // The front toast draws on top; leaving ones keep their depth.
                        Box(Modifier.zIndex(if (index >= 0) -index.toFloat() else -visibleToasts - 1f)) {
                            StackItem(t, target, expanded, front = index == 0, state, onMeasure = { heights[t.id] = it }, onTap = { tapped = !tapped })
                        }
                    }
                }
            }
        }
    }
}

private data class StackTarget(val y: Float, val scale: Float, val height: Float, val opacity: Float, val content: Float)

@Composable
private fun StackItem(t: ArcToastRecord, target: StackTarget, expanded: Boolean, front: Boolean, state: ArcToastStackState, onMeasure: (Float) -> Unit, onTap: () -> Unit) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val y = remember { Animatable(0f) }; val scale = remember { Animatable(1f) }; val height = remember { Animatable(0f) }
    val opacity = remember { Animatable(0f) }; val content = remember { Animatable(1f) }; val x = remember { Animatable(0f) }
    var entered by remember { mutableStateOf<Boolean?>(null) }
    var swiped by remember { mutableStateOf(false) }
    LaunchedEffect(target, t.leaving) {
        if (t.leaving) {
            if (!reduced && !swiped) { launch { y.animateTo(y.value + 10.dp.toPxF(density), ArcMotion.Spring.smooth.spec()) }; launch { scale.animateTo(scale.value * .96f, ArcMotion.Spring.smooth.spec()) } }
            opacity.animateTo(0f, tween(if (swiped) 220 else ArcMotion.Duration.exit, easing = ArcMotion.Ease.standard))
            state.remove(t); return@LaunchedEffect
        }
        if (target.height <= 0f) return@LaunchedEffect
        val entering = entered == null
        val morph = !entering && entered != expanded
        entered = expanded
        if (reduced) { y.snapTo(target.y); scale.snapTo(target.scale); height.snapTo(target.height); opacity.animateTo(target.opacity, ArcMotion.tween(ArcMotion.Duration.fast)); content.snapTo(target.content); return@LaunchedEffect }
        if (entering) { y.snapTo(target.y + target.height); scale.snapTo(target.scale); height.snapTo(target.height); content.snapTo(target.content); opacity.snapTo(0f) }
        val spring = if (morph) ArcMotion.Spring.morph else ArcMotion.Spring.smooth
        launch { y.animateTo(target.y, spring.spec()) }; launch { scale.animateTo(target.scale, spring.spec()) }
        if (!entering) launch { height.animateTo(target.height, spring.spec()) }
        launch { opacity.animateTo(target.opacity, if (entering) ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter) else ArcMotion.tween(ArcMotion.Duration.fast)) }
        launch { content.animateTo(target.content, ArcMotion.tween(ArcMotion.Duration.fast)) }
    }
    // The clock pauses while the stack is open and keeps whatever time is left.
    LaunchedEffect(t.version, expanded, t.leaving) {
        if (expanded || t.leaving || t.duration == Long.MAX_VALUE || t.duration <= 0) return@LaunchedEffect
        frameDelay(t.duration); state.dismiss(t.id)
    }
    val tucked = !front && !expanded
    val bg by animateColorAsState(if (tucked) c.surfaceMuted else c.surfaceRaised, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.standard))
    val shape = RoundedCornerShape(ArcRadius.panel)
    val velocity = remember { VelocityTracker() }
    Box(
        Modifier.fillMaxWidth().align2Bottom()
            .graphicsLayer { translationY = y.value; translationX = x.value; scaleX = scale.value; scaleY = scale.value; alpha = opacity.value * (1f - (x.value.coerceAtLeast(0f) / 280.dp.toPx()).coerceIn(0f, .9f)); transformOrigin = TransformOrigin(.5f, 0f) }
            .height(with(density) { height.value.toDp() })
            .boxShadow(if (front || expanded) ArcTheme.shadows.floating else ArcTheme.shadows.raised, shape).background(bg, shape).border(1.dp, c.border, shape).clipToBounds()
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onTap)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { velocity.resetTracking(); scope.launch { x.stop() } },
                    onHorizontalDrag = { change, amount ->
                        velocity.addPosition(change.uptimeMillis, change.position)
                        // Right follows the finger; left resists like an overscroll.
                        val next = x.value + amount
                        scope.launch { x.snapTo(if (next < 0f) -(1f - 1f / (-next * .55f / size.width + 1f)) * size.width * .2f else next) }
                    },
                    onDragEnd = {
                        val v = velocity.calculateVelocity().x
                        val projected = x.value + v / 1000f * .99f / (1f - .99f)
                        if (projected > size.width / 2f) { swiped = true; scope.launch { x.animateTo(size.width * 1.2f, ArcMotion.Spring.smooth.spec(), initialVelocity = v) }; state.dismiss(t.id) }
                        else scope.launch { x.animateTo(0f, ArcMotion.Spring.snappy.spec(), initialVelocity = v) }
                    },
                )
            },
    ) {
        Row(
            Modifier.fillMaxWidth().wrapUnboundedHeight().onSizeChanged { onMeasure(it.height + 2.dp.toPxF(density)) }
                .graphicsLayer { alpha = content.value }.padding(start = ArcSpace.s4 + 1.dp, end = ArcSpace.s3 + 1.dp, top = ArcSpace.s3 + 1.dp, bottom = ArcSpace.s3 + 1.dp),
            horizontalArrangement = Arrangement.spacedBy(ArcSpace.s3), verticalAlignment = Alignment.Top,
        ) {
            val type = t.type
            if (type != null) Box(Modifier.size(18.dp, 20.dp), contentAlignment = Alignment.Center) {
                val color = when (type) { ArcToastType.Success -> c.success; ArcToastType.Info -> c.info; ArcToastType.Warning -> c.warning; ArcToastType.Error -> c.danger; ArcToastType.Loading -> c.textMuted }
                PopSwap(type, alignment = Alignment.Center) { tp ->
                    if (tp == ArcToastType.Loading) Spinner15(color, reduced, iconSwap(reduced))
                    else ArcIconView(when (tp) { ArcToastType.Success -> ArcIcon.CircleCheck; ArcToastType.Info -> ArcIcon.Info; ArcToastType.Warning -> ArcIcon.TriangleAlert; else -> ArcIcon.CircleX }, iconSwap(reduced), size = 16.dp, color = color)
                }
            }
            Column(Modifier.weight(1f)) {
                val ts = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium).copy(lineHeight = 20.sp)
                val em = with(density) { ts.fontSize.toDp() }
                PopSwap(t.title) { s -> ArcText(s, textSwap(em, reduced), style = ts, color = c.foreground) }
                PopSwap(t.description) { d -> if (d != null) ArcText(d, textSwap(em, reduced).padding(top = 2.dp), style = ArcTheme.fonts.body(ArcTextSize.sm).copy(lineHeight = 20.sp), color = c.textSecondary) }
            }
            t.action?.let { a ->
                Box(Modifier.padding(top = 0.dp).graphicsLayer { translationY = -4.dp.toPx() }
                    .height(28.dp).background(c.surface, ArcRadius.pill).border(1.dp, c.border, ArcRadius.pill)
                    .clickable { a.onClick(t.id) }.padding(horizontal = ArcSpace.s3 + 1.dp), contentAlignment = Alignment.Center) {
                    ArcText(a.label, style = ArcTheme.fonts.control(ArcTextSize.sm, FontWeight.Medium), color = c.foreground, maxLines = 1)
                }
            }
            Box(Modifier.graphicsLayer { translationY = -4.dp.toPx(); translationX = 2.dp.toPx() }) {
                GhostIconButton(ArcIcon.X, 28.dp, 16.dp, "Close notification", .96f, cssRelease = true, pill = true) { state.dismiss(t.id) }
            }
        }
    }
}

private fun androidx.compose.ui.unit.Dp.toPxF(d: androidx.compose.ui.unit.Density) = with(d) { toPx() }

/** Items hang from the bottom of the list. */
private fun Modifier.align2Bottom() = layout { m, c -> val p = m.measure(c); layout(c.maxWidth, c.maxHeight) { p.place(0, c.maxHeight - p.height) } }

/** The content measures at its natural height, whatever height the card currently animates through. */
private fun Modifier.wrapUnboundedHeight() = layout { m, c -> val p = m.measure(c.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity)); layout(p.width, p.height) { p.place(0, 0) } }

@Composable
private fun Spinner15(color: androidx.compose.ui.graphics.Color, reduced: Boolean, modifier: Modifier) {
    val turn = if (reduced) 0f else rememberInfiniteTransition("spin").animateFloat(0f, 360f, infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Restart), "t").value
    Canvas(modifier.size(15.dp).graphicsLayer { rotationZ = turn }) {
        val s = 1.75.dp.toPx()
        drawArc(color, 45f, 270f, false, topLeft = androidx.compose.ui.geometry.Offset(s / 2, s / 2), size = androidx.compose.ui.geometry.Size(size.width - s, size.height - s), style = Stroke(s))
    }
}
