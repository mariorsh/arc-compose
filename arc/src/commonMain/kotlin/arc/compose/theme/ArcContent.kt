package arc.compose.theme

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow

/** CSS `color` inheritance: what text and icons draw with inside a component. */
val LocalArcContentColor = compositionLocalOf { Color.Unspecified }
val LocalArcTextStyle = compositionLocalOf { TextStyle.Default }

/** Text that inherits colour and font like a web element does. */
@Composable
fun ArcText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalArcTextStyle.current,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
) {
    val resolved = if (color.isSpecified) color else if (style.color.isSpecified) style.color else LocalArcContentColor.current.takeIf { it.isSpecified } ?: ArcTheme.colors.foreground
    BasicText(text, modifier, style.copy(color = resolved), overflow = TextOverflow.Clip, softWrap = maxLines != 1, maxLines = maxLines)
}
