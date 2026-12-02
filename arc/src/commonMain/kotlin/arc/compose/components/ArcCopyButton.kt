package arc.compose.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import arc.compose.motion.ArcMotion
import arc.compose.motion.ArcSpring
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.PressSpec
import arc.compose.motion.frameDelay
import arc.compose.motion.presence
import arc.compose.motion.rememberPressScale
import arc.compose.motion.springWidth
import arc.compose.theme.ArcControlHeight
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import kotlinx.coroutines.launch

enum class ArcCopyState { Idle, Copied, Error }
enum class ArcCopyVariant { Outline, Plain }

private val Resize = ArcSpring.visual(.22f)
private val CheckPath = PathParser().parsePathString("M4 12l5 5L20 6").toPath()

/**
 * Port of registry/components/copy-button. Quick, quiet feedback: the old icon and word fade out fast while the new
 * ones fade in, the tick draws itself, and the button eases to the width of the current word on a spring with no
 * overshoot. [copy] writes the value and reports success; it defaults to the system clipboard.
 */
@Suppress("DEPRECATION")
@Composable
fun ArcCopyButton(
    value: String,
    modifier: Modifier = Modifier,
    label: String = "Copy",
    iconOnly: Boolean = false,
    variant: ArcCopyVariant = ArcCopyVariant.Outline,
    disabled: Boolean = false,
    copy: (suspend (String) -> Boolean)? = null,
    onCopied: () -> Unit = {},
) {
    val clipboard = LocalClipboardManager.current
    val write: suspend (String) -> Boolean = copy ?: { v -> runCatching { clipboard.setText(AnnotatedString(v)) }.isSuccess }
    var state by remember { mutableStateOf(ArcCopyState.Idle) }
    var generation by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(generation) {
        if (generation == 0) return@LaunchedEffect
        frameDelay(1900)
        state = ArcCopyState.Idle
    }
    ArcCopyButtonView(state, modifier, label, iconOnly, variant, disabled) {
        scope.launch {
            val ok = write(value)
            state = if (ok) ArcCopyState.Copied else ArcCopyState.Error
            generation++
            if (ok) onCopied()
        }
    }
}

/** The stateless face of [ArcCopyButton], for flows that own the copy state. */
@Composable
fun ArcCopyButtonView(
    state: ArcCopyState,
    modifier: Modifier = Modifier,
    label: String = "Copy",
    iconOnly: Boolean = false,
    variant: ArcCopyVariant = ArcCopyVariant.Outline,
    disabled: Boolean = false,
    onClick: () -> Unit,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val hover = hovered && !disabled
    val plain = variant == ArcCopyVariant.Plain
    val fast = if (reduced) snap<Color>() else ArcMotion.tween(ArcMotion.Duration.fast)
    val bg by animateColorAsState(if (hover) c.surfaceMuted else if (plain) c.surface.copy(alpha = 0f) else c.surface, fast)
    val border by animateColorAsState(if (plain) c.border.copy(alpha = 0f) else if (hover) c.borderStrong else c.border, fast)
    val fg by animateColorAsState(if (plain && !hover) c.textSecondary else c.foreground, fast)
    val press by rememberPressScale(source, PressSpec.css(if (iconOnly) .96f else .97f, ArcMotion.Duration.instant), enabled = !disabled)
    val shape = RoundedCornerShape(ArcRadius.control)
    val text = when (state) { ArcCopyState.Copied -> "Copied"; ArcCopyState.Error -> "Failed"; ArcCopyState.Idle -> label }
    val show = if (reduced) snap<Float>() else tween(160, easing = ArcMotion.Ease.standard)
    val hide = if (reduced) snap<Float>() else tween(100, easing = ArcMotion.Ease.standard)
    Row(
        modifier
            .graphicsLayer { scaleX = press; scaleY = press }
            .alpha(if (disabled) .5f else 1f)
            .defaultMinSize(minWidth = if (iconOnly) ArcControlHeight.sm else 0.dp, minHeight = ArcControlHeight.sm)
            .background(bg, shape)
            .border(1.dp, border, shape)
            .hoverable(source, enabled = !disabled)
            .clickable(source, indication = null, enabled = !disabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(horizontal = if (iconOnly) 0.dp else ArcSpace.s3 + 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ArcSpace.s2, Alignment.CenterHorizontally),
    ) {
        PopSwap(state, Modifier.size(16.dp), alignment = Alignment.Center) { s ->
            val m = presence(
                if (reduced) MotionFrame(alpha = 0f) else MotionFrame(alpha = 0f, scale = .85f), MotionFrame(alpha = 0f),
                MotionSpecs.all(show), MotionSpecs.all(hide),
            )
            Box(m.size(16.dp), contentAlignment = Alignment.Center) {
                when (s) {
                    ArcCopyState.Idle -> ArcIconView(ArcIcon.Copy, size = 16.dp, color = fg, strokeWidth = 1.75f)
                    ArcCopyState.Error -> ArcIconView(ArcIcon.CircleAlert, size = 16.dp, color = c.danger, strokeWidth = 1.75f)
                    ArcCopyState.Copied -> DrawnCheck(c.success, reduced)
                }
            }
        }
        if (!iconOnly) {
            val style = ArcTheme.fonts.control(ArcTextSize.sm, FontWeight.Medium)
            Box(Modifier.springWidth(if (reduced) snap() else Resize.spec(.5f)), contentAlignment = Alignment.Center) {
                PopSwap(text, alignment = Alignment.Center) { t ->
                    val m = presence(
                        if (reduced) MotionFrame(alpha = 0f) else MotionFrame(alpha = 0f, y = 2.dp), MotionFrame(alpha = 0f),
                        MotionSpecs.all(show), MotionSpecs.all(hide),
                    )
                    ArcText(t, m, style = style, color = fg, maxLines = 1)
                }
            }
        }
    }
}

/** The success tick draws itself in one short stroke. */
@Composable
private fun DrawnCheck(color: Color, reduced: Boolean) {
    val draw = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { draw.animateTo(1f, tween(220, 40, ArcMotion.Ease.standard)) }
    val measure = remember { PathMeasure().apply { setPath(CheckPath, false) } }
    Canvas(Modifier.size(16.dp)) {
        val part = Path(); measure.getSegment(0f, measure.length * draw.value, part, true)
        scale(size.width / 24f, size.width / 24f, pivot = Offset.Zero) { drawPath(part, color, style = Stroke(1.75f, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
    }
}
