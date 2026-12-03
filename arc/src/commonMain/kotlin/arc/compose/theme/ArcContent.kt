package arc.compose.theme

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.isSpecified
import kotlin.math.roundToInt

/** CSS `color` inheritance: what text and icons draw with inside a component. */
val LocalArcContentColor = compositionLocalOf { Color.Unspecified }
val LocalArcTextStyle = compositionLocalOf { TextStyle.Default }

/**
 * Text that inherits colour and font like a web element does, with a CSS line box.
 *
 * CSS lets a line height below the font's ascent + descent shrink the box (negative half-leading: the glyphs overflow it
 * evenly). Android's StaticLayout never makes a line shorter than its font metrics, so Geist at line-height 1.1 would
 * stand 6dp taller there than in the browser. When the laid-out text is taller than lines × line-height, the box takes
 * the CSS height and the text is centred in it; elsewhere this is a no-op.
 */
@Composable
fun ArcText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalArcTextStyle.current,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) = ArcText(AnnotatedString(text), modifier, style, color, maxLines, overflow)

/** [ArcText] for styled runs, such as matched letters in medium weight. */
@Composable
fun ArcText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalArcTextStyle.current,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    val resolved = if (color.isSpecified) color else if (style.color.isSpecified) style.color else LocalArcContentColor.current.takeIf { it.isSpecified } ?: ArcTheme.colors.foreground
    var lines by remember { mutableIntStateOf(0) }
    val cssBox = if (style.lineHeight.isSpecified) Modifier.layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val lh = style.lineHeight
        val linePx = if (lh.isEm) lh.value * style.fontSize.toPx() else lh.toPx()
        val cssHeight = (linePx * lines).roundToInt()
        if (lines == 0 || placeable.height <= cssHeight) layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        else layout(placeable.width, cssHeight) { placeable.place(0, (cssHeight - placeable.height) / 2) }
    } else Modifier
    BasicText(
        text, modifier.then(cssBox), style.copy(color = resolved),
        onTextLayout = { lines = it.lineCount },
        overflow = overflow, softWrap = maxLines != 1, maxLines = maxLines,
    )
}
