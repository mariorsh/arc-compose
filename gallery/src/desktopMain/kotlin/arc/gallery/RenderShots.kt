package arc.gallery

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import arc.compose.theme.ArcTheme
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.Color
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Surface
import java.io.File

private const val SCALE = 2f
private val FRAMES_MS = listOf(0, 40, 80, 120, 160, 200, 240, 320, 400, 560)

/** One line of scenes.txt. */
class SceneSpec(val kind: String, val name: String, val width: Int, val height: Int, val press: Offset?, val hover: Offset? = null, val context: Offset? = null, val drag: Offset? = null, val dragDx: Float = 0f)

fun readScenes(file: File): List<SceneSpec> = file.readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.map { line ->
    val p = line.split(Regex("\\s+"))
    val at = if (p.size >= 7) Offset(p[5].toFloat(), p[6].toFloat()) else null
    SceneSpec(p[0], p[1], p[2].toInt(), p[3].toInt(), if (p.getOrNull(4) == "press") at else null, if (p.getOrNull(4) == "hover") at else null, if (p.getOrNull(4) == "context") at else null,
        if (p.getOrNull(4) == "drag") at else null, p.getOrNull(7)?.toFloat() ?: 0f)
}

/** Headless desktop renders of every page and scene in scenes.txt. Args: <out dir> <scenes.txt> [name filter regex]. */
fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    val filter = Regex(args.getOrElse(2) { "." })
    val specs = readScenes(File(args[1])).filter { filter.containsMatchIn(it.name) }
    for (dark in listOf(false, true)) {
        val suffix = if (dark) "dark" else "light"
        for (spec in specs) {
            if (spec.kind == "page") {
                val page = ReferenceScenes.pages[spec.name] ?: continue
                val scene = scene(spec.width, spec.height) { ArcTheme(dark = dark, reducedMotion = false) { page() } }
                var t = 0L
                while (t <= 600_000_000L) { scene.render(t); t += 16_000_000 }
                save(scene.render(t), File(out, "${spec.name}-$suffix.png"))
                scene.close()
            } else {
                val s = ReferenceScenes.scenes[spec.name] ?: continue
                filmstrip(File(out, "${spec.name}-$suffix.png"), spec, dark, s)
            }
        }
    }
    println("Shots written to ${out.absolutePath}")
}

@OptIn(ExperimentalComposeUiApi::class)
private fun scene(widthDp: Int, heightDp: Int, content: @androidx.compose.runtime.Composable () -> Unit) =
    ImageComposeScene((widthDp * SCALE).toInt(), (heightDp * SCALE).toInt(), Density(SCALE), Dispatchers.Unconfined, content)

/** Renders the scene at rest, flips `changed` (or presses) at t = 0, and samples FRAMES_MS into one strip. */
@OptIn(ExperimentalComposeUiApi::class)
private fun filmstrip(file: File, spec: SceneSpec, dark: Boolean, s: ReferenceScenes.Scene) {
    val changed = mutableStateOf(false)
    val scene = scene(spec.width, spec.height) { ArcTheme(dark = dark, reducedMotion = false) { ReferenceScenes.Stage(s, changed.value) } }
    val base = 1_000_000_000L
    var t = 0L
    val px = (spec.press ?: spec.drag)?.let { Offset(it.x * SCALE, it.y * SCALE) }
    val drag = spec.drag != null
    // Like the web capture, the pointer arrives 300ms before the press, so hover states have settled.
    val approach = base - 300_000_000L
    while (t <= base) {
        if (px != null && t >= approach && t - 16_000_000 < approach) {
            // The pointer arrives with a real movement, as Playwright's mouse.move does, so move handlers see it.
            scene.sendPointerEvent(PointerEventType.Enter, px - Offset(SCALE, 0f), timeMillis = t / 1_000_000)
            scene.sendPointerEvent(PointerEventType.Move, px, timeMillis = t / 1_000_000)
        }
        scene.render(t); t += 16_000_000
    }
    if (px != null) {
        scene.sendPointerEvent(PointerEventType.Press, px, timeMillis = base / 1_000_000)
    } else if (spec.context != null) {
        val h = Offset(spec.context.x * SCALE, spec.context.y * SCALE)
        val t0 = base / 1_000_000
        scene.sendPointerEvent(PointerEventType.Enter, h, timeMillis = t0)
        scene.sendPointerEvent(PointerEventType.Press, h, timeMillis = t0, buttons = androidx.compose.ui.input.pointer.PointerButtons(isSecondaryPressed = true), button = androidx.compose.ui.input.pointer.PointerButton.Secondary)
        scene.sendPointerEvent(PointerEventType.Release, h, timeMillis = t0, button = androidx.compose.ui.input.pointer.PointerButton.Secondary)
    } else if (spec.hover != null) {
        val h = Offset(spec.hover.x * SCALE, spec.hover.y * SCALE)
        scene.sendPointerEvent(PointerEventType.Enter, h - Offset(SCALE, 0f), timeMillis = base / 1_000_000)
        scene.sendPointerEvent(PointerEventType.Move, h, timeMillis = base / 1_000_000)
    } else changed.value = true
    var released = false
    val frames = mutableListOf<Image>()
    var ms = 0
    while (ms <= FRAMES_MS.last()) {
        // A drag moves in 8ms steps to dx by 160ms and releases at 240ms.
        if (drag && px != null && ms in 8..160) scene.sendPointerEvent(PointerEventType.Move, px + Offset(spec.dragDx * SCALE * ms / 160f, 0f), timeMillis = base / 1_000_000 + ms)
        if (drag && px != null && !released && ms >= 240) {
            scene.sendPointerEvent(PointerEventType.Release, px + Offset(spec.dragDx * SCALE, 0f), timeMillis = base / 1_000_000 + ms)
            released = true
        }
        if (!drag && px != null && !released && ms >= 160) {
            scene.sendPointerEvent(PointerEventType.Release, px, timeMillis = base / 1_000_000 + ms)
            released = true
        }
        val image = scene.render(base + ms * 1_000_000L)
        if (ms in FRAMES_MS) frames += image
        ms += 8
    }
    scene.close()
    val w = frames.first().width
    val h = frames.first().height
    val surface = Surface.makeRasterN32Premul(w, h * frames.size + (frames.size - 1) * 2)
    surface.canvas.clear(if (dark) Color.makeRGB(60, 60, 60) else Color.makeRGB(220, 220, 220))
    frames.forEachIndexed { i, img -> surface.canvas.drawImage(img, 0f, (i * (h + 2)).toFloat()) }
    save(surface.makeImageSnapshot(), file)
}

private fun save(image: Image, file: File) = file.writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
