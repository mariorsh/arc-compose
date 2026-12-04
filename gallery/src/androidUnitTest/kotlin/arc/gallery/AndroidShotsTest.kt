package arc.gallery

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import arc.compose.theme.ArcTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders every page and scene of scenes.txt with Android's own renderer (hwui, through Robolectric's native graphics),
 * at the sizes and frame times of the desktop renderer, so tools/compare.py can check Android against the web original.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class AndroidShotsTest(private val name: String, private val kind: String, private val w: Int, private val h: Int, private val pressX: Float, private val pressY: Float, private val dark: Boolean, private val dragDx: Float) {
    /** Press point in dp, or null for a `changed` scene (floats, since the runner cannot pass an inline class). */
    private val press: Offset? = if (pressX < 0f) null else Offset(pressX, pressY)
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val out = File(System.getProperty("arc.shotsDir") ?: "build/shots-android").apply { mkdirs() }
    private val frames = listOf(0, 40, 80, 120, 160, 200, 240, 320, 400, 560)
    private val suffix get() = if (dark) "dark" else "light"

    @Test fun render() {
        // The window is as wide as the page or scene, like the browser viewport, so width-based rules agree.
        RuntimeEnvironment.setQualifiers("w${w}dp-h${h}dp-xhdpi")
        rule.activityRule.scenario.recreate()
        if (kind == "page") page() else scene()
    }

    private fun page() {
        val content = ReferenceScenes.pages.getValue(name)
        rule.setContent { ArcTheme(dark = dark, reducedMotion = false) { content() } }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(600)
        save(crop(capture()), File(out, "$name-$suffix.png"))
    }

    private fun scene() {
        val spec = ReferenceScenes.scenes.getValue(name)
        val changed = mutableStateOf(false)
        rule.mainClock.autoAdvance = false
        rule.setContent { ArcTheme(dark = dark, reducedMotion = false) { ReferenceScenes.Stage(spec, changed.value) } }
        rule.mainClock.advanceTimeBy(1000)
        if (press != null) rule.onRoot().performTouchInput { down(Offset(press.x * density, press.y * density)) }
        else changed.value = true
        val images = mutableListOf<Bitmap>()
        if (press != null && dragDx != 0f) { dragFrames(images); return strip(images) }
        var t = 0L
        var released = false
        for (f in frames) {
            if (press != null && !released && f >= 160) {
                rule.mainClock.advanceTimeBy(160 - t, ignoreFrameDuration = true); t = 160
                rule.onRoot().performTouchInput { up() }
                released = true
            }
            // Frame 0 is the first frame that sees the change, as in the desktop renderer.
            if (f == 0) rule.mainClock.advanceTimeByFrame().also { t = 0 }
            else if (f > t) { rule.mainClock.advanceTimeBy(f - t, ignoreFrameDuration = true); t = f.toLong() }
            images += crop(capture())
        }
        strip(images)
    }

    /** A drag presses at t = 0, moves in 8ms steps to dx by 160ms, and releases at 240ms. */
    private fun dragFrames(images: MutableList<Bitmap>) {
        val p = press!!
        var ms = 0
        while (ms <= frames.last()) {
            if (ms in 8..160) rule.onRoot().performTouchInput { moveTo(Offset((p.x + dragDx * ms / 160f) * density, p.y * density)) }
            if (ms == 240) rule.onRoot().performTouchInput { up() }
            if (ms == 0) rule.mainClock.advanceTimeByFrame() else rule.mainClock.advanceTimeBy(8, ignoreFrameDuration = true)
            if (ms in frames) images += crop(capture())
            ms += 8
        }
    }

    private fun strip(images: List<Bitmap>) {
        val strip = Bitmap.createBitmap(images[0].width, images.sumOf { it.height } + 2 * (images.size - 1), Bitmap.Config.ARGB_8888)
        val c = Canvas(strip)
        c.drawColor(if (dark) android.graphics.Color.rgb(60, 60, 60) else android.graphics.Color.rgb(220, 220, 220))
        images.forEachIndexed { i, b -> c.drawBitmap(b, 0f, (i * (b.height + 2)).toFloat(), null) }
        save(strip, File(out, "$name-$suffix.png"))
    }

    private fun crop(b: Bitmap): Bitmap {
        val d = rule.activity.resources.displayMetrics.density
        return Bitmap.createBitmap(b, 0, 0, minOf(b.width, (w * d).toInt()), minOf(b.height, (h * d).toInt()))
    }

    private fun capture(): Bitmap {
        // PixelCopy through Robolectric's hardware renderer (robolectric.pixelCopyRenderMode=hardware), so RenderEffect blur
        // and layer alpha render as on a device; a software View.draw would drop them.
        val window = rule.activity.window
        val view = window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        var result = -1
        android.view.PixelCopy.request(window, bitmap, { result = it }, android.os.Handler(android.os.Looper.getMainLooper()))
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        check(result == android.view.PixelCopy.SUCCESS) { "PixelCopy failed: $result" }
        return bitmap
    }

    private fun save(bitmap: Bitmap, file: File) = file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}-{6}")
        fun parameters(): List<Array<Any?>> {
            val file = File(System.getProperty("arc.scenes") ?: "../scenes.txt")
            val only = Regex(System.getProperty("arc.only") ?: ".")
            return file.readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.flatMap { line ->
                val p = line.split(Regex("\\s+"))
                // Hover and right-click scenes have no touch equivalent; on Android they are skipped (a long press opens tooltips there).
                if (p.getOrNull(4) == "hover" || p.getOrNull(4) == "context") return@flatMap emptyList()
                val pressLike = p.size >= 7 && (p[4] == "press" || p[4] == "drag")
                val px = if (pressLike) p[5].toFloat() else -1f
                val py = if (pressLike) p[6].toFloat() else -1f
                val dx = if (p.getOrNull(4) == "drag") p[7].toFloat() else 0f
                if (!only.containsMatchIn(p[1])) emptyList()
                else listOf(false, true).map { dark -> arrayOf<Any?>(p[1], p[0], p[2].toInt(), p[3].toInt(), px, py, dark, dx) }
            }
        }
    }
}
