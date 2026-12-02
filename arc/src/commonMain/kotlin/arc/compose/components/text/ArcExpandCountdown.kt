package arc.compose.components.text

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.bleed
import arc.compose.motion.delayed
import arc.compose.motion.gradientMask
import arc.compose.motion.motionFrame
import arc.compose.motion.presence
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.pow
import kotlin.math.roundToInt

/** A soft ease out: it answers at once, then spends most of its time settling. */
private val ExpandEase = CubicBezierEasing(.32f, .5f, .2f, 1f)

/**
 * Port of registry/components/expandable-text: long text clamped to [lines] lines with a soft fade over the last one.
 * Read more opens it to full height (500–600ms, growing with the distance), Show less closes it (400–450ms); height, the
 * fade and the chevron follow one progress value. The toggle only appears when the text really overflows.
 */
@Composable
fun ArcExpandableText(
    text: String,
    modifier: Modifier = Modifier,
    lines: Int = 3,
    expanded: Boolean? = null,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    moreLabel: String = "Read more",
    lessLabel: String = "Show less",
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    var internal by remember { mutableStateOf(false) }
    val open = expanded ?: internal
    val style = ArcTheme.fonts.body(ArcTextSize.sm)
    val lineHeightPx = with(density) { (style.fontSize * 1.4f).toPx() }
    val progress = remember { Animatable(if (open) 1f else 0f) }
    var full by remember { mutableStateOf(0) }
    val clamp = (lineHeightPx * lines).roundToInt()
    val overflowing = full > clamp + 1
    LaunchedEffect(open, reduced) {
        val target = if (open) 1f else 0f
        if (reduced) { progress.snapTo(target); return@LaunchedEffect }
        val span = (full - clamp).coerceAtLeast(1)
        val distance = abs(target - progress.value) * span / density.density
        val ms = if (open) 500 + minOf(distance / 1600f, .1f) * 1000 else 400 + minOf(distance / 2000f, .05f) * 1000
        progress.animateTo(target, tween(ms.toInt(), easing = ExpandEase))
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ArcSpace.s2)) {
        val fadeLen = lineHeightPx * 1.6f
        Box(
            Modifier.fillMaxWidth()
                .layout { m, cs ->
                    val p = m.measure(cs.copy(maxHeight = Constraints.Infinity))
                    full = p.height
                    val h = if (!overflowing) p.height else (clamp + (p.height - clamp) * progress.value).roundToInt()
                    layout(p.width, h) { p.place(0, 0) }
                }
                .clipToBounds()
                .then(if (!overflowing) Modifier else Modifier.gradientMask { _, h ->
                    // The fade eases away as the text opens and only returns as it nears the clamp again.
                    val fade = (1f - progress.value.coerceIn(0f, 1f)).pow(1.35f)
                    if (fade <= .002f) Brush.verticalGradient(listOf(Color.Black, Color.Black))
                    else Brush.verticalGradient(0f to Color.Black, ((h - fadeLen) / h).coerceIn(0f, 1f) to Color.Black, 1f to Color.Black.copy(alpha = 1f - fade * .96f))
                }),
        ) { ArcText(text, style = style, color = c.textSecondary) }
        if (overflowing) {
            val source = remember { MutableInteractionSource() }
            val hovered by source.collectIsHoveredAsState()
            val pressed by source.collectIsPressedAsState()
            val fg by animateColorAsState(if (pressed) c.textMuted else if (hovered) c.textSecondary else c.foreground, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
            Row(
                Modifier.defaultMinSize(minHeight = 28.dp).layout { m, cs -> val p = m.measure(cs); layout(p.width - 2.dp.roundToPx(), p.height) { p.place(-2.dp.roundToPx(), 0) } }
                    .hoverable(source).clickable(source, indication = null, role = Role.Button) { internal = !open; onExpandedChange?.invoke(!open) }
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ArcSpace.s1),
            ) {
                // Both labels share one cell, so the chevron never jumps as they crossfade.
                Box {
                    ToggleLabel(moreLabel, !open, fg, below = false, reduced = reduced)
                    ToggleLabel(lessLabel, open, fg, below = true, reduced = reduced)
                }
                ArcIconView(ArcIcon.ChevronDown, Modifier.graphicsLayer { rotationZ = 180f * progress.value }, size = 16.dp, color = c.textMuted, strokeWidth = 1.75f)
            }
        }
    }
}

@Composable
private fun ToggleLabel(text: String, active: Boolean, color: Color, below: Boolean, reduced: Boolean) {
    val a by animateFloatAsState(if (active) 1f else 0f, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.standard))
    val y by animateFloatAsState(if (active) 0f else if (below) 4f else -4f, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.considered))
    ArcText(text, Modifier.motionFrame({ MotionFrame(alpha = a, y = y.dp, blur = (2f * (1f - a)).dp) }), style = ArcTheme.fonts.control(ArcTextSize.sm, FontWeight.Medium).copy(letterSpacing = (-.01).em), color = color, maxLines = 1)
}

enum class ArcCountdownUnit(val seconds: Long, val limit: Long, val long: String, val short: String, val singular: String) {
    Days(86_400, Long.MAX_VALUE, "Days", "d", "day"), Hours(3_600, 24, "Hours", "h", "hour"), Minutes(60, 60, "Minutes", "m", "minute"), Seconds(1, 60, "Seconds", "s", "second"),
}
enum class ArcCountdownVariant { Large, Compact }

/**
 * Port of registry/components/countdown. Each digit is a wheel that takes the short way round (a tens column that only
 * shows 0–5 turns on a six-digit wheel, so 00 → 59 is one step); the shell springs to whatever it holds, so the digits can
 * morph into the finished label. [nowMillis] is the clock, so it can be a server-synced one.
 */
@Composable
fun ArcCountdown(
    targetMillis: Long,
    modifier: Modifier = Modifier,
    units: List<ArcCountdownUnit> = ArcCountdownUnit.entries,
    variant: ArcCountdownVariant = ArcCountdownVariant.Large,
    completeLabel: String = "Live now",
    label: String = "Time remaining",
    nowMillis: () -> Long,
    onComplete: (() -> Unit)? = null,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    var now by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(targetMillis) {
        while (true) {
            val t = nowMillis(); now = t
            val left = targetMillis - t
            if (left <= 0) { onComplete?.invoke(); break }
            delay((if (left % 1000 == 0L) 1000 else left % 1000) + 8)
        }
    }
    val left = now?.let { (targetMillis - it).coerceAtLeast(0) }
    val complete = left == 0L
    val pending = left == null
    val seconds = if (left == null) 0L else ceil(left / 1000.0).toLong()
    val shown = units.sortedByDescending { it.seconds }.ifEmpty { ArcCountdownUnit.entries }
    val parts = shown.mapIndexed { i, u -> u to if (i == 0) seconds / u.seconds else (seconds / u.seconds) % u.limit }
    val compact = variant == ArcCountdownVariant.Compact
    val numberAlpha by animateFloatAsState(if (pending) .3f else 1f, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.considered))
    val spoken = if (complete) completeLabel else if (pending) "" else parts.filterIndexed { i, p -> p.second > 0 || i == parts.lastIndex }
        .filter { seconds < 60 || it.first != ArcCountdownUnit.Seconds }.joinToString(", ") { (u, v) -> "$v ${if (v == 1L) u.singular else u.singular + "s"}" }

    BoxWithConstraints(modifier.semantics { contentDescription = "$label: $spoken" }, contentAlignment = Alignment.Center) {
        val cqi = maxWidth
        // font-size: clamp(1.75rem, 12.5cqi, 72px); the finished label: clamp(1.75rem, 11cqi, 52px).
        val big = (cqi.value * .125f).coerceIn(28f, 72f).sp
        val doneSize = (cqi.value * .11f).coerceIn(28f, 52f).sp
        val digits = if (compact) ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium).copy(lineHeight = 1.3.em, fontFeatureSettings = "tnum")
        else ArcTheme.fonts.display(big, FontWeight.Medium).copy(lineHeight = 1.em, fontFeatureSettings = "tnum")
        val shellBorder by animateColorAsState(if (complete) mixOklab(c.success, c.border, .35f) else c.border, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.standard))
        val shellBg by animateColorAsState(if (complete) mixOklab(c.success, c.surface, .09f) else c.surface, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.standard))
        Box(
            Modifier.then(if (compact) Modifier.background(shellBg, ArcRadius.pill).border(1.dp, shellBorder, ArcRadius.pill).padding(1.dp).defaultMinSize(minHeight = 32.dp).padding(horizontal = ArcSpace.s3) else Modifier)
                .springSize(reduced),
            contentAlignment = Alignment.Center,
        ) {
            // The swap carries its digits, so the leaving digits keep their values while the label morphs in.
            PopSwap(complete to parts, alignment = Alignment.Center, contentKey = { it.first }) { (done, shownParts) ->
                val m = if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast)))
                else presence(MotionFrame(alpha = 0f, scale = .92f, blur = ArcMotion.Blur.soft.dp), MotionFrame(alpha = 0f, scale = .92f, blur = ArcMotion.Blur.soft.dp),
                    MotionSpecs.all(ArcMotion.Spring.morph.spec()), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast)))
                if (done) {
                    val doneStyle = if (compact) ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium).copy(lineHeight = 1.3.em) else ArcTheme.fonts.display(doneSize, FontWeight.Medium)
                    val em = with(LocalDensity.current) { doneStyle.fontSize.toDp() }
                    Row(m, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(em * .4f)) {
                        Pulse((em * .3f).coerceAtLeast(8.dp), reduced)
                        ArcText(completeLabel, style = doneStyle, color = if (compact) c.success else c.foreground, maxLines = 1)
                    }
                } else Row(m.then(if (compact) Modifier else Modifier), horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 0.dp), verticalAlignment = Alignment.Top) {
                    val em = with(LocalDensity.current) { digits.fontSize.toDp() }
                    val nameStyle = (if (compact) ArcTheme.fonts.body(ArcTextSize.sm).copy(lineHeight = 1.3.em) else ArcTheme.fonts.body(ArcTextSize.xs).copy(lineHeight = 1.em))
                    shownParts.forEachIndexed { group, (unit, value) ->
                        val text = value.toString().padStart(2, '0')
                        Row(verticalAlignment = Alignment.Top) {
                            if (!compact && group > 0) ArcText(":", Modifier.padding(horizontal = em * .12f).graphicsLayer { alpha = .6f; translationY = (em * -.06f).toPx() }, style = digits, color = c.textMuted)
                            val groupMod = if (compact) Modifier else Modifier.widthIn(min = minOf((cqi - em * 1.6f) / 4, 12.dp * 4.2f))
                            if (compact) Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                                Row(Modifier.alpha(numberAlpha)) { text.forEachIndexed { i, ch -> CountWheel("${unit.name}${text.length - i}", ch - '0', base(unit, group == 0, text.length, i), minOf((group * 2 + i) * ArcMotion.Stagger.item, 300), reduced, digits) } }
                                ArcText(unit.short, style = nameStyle, color = c.textMuted)
                            } else Column(groupMod, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.alpha(numberAlpha)) { text.forEachIndexed { i, ch -> CountWheel("${unit.name}${text.length - i}", ch - '0', base(unit, group == 0, text.length, i), minOf((group * 2 + i) * ArcMotion.Stagger.item, 300), reduced, digits) } }
                                ArcText(unit.long, style = nameStyle, color = c.textMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A tens column that only shows 0–5 turns on a six-digit wheel (three for hours). */
private fun base(unit: ArcCountdownUnit, largest: Boolean, length: Int, index: Int) =
    if (index == length - 2 && length == 2 && !largest) (if (unit == ArcCountdownUnit.Hours) 3 else 6) else 10

@Composable
private fun CountWheel(key: String, digit: Int, base: Int, delayMs: Int, reduced: Boolean, style: TextStyle) {
    val c = ArcTheme.colors
    val em = with(LocalDensity.current) { style.fontSize.toDp() }
    val position = remember(key) { Animatable(0f) }
    val wheel = remember(key) { intArrayOf(0, 0, 0) }
    LaunchedEffect(digit, base, reduced) {
        if (wheel[0] == digit) { wheel[2] = 1; return@LaunchedEffect }
        val up = (digit - wheel[0] + base) % base; val down = base - up
        wheel[1] += if (down <= up) -down else up
        wheel[0] = digit
        val first = wheel[2] == 0
        wheel[2] = 1
        if (reduced) position.snapTo(wheel[1].toFloat())
        else position.animateTo(wheel[1].toFloat(), if (first) delayed(delayMs, ArcMotion.Spring.smooth.spec()) else ArcMotion.Spring.snappy.spec())
    }
    val feather = em * .16f
    val featherPx = with(LocalDensity.current) { feather.toPx() }
    Box(
        Modifier.bleed(top = feather, bottom = feather).clipToBounds()
            .gradientMask { _, h -> Brush.verticalGradient(0f to Color.Transparent, (featherPx * 1.5f / h) to Color.Black, (1f - featherPx * 1.5f / h) to Color.Black, 1f to Color.Transparent) }
            .padding(vertical = feather),
        contentAlignment = Alignment.Center,
    ) {
        ArcText("0", Modifier.alpha(0f), style = style)
        for (d in 0 until base) ArcText("$d", Modifier.motionFrame({
            val offset = ((((d - position.value) % base) + base * 1.5f) % base) - base / 2f
            MotionFrame(alpha = (1f - abs(offset)).coerceAtLeast(0f), y = em * offset, blur = if (abs(offset) < .02f || abs(offset) >= 1f) 0.dp else ArcMotion.Blur.subtle.dp * abs(offset))
        }), style = style, color = c.foreground)
    }
}

/** A live mark: a dot with a ring that grows and fades every 2s. */
@Composable
private fun Pulse(size: Dp, reduced: Boolean) {
    val c = ArcTheme.colors
    val t = if (reduced) null else rememberInfiniteTransition("pulse").animateFloat(0f, 1f, infiniteRepeatable(keyframes { durationMillis = 2000; 0f at 0 using ArcMotion.Ease.standard; 1f at 1400 }, RepeatMode.Restart), "p")
    Box(Modifier.size(size)) {
        if (t != null) Box(Modifier.size(size).graphicsLayer { val p = t.value; alpha = .5f * (1f - p); scaleX = 1f + 1.6f * p; scaleY = 1f + 1.6f * p }.background(c.success, CircleShape))
        Box(Modifier.size(size).background(c.success, CircleShape))
    }
}

/** Width on the morph spring and height on the smooth spring, following content (the countdown shell). */
@Composable
private fun Modifier.springSize(reduced: Boolean): Modifier {
    val w = remember { Animatable(-1f) }
    val h = remember { Animatable(-1f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    return layout { m, cs ->
        val p = m.measure(cs)
        if (w.value < 0f || reduced) { scope.launchSnap(w, p.width.toFloat()); scope.launchSnap(h, p.height.toFloat()) }
        else {
            if (w.targetValue != p.width.toFloat()) scope.launchTo(w, p.width.toFloat(), ArcMotion.Spring.morph.spec())
            if (h.targetValue != p.height.toFloat()) scope.launchTo(h, p.height.toFloat(), ArcMotion.Spring.smooth.spec())
        }
        val ww = if (w.value < 0f) p.width else w.value.roundToInt(); val hh = if (h.value < 0f) p.height else h.value.roundToInt()
        layout(ww, hh) { p.place((ww - p.width) / 2, (hh - p.height) / 2) }
    }
}

private fun kotlinx.coroutines.CoroutineScope.launchSnap(a: Animatable<Float, *>, v: Float) { launch { a.snapTo(v) } }
private fun kotlinx.coroutines.CoroutineScope.launchTo(a: Animatable<Float, *>, v: Float, spec: androidx.compose.animation.core.AnimationSpec<Float>) { launch { a.animateTo(v, spec) } }
