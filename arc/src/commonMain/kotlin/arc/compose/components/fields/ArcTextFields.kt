package arc.compose.components.fields

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.motionFrame
import arc.compose.motion.presence
import arc.compose.theme.ArcColors
import arc.compose.theme.ArcControlHeight
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import kotlinx.coroutines.launch

private val FieldShape = RoundedCornerShape(ArcRadius.control)

/** Border colour of a field shell: focus and hover darken it, an error turns it danger; it never changes size. */
@Composable
private fun shellBorder(colors: ArcColors, focused: Boolean, hovered: Boolean, invalid: Boolean, enabled: Boolean): Color {
    val target = when {
        invalid -> colors.danger
        focused -> colors.foreground
        hovered && enabled -> colors.foreground
        else -> colors.borderStrong
    }
    return animateColorAsState(target, if (ArcTheme.reducedMotion) snap() else ArcMotion.tween(ArcMotion.Duration.fast)).value
}

@Composable
private fun FieldText(
    value: String,
    onValueChange: (String) -> Unit,
    style: TextStyle,
    placeholder: String?,
    enabled: Boolean,
    source: MutableInteractionSource,
    modifier: Modifier,
    singleLine: Boolean = true,
    visual: VisualTransformation = VisualTransformation.None,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    focusRequester: FocusRequester? = null,
    alignTop: Boolean = false,
) {
    val colors = ArcTheme.colors
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
        enabled = enabled,
        textStyle = style.copy(color = colors.foreground),
        singleLine = singleLine,
        visualTransformation = visual,
        keyboardOptions = keyboard,
        interactionSource = source,
        cursorBrush = SolidColor(colors.foreground),
        decorationBox = { inner ->
            Box(contentAlignment = if (alignTop) Alignment.TopStart else Alignment.CenterStart) {
                if (value.isEmpty() && placeholder != null) ArcText(placeholder, style = style, color = colors.textMuted, maxLines = if (singleLine) 1 else Int.MAX_VALUE)
                inner()
            }
        },
    )
}

/** Port of registry/components/input. */
@Composable
fun ArcInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    description: String? = null,
    error: String? = null,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    val colors = ArcTheme.colors
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val hovered by source.collectIsHoveredAsState()
    val border = shellBorder(colors, focused, hovered, error != null, enabled)
    val background by animateColorAsState(if (enabled) colors.surface else colors.surfaceMuted, ArcMotion.tween(ArcMotion.Duration.fast))
    Column(modifier) {
        ArcFieldLabel(label, Modifier.padding(bottom = ArcSpace.s2), colors.foreground)
        Box(
            Modifier.fillMaxWidth().alpha(if (enabled) 1f else .5f).defaultMinSize(minHeight = ArcControlHeight.md)
                .background(background, FieldShape).border(1.dp, border, FieldShape).hoverable(source, enabled)
                .padding(horizontal = ArcSpace.s3 + 1.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            FieldText(
                value, onValueChange, ArcTheme.fonts.body(ArcTextSize.sm), placeholder, enabled, source,
                Modifier.fillMaxWidth().semantics { contentDescription = label; if (error != null) error(error) }, keyboard = keyboardOptions,
            )
        }
        ArcFieldMessage(description, colors.textMuted, WordExit(ArcMotion.Duration.exit, ArcMotion.Ease.standard))
        ArcFieldMessage(error, colors.danger, WordExit(ArcMotion.Duration.exit, ArcMotion.Ease.standard), alert = true)
    }
}

/** Port of registry/components/textarea. */
@Composable
fun ArcTextarea(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    description: String? = null,
    error: String? = null,
    enabled: Boolean = true,
    minHeight: Dp = 110.dp,
) {
    val colors = ArcTheme.colors
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val hovered by source.collectIsHoveredAsState()
    val border = shellBorder(colors, focused, hovered, error != null, enabled)
    Column(modifier) {
        ArcFieldLabel(label, Modifier.padding(bottom = ArcSpace.s2))
        Box(
            Modifier.fillMaxWidth().alpha(if (enabled) 1f else .6f).defaultMinSize(minHeight = minHeight)
                .background(if (enabled) colors.surface else colors.surfaceMuted, FieldShape).border(1.dp, border, FieldShape)
                .hoverable(source, enabled).padding(ArcSpace.s3 + 1.dp),
        ) {
            FieldText(
                value, onValueChange, ArcTheme.fonts.body(ArcTextSize.sm).untracked(), placeholder, enabled, source,
                Modifier.fillMaxWidth().semantics { contentDescription = label; if (error != null) error(error) },
                singleLine = false, alignTop = true,
            )
        }
        ArcFieldMessage(description, colors.textMuted, WordExit(ArcMotion.Duration.fast, ArcMotion.Ease.standard))
        ArcFieldMessage(error, colors.danger, WordExit(ArcMotion.Duration.fast, ArcMotion.Ease.standard), alert = true)
    }
}

/** Port of registry/components/search-field: the glass wakes up with the field, and the clear button has a reserved slot. */
@Composable
fun ArcSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    clearLabel: String = "Clear search",
) {
    val colors = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shellSource = remember { MutableInteractionSource() }
    val hovered by shellSource.collectIsHoveredAsState()
    val focus = remember { FocusRequester() }
    val border by animateColorAsState(if (focused || hovered) colors.foreground else colors.borderStrong, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    val glass by animateColorAsState(if (focused || value.isNotEmpty()) colors.foreground else colors.textMuted, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ArcSpace.s2)) {
        ArcFieldLabel(label)
        Row(
            Modifier.fillMaxWidth().defaultMinSize(minHeight = ArcControlHeight.md).background(colors.surface, FieldShape)
                .border(1.dp, border, FieldShape).hoverable(shellSource).padding(horizontal = ArcSpace.s3 + 1.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ArcSpace.s2),
        ) {
            ArcIconView(ArcIcon.Search, size = 18.dp, color = glass)
            FieldText(
                value, onValueChange, ArcTheme.fonts.body(ArcTextSize.sm), placeholder, true, source,
                // The input keeps the browser's own `padding: 1px 2px` (the search stylesheet never resets it).
                Modifier.weight(1f).padding(horizontal = 2.dp, vertical = 1.dp).semantics { contentDescription = label }, focusRequester = focus,
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Text),
            )
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                androidx.compose.animation.AnimatedVisibility(value.isNotEmpty(), enter = EnterTransition.None, exit = ExitTransition.None) {
                    val m = if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(tween(ArcMotion.Duration.instant)), MotionSpecs.Instant)
                    else presence(
                        MotionFrame(alpha = 0f, scale = .8f, blur = ArcMotion.Blur.subtle.dp),
                        MotionFrame(alpha = 0f, scale = .8f, blur = ArcMotion.Blur.subtle.dp),
                        MotionSpecs(tween(ArcMotion.Duration.fast), ArcMotion.Spring.snappy.spec(), tween(ArcMotion.Duration.fast)),
                        MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)),
                    )
                    GhostIconButton(ArcIcon.X, 24.dp, 16.dp, clearLabel, pressedScale = .96f, modifier = m) { onValueChange(""); focus.requestFocus() }
                }
            }
        }
    }
}

/**
 * The small round icon buttons inside field shells: muted, with a surface-muted hover, and a press that scales down.
 * Release uses Motion's tap spring (snappy), or the CSS `--ease-spring` curve where the original is plain CSS.
 */
@Composable
internal fun GhostIconButton(
    icon: ArcIcon?, size: Dp, iconSize: Dp, description: String, pressedScale: Float, modifier: Modifier = Modifier,
    selected: Boolean = false, cssRelease: Boolean = false, pill: Boolean = false, strokeWidth: Float = 2f,
    bordered: Boolean = false, restBackground: Color? = null, restColor: Color? = null,
    content: (@Composable (Color) -> Unit)? = null, onClick: () -> Unit,
) {
    val colors = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val bg by animateColorAsState(if (hovered) colors.surfaceMuted else restBackground ?: colors.surfaceMuted.copy(alpha = 0f), if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    val fg by animateColorAsState(if (hovered || selected) colors.foreground else restColor ?: colors.textMuted, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    val scale = remember { Animatable(1f) }
    LaunchedEffect(source, reduced) {
        source.interactions.collect {
            if (reduced) return@collect
            when (it) {
                is PressInteraction.Press -> launch { scale.animateTo(pressedScale, ArcMotion.tween(if (cssRelease) 100 else ArcMotion.Duration.instant)) }
                is PressInteraction.Release, is PressInteraction.Cancel -> launch {
                    scale.animateTo(1f, if (cssRelease) tween(ArcMotion.Duration.spring, easing = ArcMotion.Ease.spring) else ArcMotion.Spring.snappy.spec())
                }
            }
        }
    }
    Box(
        modifier.size(size).graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .background(bg, if (pill) ArcRadius.pill else RoundedCornerShape(ArcRadius.control))
            .then(if (bordered) Modifier.border(1.dp, colors.border, if (pill) ArcRadius.pill else RoundedCornerShape(ArcRadius.control)) else Modifier)
            .hoverable(source)
            .clickable(source, indication = null, role = Role.Button, onClick = onClick).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { if (content != null) content(fg) else if (icon != null) ArcIconView(icon, size = iconSize, color = fg, strokeWidth = strokeWidth) }
}

/** Port of registry/components/password-field: one eye that a slash draws across, and the value resolves on each toggle. */
@Composable
fun ArcPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    description: String? = null,
    invalid: Boolean = false,
    showPasswordLabel: String = "Show password",
    hidePasswordLabel: String = "Hide password",
) {
    val colors = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shellSource = remember { MutableInteractionSource() }
    val hovered by shellSource.collectIsHoveredAsState()
    var visible by remember { mutableStateOf(false) }
    var toggles by remember { mutableStateOf(0) }
    val border = shellBorder(colors, focused, hovered, invalid, true)

    // Switching between dots and characters resolves in place: opacity .35 and blur 2px back to clear, never on mount.
    val resolve = remember { Animatable(1f) }
    // The frame that swaps dots for characters already starts blurred, before the animation's first tick.
    var started by remember { mutableStateOf(0) }
    LaunchedEffect(toggles) {
        if (toggles == 0 || reduced) { started = toggles; return@LaunchedEffect }
        resolve.snapTo(0f)
        started = toggles
        resolve.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter))
    }
    val shown = if (toggles != started) 0f else resolve.value
    Column(modifier) {
        ArcFieldLabel(label, Modifier.padding(bottom = ArcSpace.s2))
        Row(
            Modifier.fillMaxWidth().defaultMinSize(minHeight = ArcControlHeight.md).background(colors.surface, FieldShape)
                .border(1.dp, border, FieldShape).hoverable(shellSource)
                .padding(start = ArcSpace.s3 + 1.dp, end = (ArcControlHeight.md - 2.dp - 30.dp) / 2 + 1.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FieldText(
                value, onValueChange, ArcTheme.fonts.body(ArcTextSize.sm).untracked(), placeholder, true, source,
                // The input keeps the browser's own `padding: 1px 2px` (the password stylesheet never resets it).
                Modifier.weight(1f).padding(horizontal = 2.dp, vertical = 1.dp).motionFrame({ MotionFrame(alpha = .35f + .65f * shown, blur = (2f * (1f - shown)).dp) })
                    .semantics { contentDescription = label },
                visual = if (visible) VisualTransformation.None else PasswordVisualTransformation('•'),
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Password),
            )
            GhostIconButton(null, 30.dp, 18.dp, if (visible) hidePasswordLabel else showPasswordLabel, .96f, selected = visible, cssRelease = true,
                content = { tint -> EyeMorph(visible, tint) }) { visible = !visible; toggles++ }
        }
        ArcFieldMessage(description, colors.textMuted, WordExit(ArcMotion.Duration.exit, ArcMotion.Ease.exit))
    }
}

private val EyeOutline = PathParser().parsePathString("M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0").toPath()
private val EyePupil = PathParser().parsePathString("M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0").toPath()
private val Slash = Path().apply { moveTo(2f, 2f); lineTo(22f, 22f) }

/** The eye, with a slash that draws across and cuts the outline beneath it (an SVG mask in the original). */
@Composable
private fun EyeMorph(slashed: Boolean, color: Color) {
    val reduced = ArcTheme.reducedMotion
    val length by animateFloatAsState(if (slashed) 1f else 0f, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.standard))
    val opacity by animateFloatAsState(if (slashed) 1f else 0f, if (reduced) snap() else tween(ArcMotion.Duration.instant))
    val measure = remember { PathMeasure().apply { setPath(Slash, false) } }
    Canvas(Modifier.size(18.dp).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        val s = size.minDimension / 24f
        scale(s, s, pivot = Offset.Zero) {
            val thin = Stroke(1.75f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawPath(EyeOutline, color, style = thin)
            drawPath(EyePupil, color, style = thin)
            if (length > 0f && opacity > 0f) {
                val part = Path()
                measure.getSegment(0f, measure.length * length, part, true)
                // Butt-capped like the SVG mask's stroke, which takes the default linecap.
                drawPath(part, Color.Black, alpha = opacity, style = Stroke(5f), blendMode = BlendMode.DstOut)
                drawPath(part, color, alpha = opacity, style = thin)
            }
        }
    }
}
