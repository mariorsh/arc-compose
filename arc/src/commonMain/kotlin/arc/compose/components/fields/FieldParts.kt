package arc.compose.components.fields

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Easing
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.presence
import arc.compose.theme.ArcSpace
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme

/** `<label>` above a field: 14/500, the body's tracking. */
@Composable
fun ArcFieldLabel(text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified) =
    ArcText(text, modifier, style = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium), color = color)

private val NumberWord = Regex("""^\d[\d.,/:]*%?$""")

/** How a changed word leaves (the three Arc fields differ slightly). */
class WordExit(val durationMs: Int, val easing: Easing)

/**
 * Port of the fields' MotionText: changed words rise 0.35em and unblur while unchanged words hold still; a number
 * rolls only the digits that changed. Assistive tech reads the plain copy.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArcMotionText(text: String, style: TextStyle, color: Color, exit: WordExit, rollNumbers: Boolean = true, modifier: Modifier = Modifier) {
    val reduced = ArcTheme.reducedMotion
    val words = text.split(" ")
    val keys = words.mapIndexed { i, w -> "$i:" + if (rollNumbers && NumberWord.matches(w)) "#" else w }
    var slots by remember { mutableStateOf(words.size) }
    if (words.size > slots) slots = words.size
    val em = with(LocalDensity.current) { style.fontSize.toDp() }
    val firstComposition = remember { booleanArrayOf(true) }
    val initialCount = remember { words.size }

    FlowRow(modifier.clearAndSetSemantics { contentDescription = text }) {
        for (index in 0 until slots) {
            val key = keys.getOrNull(index)
            val word = words.getOrNull(index)
            val label = if (word == null) null else if (index < words.lastIndex) "$word " else word
            val state = remember { MutableTransitionState(if (firstComposition[0] && index < initialCount) key else null) }
            state.targetState = key
            val transition = rememberTransition(state, label = "word$index")
            transition.AnimatedContent(
                transitionSpec = { EnterTransition.None togetherWith ExitTransition.None using SizeTransform(clip = false) { _, _ -> snap() } },
                contentAlignment = Alignment.TopStart,
                contentKey = { it },
            ) { k ->
                if (k == null) Box(Modifier)
                else {
                    val shown = remember { mutableStateOf(label ?: "") }
                    if (k == key && label != null) shown.value = label
                    val m = if (reduced) presence(
                        MotionFrame(alpha = 0f), MotionFrame(alpha = 0f),
                        MotionSpecs.all(tween(ArcMotion.Duration.instant)), MotionSpecs.Instant,
                    ) else presence(
                        MotionFrame(alpha = 0f, y = em * .35f, blur = ArcMotion.Blur.soft.dp),
                        MotionFrame(alpha = 0f, y = em * -.35f, blur = ArcMotion.Blur.subtle.dp),
                        MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)),
                        MotionSpecs.all(ArcMotion.tween(exit.durationMs, exit.easing)),
                    )
                    val wordText = shown.value
                    val bare = wordText.trimEnd()
                    if (rollNumbers && k.endsWith(":#")) Row(m) {
                        RollingNumber(bare, style, color)
                        if (wordText.length > bare.length) ArcText(" ", style = style, color = color)
                    } else ArcText(wordText, m, style = style, color = color, maxLines = 1)
                }
            }
        }
    }
    firstComposition[0] = false
}

/** Digits roll up when a number grows and down when it shrinks; a gained or lost digit opens or closes its column. */
@Composable
fun RollingNumber(word: String, style: TextStyle, color: Color) {
    val reduced = ArcTheme.reducedMotion
    val tabular = style.copy(fontFeatureSettings = "tnum")
    val em = with(LocalDensity.current) { style.fontSize.toDp() }
    var previous by remember { mutableStateOf(word) }
    var direction by remember { mutableStateOf(1) }
    if (previous != word) {
        direction = if ((word.replace(",", "").toDoubleOrNull() ?: 0.0) < (previous.replace(",", "").toDoubleOrNull() ?: 0.0)) -1 else 1
        previous = word
    }
    var columns by remember { mutableStateOf(word.length) }
    if (word.length > columns) columns = word.length
    val lastChar = remember { mutableMapOf<Int, Char>() }
    Row {
        for (key in columns downTo 1) {
            val char = word.getOrNull(word.length - key)
            if (char != null) lastChar[key] = char
            AnimatedVisibility(
                visible = char != null,
                enter = if (reduced) EnterTransition.None else expandHorizontally(ArcMotion.Spring.morph.spec(IntSize.VisibilityThreshold), Alignment.Start) + fadeIn(tween(ArcMotion.Duration.fast)),
                exit = if (reduced) ExitTransition.None else shrinkHorizontally(ArcMotion.Spring.morph.spec(IntSize.VisibilityThreshold), Alignment.Start) + fadeOut(tween(ArcMotion.Duration.fast)),
            ) {
                AnimatedContent(
                    targetState = char ?: lastChar[key] ?: ' ',
                    transitionSpec = { EnterTransition.None togetherWith ExitTransition.None using SizeTransform(clip = false) { _, _ -> snap() } },
                    contentAlignment = Alignment.Center,
                ) { c ->
                    val dir = direction
                    val m = if (reduced) Modifier else presence(
                        MotionFrame(alpha = 0f, y = em * (.6f * dir), blur = ArcMotion.Blur.subtle.dp),
                        MotionFrame(alpha = 0f, y = em * (-.6f * dir), blur = ArcMotion.Blur.subtle.dp),
                        MotionSpecs(tween(ArcMotion.Duration.fast), ArcMotion.Spring.snappy.spec(), tween(ArcMotion.Duration.fast)),
                        MotionSpecs(tween(ArcMotion.Duration.fast), ArcMotion.Spring.snappy.spec(), tween(ArcMotion.Duration.fast)),
                    )
                    ArcText(c.toString(), m, style = tabular, color = color, maxLines = 1)
                }
            }
        }
    }
}

private val IntSize.Companion.VisibilityThreshold get() = IntSize(1, 1)

/**
 * Helper or error copy under a field: the row opens its height on the smooth spring, then the words settle in.
 * Changing the copy animates only the words that changed, and the row follows a new line count on the same spring.
 */
@Composable
fun ArcFieldMessage(text: String?, color: Color, exit: WordExit, alert: Boolean = false, modifier: Modifier = Modifier) {
    val reduced = ArcTheme.reducedMotion
    var last by remember { mutableStateOf(text ?: "") }
    if (text != null) last = text
    val style = ArcTheme.fonts.body(ArcTextSize.xs)
    AnimatedVisibility(
        visible = text != null,
        modifier = modifier,
        enter = if (reduced) EnterTransition.None else expandVertically(ArcMotion.Spring.smooth.spec(IntSize(1, 1)), Alignment.Top) + fadeIn(tween(ArcMotion.Duration.fast)),
        exit = if (reduced) ExitTransition.None else shrinkVertically(ArcMotion.Spring.smooth.spec(IntSize(1, 1)), Alignment.Top) + fadeOut(tween(ArcMotion.Duration.instant)),
    ) {
        val em = with(LocalDensity.current) { style.fontSize.toDp() }
        val m = if (reduced) Modifier else presence(
            MotionFrame(y = em * .35f, blur = ArcMotion.Blur.soft.dp), MotionFrame.Rest,
            MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)), MotionSpecs.Instant,
        )
        Box(
            Modifier
                .animateContentSize(if (reduced) snap() else ArcMotion.Spring.smooth.spec(IntSize(1, 1)))
                .padding(top = ArcSpace.s2)
                .then(if (alert) Modifier.semantics { liveRegion = LiveRegionMode.Assertive } else Modifier),
        ) {
            ArcMotionText(last, style, color, exit, modifier = m)
        }
    }
}

/** The tracking browsers give text inside `<input>`, `<textarea>` and `<button>`: normal, unless the stylesheet sets it. */
internal fun TextStyle.untracked() = copy(letterSpacing = 0.em)
