package arc.compose.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import arc.compose.color.animateCssColorAsState
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.SpringValue
import arc.compose.motion.cssBlurRadiusPx
import arc.compose.motion.delayed
import arc.compose.motion.presence
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/* ================================================================================================
 * Scoring
 * ============================================================================================== */

class ArcPasswordRule(
    val id: String,
    val label: String,
    val test: (String) -> Boolean,
    /** Characters still missing, shown as a rolling count beside the rule while it is unmet. */
    val remaining: ((String) -> Int)? = null,
)

data class ArcPasswordStrengthResult(val level: Int, val label: String, val met: List<String>, /** Shorter than the short length: the meter holds at its first step. */ val short: Boolean = false)

/** The strength words, one per meter step. */
data class ArcPasswordStrengthLevels(val tooShort: String = "Too short", val weak: String = "Weak", val fair: String = "Fair", val good: String = "Good", val strong: String = "Strong")

/** Every user-facing string, with English defaults. */
data class ArcPasswordStrengthMessages(
    val levels: ArcPasswordStrengthLevels = ArcPasswordStrengthLevels(),
    val showPassword: String = "Show password",
    val meterLabel: String = "Password strength",
    val rulesLabel: String = "Password requirements",
    val remainingPrefix: String = "",
    val remainingSuffix: String = "more",
)

/** Counts code points, so an emoji counts once. */
fun countCodePoints(password: String): Int {
    var n = 0; var i = 0
    while (i < password.length) { i += if (password[i].isHighSurrogate() && i + 1 < password.length && password[i + 1].isLowSurrogate()) 2 else 1; n++ }
    return n
}

/** The built-in rules (length, mixed case, number, symbol) with your own minimum length and labels. */
fun createPasswordRules(
    minLength: Int = 12,
    lengthLabel: (Int) -> String = { "At least $it characters" },
    caseLabel: String = "Upper and lowercase letters",
    numberLabel: String = "At least one number",
    symbolLabel: String = "At least one symbol",
    countCharacters: (String) -> Int = ::countCodePoints,
): List<ArcPasswordRule> = listOf(
    ArcPasswordRule("length", lengthLabel(minLength), { countCharacters(it) >= minLength }, { max(0, minLength - countCharacters(it)) }),
    ArcPasswordRule("case", caseLabel, { p -> p.any { it.isLowerCase() } && p.any { it.isUpperCase() } }),
    ArcPasswordRule("number", numberLabel, { p -> p.any { it.isDigit() } }),
    ArcPasswordRule("symbol", symbolLabel, { p -> p.any { !it.isLetterOrDigit() && !it.isWhitespace() } }),
)

val ArcDefaultPasswordRules: List<ArcPasswordRule> = createPasswordRules()

/** Scores a password on the device: one step per share of rules met, capped at the first step while it is shorter than [shortLength]. */
fun estimateStrength(
    password: String,
    rules: List<ArcPasswordRule> = ArcDefaultPasswordRules,
    shortLength: Int = 8,
    levels: ArcPasswordStrengthLevels = ArcPasswordStrengthLevels(),
    countCharacters: (String) -> Int = ::countCodePoints,
): ArcPasswordStrengthResult {
    if (password.isEmpty()) return ArcPasswordStrengthResult(0, "", emptyList())
    val met = rules.filter { it.test(password) }.map { it.id }
    if (countCharacters(password) < shortLength) return ArcPasswordStrengthResult(1, levels.tooShort, met, short = true)
    // Math.round: halves round up.
    val level = kotlin.math.floor(met.size.toDouble() / max(rules.size, 1) * 4 + .5).toInt().coerceIn(1, 4)
    return ArcPasswordStrengthResult(level, listOf(levels.weak, levels.fair, levels.good, levels.strong)[level - 1], met)
}

/* ================================================================================================
 * PasswordStrength
 * ============================================================================================== */

private val MIO = ArcMotion.Ease.motionEaseInOut
private data class PwTrack(val rank: Float, val level: Int, val previousLevel: Int, val direction: Int, val metKey: String, val previousMet: String)

/** The word rises when strength improves and drops when it falls. */
@Composable
private fun androidx.compose.animation.AnimatedVisibilityScope.rise(direction: Int, em: Float, reduced: Boolean): Modifier =
    if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast, MIO)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant, MIO)))
    else presence(
        MotionFrame(alpha = 0f, y = (em * .3f * direction).dp, blur = ArcMotion.Blur.soft.dp),
        MotionFrame(alpha = 0f, y = (em * -.3f * direction).dp, blur = ArcMotion.Blur.subtle.dp),
        MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)),
        MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.standard)),
    )

/**
 * A new password field that shows how strong the password is while it is typed: four segments fill and change tone, each rule
 * checks off with a drawn tick, and the strength word morphs in place. Scoring happens on the device.
 */
@Composable
fun ArcPasswordStrength(
    label: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    defaultValue: String = "",
    onValueChange: (String, ArcPasswordStrengthResult) -> Unit = { _, _ -> },
    rules: List<ArcPasswordRule> = ArcDefaultPasswordRules,
    /** Error copy tied to the field. The field shakes once each time a new error appears. */
    error: String? = null,
    revealed: Boolean? = null,
    onRevealedChange: (Boolean) -> Unit = {},
    messages: ArcPasswordStrengthMessages = ArcPasswordStrengthMessages(),
    shortLength: Int = 8,
    countCharacters: (String) -> Int = ::countCodePoints,
    placeholder: String = "",
) {
    val c = ArcTheme.colors
    val fonts = ArcTheme.fonts
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var internal by remember { mutableStateOf(defaultValue) }
    val text = value ?: internal
    var revealedInternal by remember { mutableStateOf(false) }
    val shown = revealed ?: revealedInternal
    val strength = estimateStrength(text, rules, shortLength, messages.levels, countCharacters)
    val met = strength.met.toSet()

    // The previous level and rule states tell which way the word moves and which segments and ticks join a staggered wave.
    val rank = if (strength.short) .5f else strength.level.toFloat()
    val metKey = strength.met.joinToString(" ")
    var track by remember { mutableStateOf(PwTrack(rank, strength.level, strength.level, 1, metKey, metKey)) }
    if (track.rank != rank || track.metKey != metKey) {
        val t = track
        track = PwTrack(rank, strength.level, if (t.rank != rank) t.level else t.previousLevel, if (t.rank == rank) t.direction else if (rank > t.rank) 1 else -1, metKey, if (t.metKey != metKey) t.metKey else t.previousMet)
    }
    val previousMet = track.previousMet.split(" ").filter { it.isNotEmpty() }.toSet()
    val changed = rules.filter { (it.id in met) != (it.id in previousMet) }.map { it.id }

    // Only a change after mount resolves the text.
    val firstShown = remember { shown }
    var revealGen by remember { mutableStateOf(0) }
    val lastShown = remember { booleanArrayOf(shown) }
    if (lastShown[0] != shown) { lastShown[0] = shown; revealGen++ }
    // Set back in the same composition the text swaps in, so the first frame of the new text is already faded and blurred.
    val resolve = remember { androidx.compose.runtime.mutableFloatStateOf(1f) }
    val resolvedGen = remember { intArrayOf(0) }
    if (resolvedGen[0] != revealGen) { resolvedGen[0] = revealGen; if (!reduced) resolve.floatValue = 0f }
    LaunchedEffect(revealGen) {
        if (revealGen > 0 && !reduced) androidx.compose.animation.core.animate(0f, 1f, animationSpec = ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)) { v, _ -> resolve.floatValue = v }
    }

    // A spring released with sideways velocity rings out on its own, the way a refused field shakes on a phone.
    val shake = remember { SpringValue(0f) }
    val lastError = remember { arrayOf(error) }
    LaunchedEffect(error) {
        val previous = lastError[0]
        lastError[0] = error
        if (error == null || error == previous || reduced) return@LaunchedEffect
        shake.animateTo(scope, 0f, spring(dampingRatio = 57f / (2f * kotlin.math.sqrt(900f)), stiffness = 900f, visibilityThreshold = .1f), initialVelocity = -240f)
    }

    val tone = when (strength.level) { 1 -> c.danger; 2 -> c.warning; 3, 4 -> c.success; else -> c.borderStrong }
    val toneColor by animateCssColorAsState(tone, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.standard))

    val shellSrc = remember { MutableInteractionSource() }
    val hovered by shellSrc.collectIsHoveredAsState()
    val fieldSrc = remember { MutableInteractionSource() }
    val fieldFocused by fieldSrc.collectIsFocusedAsState()
    val buttonSrc = remember { MutableInteractionSource() }
    val buttonFocused by buttonSrc.collectIsFocusedAsState()
    val focused = fieldFocused || buttonFocused
    val fast: AnimationSpec<Float> = if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast)
    val border by animateCssColorAsState(
        when { error != null -> c.danger; focused -> c.foreground; hovered -> c.textMuted; else -> c.borderStrong }, fast,
    )

    Column(modifier.semantics { contentDescription = label }) {
        ArcText(label, style = fonts.body(ArcTextSize.sm, FontWeight.Medium))
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp)
                .graphicsLayer { translationX = shake.value * density.density }
                .hoverable(shellSrc)
                .drawBehind {
                    val r = 18.dp.toPx(); val bw = 1.dp.toPx()
                    drawRoundRect(c.surface, cornerRadius = CornerRadius(r))
                    drawRoundRect(border, Offset(bw / 2, bw / 2), Size(size.width - bw, size.height - bw), CornerRadius(r - bw / 2), style = Stroke(bw))
                }
                .padding(start = 17.dp, end = 6.dp, top = 1.dp, bottom = 1.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val style = fonts.body(ArcTextSize.sm).copy(color = c.foreground)
            CompositionLocalProvider(LocalTextSelectionColors provides TextSelectionColors(c.accent, c.accent.copy(alpha = .25f))) {
                BasicTextField(
                    text,
                    { next -> if (value == null) internal = next; onValueChange(next, estimateStrength(next, rules, shortLength, messages.levels, countCharacters)) },
                    Modifier.weight(1f).height(42.dp)
                        .graphicsLayer {
                            // Dots and characters resolve into each other: from .35 and a 2px blur.
                            val p = resolve.floatValue
                            alpha = .35f + .65f * p
                            val r = cssBlurRadiusPx((2f * (1f - p)).dp)
                            renderEffect = if (r > .01f) BlurEffect(r, r, TileMode.Decal) else null
                        },
                    textStyle = style, singleLine = true, cursorBrush = SolidColor(c.foreground), interactionSource = fieldSrc,
                    visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation('•'),
                    keyboardOptions = KeyboardOptions(keyboardType = if (shown) KeyboardType.Text else KeyboardType.Password, autoCorrectEnabled = false),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (text.isEmpty() && placeholder.isNotEmpty()) ArcText(placeholder, style = style, color = c.textMuted, maxLines = 1)
                            inner()
                        }
                    },
                )
            }
            RevealButton(shown, reduced, messages.showPassword, buttonSrc) {
                if (revealed == null) revealedInternal = !shown
                onRevealedChange(!shown)
            }
        }
        ErrorSlot(error, reduced)
        // Meter and word.
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.weight(1f).semantics { contentDescription = messages.meterLabel }, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                for (index in 0 until 4) {
                    val on = index < strength.level
                    // A pasted password fills left to right; clearing empties right to left.
                    val wave = if (on) index - track.previousLevel else track.previousLevel - 1 - index
                    Segment(on, max(0, wave) * if (on) 50 else 30, toneColor, reduced, Modifier.weight(1f))
                }
            }
            Box(Modifier.width(72.dp).height(19.6.dp), contentAlignment = Alignment.TopEnd) {
                val dir = track.direction
                PopSwap(strength.label.takeIf { strength.level > 0 }, alignment = Alignment.TopEnd) { word ->
                    if (word != null) ArcText(word, rise(dir, 14f, reduced), style = fonts.body(ArcTextSize.sm, FontWeight.Medium), color = c.foreground, maxLines = 1)
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(top = 16.dp).semantics { contentDescription = messages.rulesLabel }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            rules.forEach { rule ->
                key(rule.id) {
                    val ok = rule.id in met
                    val remaining = if (text.isNotEmpty() && !ok) rule.remaining?.invoke(text) ?: 0 else 0
                    val order = changed.indexOf(rule.id)
                    RuleRow(rule.label, ok, if (order > 0) order * 50 else 0, remaining, messages, reduced)
                }
            }
        }
    }
}

@Composable
private fun Segment(on: Boolean, delayMs: Int, tone: Color, reduced: Boolean, modifier: Modifier) {
    val c = ArcTheme.colors
    val x = remember { Animatable(if (on) 0f else -1.01f) }
    LaunchedEffect(on) {
        val target = if (on) 0f else -1.01f
        if (reduced) x.snapTo(target) else x.animateTo(target, delayed(delayMs, ArcMotion.Spring.smooth.spec(.001f)))
    }
    Box(modifier.height(4.dp).drawBehind {
        val r = CornerRadius(size.height / 2)
        // The fill slides in from the left inside its clipped track, so the rounded ends keep their shape.
        drawRoundRect(c.border, cornerRadius = r)
        val path = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, r)) }
        clipPath(path) { drawRoundRect(tone, Offset(x.value * size.width, 0f), size, r) }
    })
}

@Composable
private fun RevealButton(slashed: Boolean, reduced: Boolean, label: String, src: MutableInteractionSource, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    val hovered by src.collectIsHoveredAsState()
    var pressed by remember { mutableStateOf(false) }
    val fast: AnimationSpec<Float> = if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast)
    val bg by animateCssColorAsState(if (hovered) c.surfaceMuted else c.surfaceMuted.copy(alpha = 0f), fast)
    val fg by animateCssColorAsState(if (hovered || slashed) c.foreground else c.textMuted, fast)
    val scale by animateFloatAsState(
        if (pressed && !reduced) .94f else 1f,
        if (pressed) tween(100, easing = ArcMotion.Ease.standard) else tween(ArcMotion.Duration.spring, easing = ArcMotion.Ease.spring), label = "press",
    )
    Box(
        Modifier.size(34.dp).graphicsLayer { scaleX = scale; scaleY = scale }.hoverable(src)
            .drawBehind { drawRoundRect(bg, cornerRadius = CornerRadius(13.dp.toPx())) }
            .semantics { contentDescription = label }
            .focusRequester(focus).focusable(interactionSource = src)
            .pointerInputTap({ pressed = it; if (it) runCatching { focus.requestFocus() } }, onClick),
        contentAlignment = Alignment.Center,
    ) { EyeMorph(slashed, fg, reduced) }
}

private fun Modifier.pointerInputTap(onPressed: (Boolean) -> Unit, onClick: () -> Unit) =
    pointerInput(Unit) {
        detectTapGestures(onPress = { onPressed(true); tryAwaitRelease(); onPressed(false) }, onTap = { onClick() })
    }

private val EyePath by lazy { PathParser().parsePathString("M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0").toPath() }

/** One eye that a slash draws across, cutting the outline beneath it. */
@Composable
private fun EyeMorph(slashed: Boolean, color: Color, reduced: Boolean) {
    val draw by animateFloatAsState(if (slashed) 1f else 0f, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.standard), label = "slash")
    val alpha by animateFloatAsState(if (slashed) 1f else 0f, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.instant, MIO), label = "slashAlpha")
    Canvas(Modifier.size(18.dp).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        val s = size.width / 24f
        val stroke = Stroke(1.75f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val eye = Path().apply { addPath(EyePath) }
        scale(s) {
            drawPath(eye, color, style = Stroke(1.75f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(color, 3f, Offset(12f, 12f), style = Stroke(1.75f))
        }
        val slash = slashPath(s, draw)
        if (slash != null) {
            // The mask's wide stroke cuts the outline under the slash.
            drawPath(slash, Color.Black.copy(alpha = alpha), style = Stroke(5f * s, cap = StrokeCap.Round, join = StrokeJoin.Round), blendMode = BlendMode.DstOut)
            drawPath(slash, color.copy(alpha = color.alpha * alpha), style = stroke)
        }
    }
}

private fun DrawScope.scale(s: Float, block: DrawScope.() -> Unit) = drawContext.transform.let {
    drawContext.canvas.save(); it.scale(s, s, Offset.Zero); block(); drawContext.canvas.restore()
}

private fun slashPath(s: Float, fraction: Float): Path? {
    if (fraction <= 0f) return null
    val full = Path().apply { moveTo(3f * s, 3f * s); lineTo(21f * s, 21f * s) }
    val m = PathMeasure().apply { setPath(full, false) }
    return Path().also { m.getSegment(0f, m.length * fraction, it, true) }
}

/** Error copy opens its row on a spring, then the words settle in. */
@Composable
private fun ErrorSlot(error: String?, reduced: Boolean) {
    val c = ArcTheme.colors
    val fonts = ArcTheme.fonts
    val scope = rememberCoroutineScope()
    var shownError by remember { mutableStateOf(error) }
    if (error != null) shownError = error
    val visible = error != null
    val initial = remember { visible }
    val height = remember { SpringValue(if (initial) -1f else 0f) }
    val alpha = remember { Animatable(if (initial) 1f else 0f) }
    val natural = remember { intArrayOf(0) }
    val goal = remember { floatArrayOf(if (initial) -1f else 0f) }
    LaunchedEffect(visible) {
        if (visible) {
            alpha.animateTo(1f, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast, MIO))
        } else if (goal[0] != 0f || height.value != 0f) {
            if (height.value < 0f) height.jump(natural[0].toFloat())
            goal[0] = 0f
            launch { alpha.animateTo(0f, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.instant, MIO)) }
            if (reduced) height.jump(0f) else height.animateTo(scope, 0f, ArcMotion.Spring.smooth.spec(.5f))
        }
    }
    LaunchedEffect(visible, height.value) { if (!visible && height.value == 0f && alpha.value == 0f) shownError = null }
    val current = shownError ?: return
    Box(
        Modifier.fillMaxWidth().clipToBounds().graphicsLayer { this.alpha = alpha.value }.layout { m, cs ->
            val p = m.measure(cs.copy(minHeight = 0, maxHeight = Constraints.Infinity))
            natural[0] = p.height
            if (visible) {
                val target = p.height.toFloat()
                if (height.value < 0f || reduced) { height.jump(target); goal[0] = target }
                else if (abs(goal[0] - target) >= .5f) { goal[0] = target; height.animateTo(scope, target, ArcMotion.Spring.smooth.spec(.5f)) }
            }
            layout(p.width, height.value.coerceAtLeast(0f).roundToInt()) { p.place(0, 0) }
        },
    ) {
        PopSwap(current, Modifier.fillMaxWidth().padding(top = 8.dp)) { msg ->
            ArcText(msg, rise(1, 12f, reduced), style = fonts.body(ArcTextSize.xs), color = c.danger)
        }
    }
}

@Composable
private fun RuleRow(label: String, ok: Boolean, delayMs: Int, remaining: Int, messages: ArcPasswordStrengthMessages, reduced: Boolean) {
    val c = ArcTheme.colors
    val fonts = ArcTheme.fonts
    val color by animateCssColorAsState(if (ok) c.foreground else c.textMuted, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.standard))
    Row(Modifier.fillMaxWidth().heightIn(min = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        RuleMark(ok, delayMs, reduced)
        Spacer(Modifier.width(10.dp))
        ArcText(label, Modifier.weight(1f), style = fonts.body(ArcTextSize.sm), color = color)
        Box(Modifier.padding(start = 8.dp), contentAlignment = Alignment.CenterEnd) {
            PopSwap(remaining > 0, alignment = Alignment.CenterEnd) { has ->
                if (has) Row(rise(1, 12f, reduced), verticalAlignment = Alignment.CenterVertically) {
                    val style = fonts.body(ArcTextSize.xs)
                    if (messages.remainingPrefix.isNotEmpty()) { ArcText(messages.remainingPrefix, style = style, color = c.textMuted); Spacer(Modifier.width((12 * .28f).dp)) }
                    RollingNumber(max(remaining, lastPositive(remaining)), reduced)
                    if (messages.remainingSuffix.isNotEmpty()) { Spacer(Modifier.width((12 * .28f).dp)); ArcText(messages.remainingSuffix, style = style, color = c.textMuted, maxLines = 1) }
                }
            }
        }
    }
}

/** The last count above zero, so a row that just met its rule keeps showing its final count while it leaves. */
@Composable
private fun lastPositive(value: Int): Int {
    val last = remember { intArrayOf(value) }
    if (value > 0) last[0] = value
    return last[0]
}

/** The tint grows under the tick while the tick draws from its short stroke; unchecking retracts it faster than it drew. */
@Composable
private fun RuleMark(met: Boolean, delayMs: Int, reduced: Boolean) {
    val c = ArcTheme.colors
    val scale = remember { Animatable(if (met) 1f else .5f) }
    val fillAlpha = remember { Animatable(if (met) 1f else 0f) }
    val draw = remember { Animatable(if (met) 1f else 0f) }
    val tickAlpha = remember { Animatable(if (met) 1f else 0f) }
    LaunchedEffect(met) {
        val t = if (met) 1f else 0f
        if (reduced) { scale.snapTo(if (met) 1f else .5f); fillAlpha.snapTo(t); draw.snapTo(t); tickAlpha.snapTo(t); return@LaunchedEffect }
        launch { scale.animateTo(if (met) 1f else .5f, delayed(delayMs, ArcMotion.Spring.snappy.spec(.001f))) }
        launch { fillAlpha.animateTo(t, tween(if (met) ArcMotion.Duration.fast else ArcMotion.Duration.instant, delayMs, MIO)) }
        if (met) {
            launch { draw.animateTo(1f, tween(ArcMotion.Duration.standard, delayMs + 60, ArcMotion.Ease.enter)) }
            launch { tickAlpha.animateTo(1f, tween(50, delayMs + 60, MIO)) }
        } else {
            launch { draw.animateTo(0f, tween(ArcMotion.Duration.fast, 0, ArcMotion.Ease.standard)) }
            launch { tickAlpha.animateTo(0f, tween(ArcMotion.Duration.fast, 60, MIO)) }
        }
    }
    val ring by animateCssColorAsState(if (met) c.borderStrong.copy(alpha = 0f) else c.borderStrong, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    Canvas(Modifier.size(16.dp)) {
        val bw = 1.25.dp.toPx()
        if (ring.alpha > 0f) drawCircle(ring, size.minDimension / 2 - bw / 2, style = Stroke(bw))
        val r = size.minDimension / 2 * scale.value
        drawCircle(mixOklab(c.success, Color.Transparent, .16f).let { it.copy(alpha = it.alpha * fillAlpha.value) }, r)
        if (draw.value > 0f && tickAlpha.value > 0f) {
            val s = size.width / 16f
            val path = Path().apply { moveTo(4.75f * s, 8.25f * s); lineTo(7f * s, 10.5f * s); lineTo(11.25f * s, 5.75f * s) }
            val m = PathMeasure().apply { setPath(path, false) }
            val part = Path().also { m.getSegment(0f, m.length * draw.value, it, true) }
            drawPath(part, c.success.copy(alpha = tickAlpha.value), style = Stroke(1.75f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** Digits turn like a counter: a shrinking count drops in from above, a growing one rises from below. Columns are keyed by place value. */
@Composable
private fun RollingNumber(value: Int, reduced: Boolean) {
    val c = ArcTheme.colors
    val style = ArcTheme.fonts.body(ArcTextSize.xs).copy(fontFeatureSettings = "tnum")
    val last = remember { intArrayOf(value) }
    val direction = remember { intArrayOf(1) }
    if (last[0] != value) { direction[0] = if (value > last[0]) 1 else -1; last[0] = value }
    val digits = value.toString()
    val places = digits.length
    val rendered = remember { mutableStateListOf<Int>().apply { addAll((0 until places).reversed()) } }
    (0 until places).reversed().forEach { if (it !in rendered) rendered.add(0, it) }
    Row {
        for (place in rendered.sortedDescending()) key(place) {
            val present = place < places
            val digit = if (present) digits[places - 1 - place] else null
            val lastDigit = remember { arrayOf(digit ?: '0') }
            if (digit != null) lastDigit[0] = digit
            val width = remember { Animatable(if (present) 1f else 0f) }
            val alpha = remember { Animatable(if (present) 1f else 0f) }
            LaunchedEffect(present) {
                val t = if (present) 1f else 0f
                if (reduced) { width.snapTo(t); alpha.snapTo(t) } else {
                    launch { alpha.animateTo(t, ArcMotion.tween(ArcMotion.Duration.fast, MIO)) }
                    width.animateTo(t, ArcMotion.Spring.morph.spec(.001f))
                }
                if (!present) rendered.remove(place)
            }
            // A place clips sideways only, so a narrowing column never shows half a digit and a turning digit is never cut.
            Layout(
                content = {
                    PopSwap(lastDigit[0]) { d ->
                        val dir = direction[0]
                        val m = if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast, MIO)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant, MIO)))
                        else presence(
                            MotionFrame(alpha = 0f, y = (12 * .45f * dir).dp, blur = ArcMotion.Blur.subtle.dp),
                            MotionFrame(alpha = 0f, y = (12 * -.45f * dir).dp, blur = ArcMotion.Blur.subtle.dp),
                            MotionSpecs(ArcMotion.tween(ArcMotion.Duration.fast, MIO), ArcMotion.Spring.snappy.spec(), ArcMotion.tween(ArcMotion.Duration.fast, MIO)),
                            MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.standard)),
                        )
                        ArcText(d.toString(), m, style = style, color = c.textMuted, maxLines = 1)
                    }
                },
                modifier = Modifier.graphicsLayer { this.alpha = alpha.value }.drawBehind { }.clipToBoundsX(),
            ) { ms, _ ->
                val p = ms[0].measure(Constraints())
                val w = (p.width * width.value).roundToInt()
                layout(w, p.height) { p.place(0, 0) }
            }
        }
    }
}

/** Clips left and right only (CSS overflow-x: clip). */
private fun Modifier.clipToBoundsX() = this.then(Modifier.drawWithClipX())

private fun Modifier.drawWithClipX() = drawWithContent {
    val w = size.width; val h = size.height
    clipRect(0f, -h * 4, w, h * 5) { this@drawWithContent.drawContent() }
}
