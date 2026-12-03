package arc.compose.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import arc.compose.components.fields.ArcFieldMessage
import arc.compose.components.fields.WordExit
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.delayed
import arc.compose.motion.presence
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import kotlinx.coroutines.launch

/**
 * Port of registry/components/otp-input. Each digit rises into its slot and unblurs; a paste lands as a short left to right
 * wave. One focus ring glides between slots, and a new error nudges the row side to side once.
 */
@Composable
fun ArcOtpInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    length: Int = 6,
    description: String? = null,
    error: String? = null,
    disabled: Boolean = false,
    numeric: Boolean = true,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val values = List(length) { value.getOrNull(it)?.toString() ?: "" }
    val focusers = remember(length) { List(length) { FocusRequester() } }
    fun focusAt(i: Int) = focusers[i.coerceIn(0, length - 1)].requestFocus()
    fun sanitize(s: String) = if (numeric) s.filter { it.isDigit() } else s

    // A paste fills several slots in one update; those digits land as a short left to right wave.
    val fill = remember { arrayOf(value, false as Any) }
    if (fill[0] != value) {
        val prev = fill[0] as String
        fill[1] = (0 until length).count { (prev.getOrNull(it) ?: ' ') != (value.getOrNull(it) ?: ' ') } > 1
        fill[0] = value
    }
    val wave = fill[1] as Boolean

    var focused by remember { mutableIntStateOf(-1) }
    val ringX = remember { Animatable(0f) }
    val ringShown = remember { Animatable(0f) } // opacity
    val ringScale = remember { Animatable(.94f) }
    val slotPx = with(density) { (42.dp + 8.dp).toPx() }
    LaunchedEffect(focused) {
        if (focused >= 0) {
            val glide = ringShown.targetValue > 0f
            val x = focused * slotPx
            launch { if (glide && !reduced) ringX.animateTo(x, ArcMotion.Spring.snappy.spec()) else ringX.snapTo(x) }
            launch { if (reduced) ringShown.snapTo(1f) else ringShown.animateTo(1f, ArcMotion.tween(ArcMotion.Duration.fast)) }
            launch { if (reduced) ringScale.snapTo(1f) else ringScale.animateTo(1f, ArcMotion.Spring.snappy.spec()) }
        } else {
            launch { if (reduced) ringShown.snapTo(0f) else ringShown.animateTo(0f, ArcMotion.tween(ArcMotion.Duration.fast)) }
            launch { if (reduced) ringScale.snapTo(.94f) else ringScale.animateTo(.94f, ArcMotion.Spring.snappy.spec()) }
        }
    }

    // A new error nudges the row side to side once, so a rejected code reads as a response to the attempt.
    val shake = remember { Animatable(0f) }
    val lastError = remember { arrayOf(error) }
    LaunchedEffect(error) {
        if (error != null && error != lastError[0] && !reduced) {
            shake.snapTo(0f)
            shake.animateTo(0f, keyframes {
                durationMillis = 360
                0f at 0 using ArcMotion.Ease.standard; -6f at 72 using ArcMotion.Ease.standard; 5f at 144 using ArcMotion.Ease.standard
                -3f at 216 using ArcMotion.Ease.standard; 2f at 288 using ArcMotion.Ease.standard
            })
        }
        lastError[0] = error
    }

    val ringColor by animateColorAsState(if (error != null) c.danger else c.accentStrong, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    val glyphStyle = ArcTheme.fonts.body(ArcTextSize.lg).copy(fontFeatureSettings = "tnum", letterSpacing = androidx.compose.ui.unit.TextUnit.Unspecified)
    val em = with(density) { glyphStyle.fontSize.toDp() }

    Column(modifier) {
        ArcText(label, Modifier.padding(bottom = 8.dp), style = ArcTheme.fonts.body(ArcTextSize.sm, androidx.compose.ui.text.font.FontWeight.Medium).copy(letterSpacing = androidx.compose.ui.unit.TextUnit.Unspecified), color = c.foreground)
        Box(
            Modifier
                .graphicsLayer { translationX = shake.value * density.density }
                .drawWithContent {
                    drawContent()
                    // One ring for the whole row: it glides to the focused slot and morphs to danger with the error.
                    val a = ringShown.value
                    if (a > 0f) {
                        val w = 42.dp.toPx(); val h = size.height; val sw = 1.dp.toPx(); val s = ringScale.value
                        val cx = ringX.value + w / 2; val cy = h / 2
                        val rw = w * s; val rh = h * s
                        val r = ArcRadius.control.toPx() * s
                        drawRoundRect(ringColor.copy(alpha = ringColor.alpha * a), Offset(cx - rw / 2 + sw / 2 * s, cy - rh / 2 + sw / 2 * s), Size(rw - sw * s, rh - sw * s), CornerRadius(r - sw / 2 * s), style = Stroke(sw * s))
                    }
                },
        ) {
            Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                for (i in 0 until length) key(i) {
                    val ch = values[i]
                    val source = remember { MutableInteractionSource() }
                    val hovered by source.collectIsHoveredAsState()
                    val filled = ch.isNotEmpty()
                    val invalid = error != null
                    val fast = if (reduced) snap<Float>() else ArcMotion.tween(ArcMotion.Duration.fast)
                    val border by arc.compose.color.animateCssColorAsState(
                        when { invalid -> c.danger; filled -> c.accent; hovered && !disabled -> c.borderStrong; else -> c.border }, fast,
                    )
                    val bg by arc.compose.color.animateCssColorAsState(
                        when { disabled -> c.surfaceMuted; invalid -> arc.compose.color.lerpCss(c.surface, c.danger, .07f); filled -> c.accentSubtle; hovered -> c.surfaceMuted; else -> c.surface }, fast,
                    )
                    Box(
                        Modifier.size(42.dp, 48.dp).hoverable(source, !disabled),
                        contentAlignment = Alignment.Center,
                    ) {
                        // Only the field dims when disabled: Motion's inline opacity keeps the digit itself at full strength.
                        Box(Modifier.matchParentSize().alpha(if (disabled) .48f else 1f)
                            .background(bg, RoundedCornerShape(ArcRadius.control))
                            .border(1.dp, border, RoundedCornerShape(ArcRadius.control)))
                        // The field text is transparent; a copy of the digit rises into the slot and unblurs.
                        // Keyed by the character, like the web: a replaced digit leaves while the new one rises.
                        androidx.compose.animation.AnimatedContent(
                            ch,
                            transitionSpec = { EnterTransition.None togetherWith ExitTransition.None using null },
                            contentAlignment = Alignment.Center,
                        ) { g ->
                            if (g.isNotEmpty()) {
                                val d = if (wave) i * ArcMotion.Stagger.item else 0
                                val m = if (reduced) presence(
                                    MotionFrame(alpha = 0f), MotionFrame(alpha = 0f),
                                    MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant)), MotionSpecs.Instant,
                                ) else presence(
                                    MotionFrame(alpha = 0f, y = em * .35f, blur = ArcMotion.Blur.soft.dp),
                                    MotionFrame(alpha = 0f, scale = .9f, blur = ArcMotion.Blur.subtle.dp),
                                    MotionSpecs.all(delayed(d, ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter))),
                                    MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant, ArcMotion.Ease.standard)),
                                )
                                ArcText(g, m, style = glyphStyle, color = c.foreground, maxLines = 1)
                            } else Box(Modifier)
                        }
                        var tf by remember { mutableStateOf(TextFieldValue(ch, TextRange(ch.length))) }
                        if (tf.text != ch) tf = TextFieldValue(ch, TextRange(ch.length))
                        BasicTextField(
                            value = tf,
                            onValueChange = { next ->
                                val raw = sanitize(next.text)
                                fun setAt(v: String) {
                                    onValueChange(values.toMutableList().also { it[i] = v }.joinToString(""))
                                    if (v.isNotEmpty() && i < length - 1) focusAt(i + 1)
                                }
                                when {
                                    raw.isEmpty() -> if (next.text.isEmpty()) setAt("")
                                    raw.length == 1 -> setAt(raw)
                                    // Typing into a filled slot replaces its digit.
                                    raw.length == 2 && ch.isNotEmpty() && (raw.startsWith(ch) || raw.endsWith(ch)) -> setAt(if (raw.startsWith(ch)) raw.substring(1) else raw.substring(0, 1))
                                    else -> {
                                        val list = values.toMutableList()
                                        raw.take(length - i).forEachIndexed { o, chx -> list[i + o] = chx.toString() }
                                        onValueChange(list.joinToString(""))
                                        focusAt(minOf(i + raw.length, length - 1))
                                    }
                                }
                            },
                            modifier = Modifier.matchParentSize().padding(horizontal = 1.dp)
                                .focusRequester(focusers[i])
                                .onFocusChanged { if (it.isFocused) focused = i else if (focused == i) focused = -1 }
                                .semantics { contentDescription = "$label, digit ${i + 1} of $length" }
                                .onPreviewKeyEvent { e ->
                                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                    when (e.key) {
                                        Key.DirectionLeft -> { focusAt(i - 1); true }
                                        Key.DirectionRight -> { focusAt(i + 1); true }
                                        Key.Backspace -> if (ch.isEmpty() && i > 0) {
                                            onValueChange(values.toMutableList().also { it[i - 1] = "" }.joinToString("")); focusAt(i - 1); true
                                        } else false
                                        Key.Delete -> if (ch.isNotEmpty()) { onValueChange(values.toMutableList().also { it[i] = "" }.joinToString("")); true } else false
                                        else -> false
                                    }
                                },
                            enabled = !disabled,
                            textStyle = glyphStyle.copy(color = Color.Transparent, textAlign = TextAlign.Center),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.NumberPassword else KeyboardType.Text),
                            cursorBrush = SolidColor(c.accent),
                            decorationBox = { inner -> Box(contentAlignment = Alignment.Center) { inner() } },
                        )
                    }
                }
            }
        }
        ArcFieldMessage(description, c.textMuted, WordExit(ArcMotion.Duration.instant, ArcMotion.Ease.standard))
        ArcFieldMessage(error, c.danger, WordExit(ArcMotion.Duration.instant, ArcMotion.Ease.standard), alert = true)
    }
}
