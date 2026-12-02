package arc.compose.overlay

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.dialog
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import arc.compose.color.oklch
import arc.compose.components.fields.GhostIconButton
import arc.compose.motion.ArcMotion
import arc.compose.motion.ArcSpring
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val EXTENSION = 160f
private const val CLOSED_GAP = 40f
private const val PROJECTION = .2f
private const val FLICK = 320f
private const val STRETCH = 120f
private const val LOW_DIM = .78f
private fun rubber(distance: Float) = (1f - 1f / (distance * .55f / STRETCH + 1f)) * STRETCH

/**
 * Port of registry/components/bottom-sheet. The sheet rests at [detents] (fractions of the window height) and moves on
 * the smooth spring; the dim follows its position. A drag down follows the finger, a drag up past the tallest detent
 * resists like a rubber band; a release coasts 0.2s of its velocity to pick the nearest detent, and a flick faster than
 * 320dp/s always moves at least one detent (down from the smallest closes it, on a shorter 0.3s spring).
 */
@Composable
fun ArcBottomSheet(
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    detents: List<Float> = listOf(.45f, .92f),
    initialDetent: Int = 0,
    onDetentChange: ((Int) -> Unit)? = null,
    closeLabel: String = "Close",
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val scope = rememberCoroutineScope()
    val stops = detents.sorted()
    val top = stops.lastIndex
    val y = remember { Animatable(Float.NaN) }   // px offset from the tallest detent
    var full by remember { mutableStateOf(0f) }
    var detent by remember { mutableIntStateOf(initialDetent.coerceIn(0, top)) }
    var mounted by remember { mutableStateOf(open) }
    var dragging by remember { mutableStateOf(false) }
    val px = LocalDensity.current.density
    // Offsets are px from the tallest detent; the constants are CSS px, so they scale with density.
    fun offset(stop: Int?) = if (stop == null) full + CLOSED_GAP * px else full * (1f - stops[stop] / stops[top])
    LaunchedEffect(open, reduced) {
        if (open) {
            mounted = true
            while (full == 0f) androidx.compose.runtime.withFrameMillis { }
            if (y.value.isNaN()) y.snapTo(offset(null))
            detent = initialDetent.coerceIn(0, top)
            if (reduced) y.snapTo(offset(detent)) else y.animateTo(offset(detent), ArcMotion.Spring.smooth.spec())
        } else if (mounted) {
            if (!reduced && !y.value.isNaN()) y.animateTo(offset(null), ArcSpring.visual(.3f).spec(), initialVelocity = y.velocity)
            mounted = false
            y.snapTo(Float.NaN)
        }
    }
    if (!mounted) return
    Portal(z = 50f) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val viewport = with(density) { maxHeight.toPx() }
            full = viewport * stops[top]
            // The backdrop is a function of where the sheet is, so it darkens and clears with a drag.
            val dim = run {
                val oy = if (y.value.isNaN()) offset(null) else y.value
                if (full == 0f) 0f else {
                    val low = offset(0); val closed = full + CLOSED_GAP * px
                    (if (oy <= low) 1f - (1f - LOW_DIM) * (if (low > 0f) oy / low else 0f) else LOW_DIM * (1f - (oy - low) / (closed - low))).coerceIn(0f, 1f)
                }
            }
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = dim }.background(if (c.isDark) oklch(0f, 0f, 0f, .52f) else oklch(.16f, 0f, 0f, .34f))
                .pointerInput(Unit) { detectTapGestures { if (open) onOpenChange(false) } })
            val shape = RoundedCornerShape(topStart = ArcRadius.surface, topEnd = ArcRadius.surface)
            val narrow = maxWidth <= 640.dp
            val padX = if (narrow) ArcSpace.s4 else ArcSpace.s5
            Column(
                modifier.align(Alignment.BottomCenter).width(minOf(maxWidth, 576.dp))
                    // As tall as the tallest detent plus a hidden extension below the fold (bottom: -160px), moved by y.
                    .layout { m, cs ->
                        // Taller than the window is fine: CSS lets the sheet run past the fold; keep its bottom on the window's.
                        val h = (full + EXTENSION.dp.toPx()).toInt()
                        val p = m.measure(cs.copy(minHeight = h, maxHeight = h))
                        val reported = minOf(h, cs.maxHeight)
                        layout(p.width, reported) { p.place(0, reported - h) }
                    }
                    .graphicsLayer { translationY = EXTENSION.dp.toPx() + (if (y.value.isNaN()) offset(null) else y.value) }
                    .semantics { dialog(); paneTitle = title }
                    .boxShadow(ArcTheme.shadows.floating, shape).background(c.surfaceRaised, shape).border(1.dp, c.border, shape)
                    .pointerInput(Unit) { detectTapGestures { } },
            ) {
                // The whole header is the handle.
                val samples = remember { mutableStateListOf<Pair<Long, Float>>() }
                var from by remember { mutableIntStateOf(detent) }
                var origin by remember { mutableStateOf(0f) }
                var raw by remember { mutableStateOf(0f) }
                Column(
                    Modifier.fillMaxWidth().pointerInput(stops) {
                        detectVerticalDragGestures(
                            onDragStart = { dragging = true; samples.clear(); from = detent; origin = y.value; raw = origin; scope.launch { y.stop() } },
                            onVerticalDrag = { change, amount ->
                                raw += amount
                                // Down follows the finger 1:1; up past the tallest detent resists.
                                scope.launch { y.snapTo(if (raw < 0f) -rubber(-raw / density.density) * density.density else raw) }
                                samples.add(change.uptimeMillis to change.position.y + raw); if (samples.size > 12) samples.removeAt(0)
                            },
                            onDragEnd = {
                                dragging = false
                                val now = samples.lastOrNull()?.first ?: 0L
                                val recent = samples.filter { now - it.first <= 80 }
                                val v = if (recent.size < 2 || y.value < 0f) 0f else (recent.last().second - recent.first().second) / ((recent.last().first - recent.first().first).coerceAtLeast(1) / 1000f)
                                val projected = y.value + v * PROJECTION
                                val candidates: List<Int?> = stops.indices.toList() + null
                                var target = candidates.minBy { abs(offset(it) - projected) }
                                if (abs(v) > FLICK * density.density && target == from) target = if (v < 0) minOf(from + 1, top) else if (from == 0) null else from - 1
                                if (target == null) { onOpenChange(false); return@detectVerticalDragGestures }
                                if (target != detent) { detent = target; onDetentChange?.invoke(target) }
                                scope.launch { y.animateTo(offset(target), ArcMotion.Spring.smooth.spec(), initialVelocity = v) }
                            },
                        )
                    }.padding(start = padX + 1.dp, end = padX + 1.dp, top = ArcSpace.s2 + 1.dp, bottom = ArcSpace.s4),
                ) {
                    val bar by animateColorAsState(if (dragging) c.textMuted else c.borderStrong, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
                    Box(Modifier.align(Alignment.CenterHorizontally).padding(bottom = ArcSpace.s1).size(56.dp, 20.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(36.dp, 5.dp).background(bar, CircleShape))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ArcSpace.s4), verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            ArcText(title, style = ArcTheme.fonts.body(ArcTextSize.lg, FontWeight.Medium), color = c.foreground)
                            if (description != null) ArcText(description, Modifier.padding(top = 2.dp), style = ArcTheme.fonts.body(ArcTextSize.sm), color = c.textSecondary)
                        }
                        Box(Modifier.padding(top = 0.dp).graphicsLayer { translationY = -2.dp.toPx() }) {
                            GhostIconButton(ArcIcon.X, 32.dp, 16.dp, closeLabel, 1f, pill = true, bordered = true, restBackground = c.surfaceMuted, restColor = c.textSecondary) { onOpenChange(false) }
                        }
                    }
                }
                val expanded = detent == top && !dragging
                Column(
                    Modifier.weight(1f).then(if (expanded) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                        .padding(start = padX + 1.dp, end = padX + 1.dp, top = ArcSpace.s1, bottom = ArcSpace.s6 + EXTENSION.dp),
                    content = content,
                )
            }
        }
    }
}
