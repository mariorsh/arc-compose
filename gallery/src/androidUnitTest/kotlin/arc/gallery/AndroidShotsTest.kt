package arc.gallery

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import arc.compose.components.ArcButton
import arc.compose.components.ArcButtonVariant
import arc.compose.components.ArcSegment
import arc.compose.components.ArcSegmentedControl
import arc.compose.components.ArcSwitch
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the gallery and the animation filmstrips with Android's own renderer, at the same sizes and frame times as
 * the desktop renderer (RenderShots.kt), so the Android output can go through tools/compare.py against the web original.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w420dp-h1120dp-xhdpi")
class AndroidShotsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val out = File(System.getProperty("arc.shotsDir") ?: "build/shots-android").apply { mkdirs() }
    private val frames = listOf(0, 40, 80, 120, 160, 200, 240, 320, 400, 560)

    @Test fun galleryLight() = page(false)
    @Test fun galleryDark() = page(true)

    private fun page(dark: Boolean) {
        rule.setContent { ArcTheme(dark = dark, reducedMotion = false) { GalleryPageForShots() } }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(500)
        save(capture(), File(out, "gallery-${if (dark) "dark" else "light"}.png"))
    }

    @Test fun segmented() = both { dark ->
        val v = mutableStateOf("day")
        strip("segmented", dark, 340, 64, { v.value = "year" }) {
            ArcSegmentedControl(listOf(ArcSegment("day", "Day"), ArcSegment("week", "Week"), ArcSegment("month", "Month"), ArcSegment("year", "Year")), v.value, { v.value = it })
        }
    }

    @Test fun switchToggle() = both { dark ->
        val on = mutableStateOf(false)
        strip("switch", dark, 120, 56, { on.value = true }) { ArcSwitch(on.value, { on.value = it }) }
    }

    @Test fun buttonMorph() = both { dark ->
        val copied = mutableStateOf(false)
        strip("button-morph", dark, 200, 64, { copied.value = true }) {
            ArcButton(copied.value, {}, variant = ArcButtonVariant.Secondary) { done ->
                ArcIconView(if (done) ArcIcon.Check else ArcIcon.Copy)
                ArcText(if (done) "Copied" else "Copy link", maxLines = 1)
            }
        }
    }

    @Test fun buttonLoading() = both { dark ->
        val loading = mutableStateOf(false)
        strip("button-loading", dark, 200, 64, { loading.value = true }) { ArcButton("Save changes", {}, loading = loading.value) }
    }

    /** One composition per test method, so light and dark run as two passes over the same content. */
    private val darkState = mutableStateOf(false)
    private fun both(block: (Boolean) -> Unit) { block(false); block(true) }

    private var current: (@Composable () -> Unit)? by mutableStateOf(null)
    private var started = false

    private fun strip(name: String, dark: Boolean, w: Int, h: Int, change: () -> Unit, content: @Composable () -> Unit) {
        darkState.value = dark
        current = content
        if (!started) {
            started = true
            rule.setContent {
                ArcTheme(dark = darkState.value, reducedMotion = false) {
                    Box(Modifier.fillMaxSize().background(ArcTheme.colors.background), contentAlignment = Alignment.TopStart) {
                        Box(Modifier.size(currentSize.value.first.dp, currentSize.value.second.dp).background(ArcTheme.colors.background), contentAlignment = Alignment.Center) {
                            current?.invoke()
                        }
                    }
                }
            }
        }
        currentSize.value = w to h
        rule.mainClock.autoAdvance = false
        rule.mainClock.advanceTimeBy(1000)
        change()
        val images = mutableListOf<Bitmap>()
        var t = 0L
        for (f in frames) {
            if (f > t) { rule.mainClock.advanceTimeBy(f - t, ignoreFrameDuration = true); t = f.toLong() }
            else rule.mainClock.advanceTimeByFrame().also { t += 16 }
            val full = capture()
            val d = rule.activity.resources.displayMetrics.density
            images += Bitmap.createBitmap(full, 0, 0, (w * d).toInt(), (h * d).toInt())
        }
        rule.mainClock.autoAdvance = true
        val stripBitmap = Bitmap.createBitmap(images[0].width, images.sumOf { it.height } + 2 * (images.size - 1), Bitmap.Config.ARGB_8888)
        val c = Canvas(stripBitmap)
        c.drawColor(if (dark) android.graphics.Color.rgb(60, 60, 60) else android.graphics.Color.rgb(220, 220, 220))
        images.forEachIndexed { i, b -> c.drawBitmap(b, 0f, (i * (b.height + 2)).toFloat(), null) }
        save(stripBitmap, File(out, "$name-${if (dark) "dark" else "light"}.png"))
    }

    private val currentSize = mutableStateOf(100 to 100)

    private fun capture(): Bitmap {
        // Robolectric runs the test on the main thread, so the view can be drawn directly.
        val view = rule.activity.window.decorView.rootView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        return bitmap
    }

    private fun save(bitmap: Bitmap, file: File) = file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
}
