package arc.gallery

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Text takes its CSS line box on Android too, including line heights below the font's own metrics (Geist at 1.1). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w420dp-h1120dp-xhdpi")
class TextMetricsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun lineBoxesMatchCss() {
        rule.setContent {
            ArcTheme {
                Column {
                    ArcText("Title", Modifier.testTag("display"), style = ArcTheme.fonts.display(ArcTextSize.xxl))
                    ArcText("Body", Modifier.testTag("body"), style = ArcTheme.fonts.body(ArcTextSize.sm))
                }
            }
        }
        // 28sp × 1.1 = 30.8 and 14sp × 1.4 = 19.6, each rounded to whole pixels at 2x.
        val display = rule.onNodeWithTag("display").getBoundsInRoot()
        val body = rule.onNodeWithTag("body").getBoundsInRoot()
        assertEquals(31f, (display.bottom - display.top).value, .5f)
        assertEquals(31f, body.top.value, .5f)
        assertEquals(19.5f, (body.bottom - body.top).value, .5f)
    }
}
