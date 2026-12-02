package arc.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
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
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.Color
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Surface
import java.io.File

private const val SCALE = 2f
private val FRAMES_MS = listOf(0, 40, 80, 120, 160, 200, 240, 320, 400, 560)

/** Headless renders: full gallery pages plus filmstrips of each animation, sampled at fixed times on the frame clock. */
fun main(args: Array<String>) {
    val out = File(args.firstOrNull() ?: "build/shots").apply { mkdirs() }

    for (dark in listOf(false, true)) {
        val scene = scene(420, 1120) { GalleryPage(dark) }
        scene.render(0); scene.render(16_000_000)
        save(scene.render(32_000_000), File(out, "gallery-${if (dark) "dark" else "light"}.png"))
        scene.close()
    }

    for (dark in listOf(false, true)) {
        val suffix = if (dark) "dark" else "light"

        // Segmented control: the highlight travels Day → Year on the morph spring.
        val segment = mutableStateOf("day")
        filmstrip(File(out, "segmented-$suffix.png"), 340, 64, dark, change = { segment.value = "year" }) {
            ArcSegmentedControl(listOf(ArcSegment("day", "Day"), ArcSegment("week", "Week"), ArcSegment("month", "Month"), ArcSegment("year", "Year")), segment.value, { segment.value = it })
        }

        // Switch, changed without a press: glide plus the 1 → 1.16 → 1 squash.
        val on = mutableStateOf(false)
        filmstrip(File(out, "switch-$suffix.png"), 120, 56, dark, change = { on.value = true }) { ArcSwitch(on.value, { on.value = it }) }

        // Switch, held then released: the thumb stretches toward the far side, then travels.
        val held = mutableStateOf(false)
        filmstrip(File(out, "switch-press-$suffix.png"), 120, 56, dark, pointer = Offset(60f, 28f), releaseAtMs = 160) { ArcSwitch(held.value, { held.value = it }) }

        // Button label morph: "Copy link" → "Copied" with the slot springing to the new width.
        val copied = mutableStateOf(false)
        filmstrip(File(out, "button-morph-$suffix.png"), 200, 64, dark, change = { copied.value = true }) {
            ArcButton(copied.value, {}, variant = ArcButtonVariant.Secondary) { done ->
                ArcIconView(if (done) ArcIcon.Check else ArcIcon.Copy)
                ArcText(if (done) "Copied" else "Copy link", maxLines = 1)
            }
        }

        // Button press: scale to .97 in 120ms, spring back after release.
        filmstrip(File(out, "button-press-$suffix.png"), 200, 64, dark, pointer = Offset(100f, 32f), releaseAtMs = 160) { ArcButton("Continue", {}) }

        // Button loading: label fades, spinner scales in.
        val loading = mutableStateOf(false)
        filmstrip(File(out, "button-loading-$suffix.png"), 200, 64, dark, change = { loading.value = true }) { ArcButton("Save changes", {}, loading = loading.value) }
    }
    println("Shots written to ${out.absolutePath}")
}

@Composable
private fun GalleryPage(dark: Boolean) = ArcTheme(dark = dark, reducedMotion = false) {
    Box(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp)) {
        androidx.compose.foundation.layout.Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(32.dp)) {
            ArcText("Arc for Compose", style = ArcTheme.fonts.display(arc.compose.theme.ArcTextSize.xxl))
            ButtonSection(); SwitchSection(); SegmentedSection()
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
private fun scene(widthDp: Int, heightDp: Int, content: @Composable () -> Unit) =
    ImageComposeScene((widthDp * SCALE).toInt(), (heightDp * SCALE).toInt(), Density(SCALE), Dispatchers.Unconfined, content)

/** Renders [content] at rest, applies [change] (or presses at [pointer]) at t = 0, and samples [FRAMES_MS] into one strip. */
@OptIn(ExperimentalComposeUiApi::class)
private fun filmstrip(
    file: File, widthDp: Int, heightDp: Int, dark: Boolean,
    change: (() -> Unit)? = null, pointer: Offset? = null, releaseAtMs: Int? = null,
    content: @Composable () -> Unit,
) {
    val scene = scene(widthDp, heightDp) {
        ArcTheme(dark = dark, reducedMotion = false) {
            Box(Modifier.fillMaxSize().background(ArcTheme.colors.background), contentAlignment = Alignment.Center) { content() }
        }
    }
    val base = 1_000_000_000L
    // Settle at rest.
    var t = 0L
    while (t <= base) { scene.render(t); t += 16_000_000 }
    change?.invoke()
    val px = pointer?.let { Offset(it.x * SCALE, it.y * SCALE) }
    if (px != null) {
        scene.sendPointerEvent(PointerEventType.Enter, px, timeMillis = base / 1_000_000)
        scene.sendPointerEvent(PointerEventType.Press, px, timeMillis = base / 1_000_000)
    }
    var released = false
    val frames = mutableListOf<Image>()
    var ms = 0
    val last = FRAMES_MS.last()
    while (ms <= last) {
        if (px != null && !released && releaseAtMs != null && ms >= releaseAtMs) {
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

private fun save(image: Image, file: File) {
    file.writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
}

@Suppress("unused")
private fun <T> MutableState<T>.set(v: T) { value = v }
