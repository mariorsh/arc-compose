package arc.compose.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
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
import arc.compose.theme.ArcControlHeight
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.LocalArcContentColor
import arc.compose.theme.boxShadow
import kotlinx.coroutines.launch
import kotlin.math.max

@Immutable
data class ArcSegment(val value: String, val label: String)

private val TrackPadding = 3.dp
private val Fade = 20.dp
private val ItemShape = RoundedCornerShape(ArcRadius.control - 4.dp)

private class Slot(val x: Float, val width: Float, val height: Float)

/**
 * Port of registry/components/segmented-control. Only the highlight travels (Motion `layoutId` on the morph spring);
 * labels never scale or change weight, their colour follows. Wider than its parent, the track scrolls inside itself
 * and fades only the edge that has more to show.
 */
@Composable
fun ArcSegmentedControl(
    options: List<ArcSegment>,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    accessory: (@Composable (ArcSegment) -> Unit)? = null,
) {
    val colors = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val rootShape = RoundedCornerShape(ArcRadius.control)
    val scroll = rememberScrollState()
    val slots = remember { mutableStateMapOf<String, Slot>() }
    var viewport by remember { mutableStateOf(0) }

    // The highlight's box. It snaps on first layout and springs between options after that, like a shared layout animation.
    val left = remember { Animatable(0f) }
    val width = remember { Animatable(0f) }
    var placed by remember { mutableStateOf(false) }
    val target = slots[value]
    LaunchedEffect(value, target?.x, target?.width, reduced) {
        val slot = target ?: return@LaunchedEffect
        if (!placed || reduced) {
            left.snapTo(slot.x); width.snapTo(slot.width); placed = true
        } else {
            launch { left.animateTo(slot.x, ArcMotion.Spring.morph.spec(.1f)) }
            launch { width.animateTo(slot.width, ArcMotion.Spring.morph.spec(.1f)) }
        }
    }

    // The selected option is always scrolled fully into view, with a little room so it clears the fade.
    val firstScroll = remember { booleanArrayOf(true) }
    LaunchedEffect(value, target != null, viewport) {
        val slot = target ?: return@LaunchedEffect
        if (viewport <= 0 || scroll.maxValue == 0) { firstScroll[0] = false; return@LaunchedEffect }
        val room = with(density) { Fade.toPx() }
        val pad = with(density) { TrackPadding.toPx() }
        val start = slot.x + pad - room
        val end = slot.x + pad + slot.width + room - viewport
        val current = scroll.value.toFloat()
        val next = if (current > start) start else if (current < end) end else current
        if (next != current) {
            val to = max(0f, next).toInt()
            if (firstScroll[0] || reduced) scroll.scrollTo(to) else scroll.animateScrollTo(to)
        }
        firstScroll[0] = false
    }

    val selectedIndex = max(0, options.indexOfFirst { it.value == value })
    fun move(key: Key): Boolean {
        val last = options.lastIndex
        val to = when (key) {
            Key.DirectionRight, Key.DirectionDown -> if (selectedIndex == last) 0 else selectedIndex + 1
            Key.DirectionLeft, Key.DirectionUp -> if (selectedIndex == 0) last else selectedIndex - 1
            Key.MoveHome -> 0
            Key.MoveEnd -> last
            else -> return false
        }
        onValueChange(options[to].value)
        return true
    }

    Box(
        modifier
            .border(1.dp, colors.border, rootShape)
            .background(colors.surfaceMuted, rootShape)
            .padding(1.dp),
    ) {
        Box(
            Modifier
                .clip(RoundedCornerShape(ArcRadius.control - 1.dp))
                .onSizeChanged { viewport = it.width }
                .edgeFade(scroll, with(density) { Fade.toPx() })
                .horizontalScroll(scroll),
        ) {
            Box(Modifier.padding(TrackPadding)) {
                if (placed && target != null) {
                    Box(
                        Modifier
                            .graphicsLayer { translationX = left.value }
                            .width(with(density) { width.value.toDp() })
                            .height(with(density) { target.height.toDp() })
                            .boxShadow(ArcTheme.shadows.resting, ItemShape)
                            .background(colors.surface, ItemShape)
                            .border(1.dp, colors.border, ItemShape),
                    )
                }
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    options.forEach { option ->
                        Segment(
                            option = option,
                            selected = option.value == value,
                            reduced = reduced,
                            accessory = accessory,
                            onClick = { onValueChange(option.value) },
                            onKey = ::move,
                            modifier = Modifier.onPlaced {
                                slots[option.value] = Slot(it.positionInParent().x, it.size.width.toFloat(), it.size.height.toFloat())
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Segment(
    option: ArcSegment,
    selected: Boolean,
    reduced: Boolean,
    accessory: (@Composable (ArcSegment) -> Unit)?,
    onClick: () -> Unit,
    onKey: (Key) -> Boolean,
    modifier: Modifier,
) {
    val colors = ArcTheme.colors
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val color by animateColorAsState(
        if (selected || hovered || pressed) colors.foreground else colors.textMuted,
        if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast),
    )
    Box(
        modifier
            .defaultMinSize(minHeight = ArcControlHeight.sm)
            .fillMaxHeight()
            .clip(ItemShape)
            .hoverable(source)
            .onPreviewKeyEvent { if (it.type == KeyEventType.KeyDown) onKey(it.key) else false }
            .clickable(source, indication = null, role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = if (narrowViewport()) 10.dp else 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ArcText(option.label, style = ArcTheme.fonts.control(ArcTextSize.sm, FontWeight.Medium), color = color, maxLines = 1)
            if (accessory != null) {
                androidx.compose.runtime.CompositionLocalProvider(LocalArcContentColor provides color) { accessory(option) }
            }
        }
    }
}

/** `mask-image: linear-gradient(to right, transparent, #000 start, #000 calc(100% − end), transparent)`. */
internal fun Modifier.edgeFade(scroll: ScrollState, fadePx: Float): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val start = if (scroll.value > 1) fadePx else 0f
            val end = if (scroll.maxValue - scroll.value > 1) fadePx else 0f
            if (start == 0f && end == 0f) return@drawWithContent
            val w = size.width
            val stops = buildList {
                if (start > 0f) add(0f to Color.Transparent)
                add(start / w to Color.Black)
                add((w - end) / w to Color.Black)
                if (end > 0f) add(1f to Color.Transparent)
            }.toTypedArray()
            drawRect(Brush.horizontalGradient(*stops, startX = 0f, endX = w), topLeft = Offset.Zero, size = size, blendMode = BlendMode.DstIn)
        }

/** `@media (max-width: 380px)`: narrow phones get 10dp of side padding instead of 12. */
@Composable
internal fun narrowViewport(): Boolean {
    val size = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
    return size.width > 0 && with(LocalDensity.current) { size.width.toDp() } <= 380.dp
}
