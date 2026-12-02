package arc.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import arc.compose.components.ArcButton
import arc.compose.components.ArcButtonSize
import arc.compose.components.ArcButtonVariant
import arc.compose.components.ArcSegment
import arc.compose.components.ArcSegmentedControl
import arc.compose.components.ArcSwitch
import arc.compose.theme.ArcAccent
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import kotlinx.coroutines.delay

/** The gallery app: theme controls on top, then every ported component in its states. */
@Composable
fun GalleryApp() {
    var dark by remember { mutableStateOf(false) }
    var accent by remember { mutableStateOf(ArcAccent.Neutral) }
    ArcTheme(dark = dark, accent = accent) {
        Column(
            Modifier.fillMaxSize().background(ArcTheme.colors.background).verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(32.dp),
        ) {
            ArcText("Arc for Compose", style = ArcTheme.fonts.display(ArcTextSize.xxl))
            Section("Theme") {
                ArcSegmentedControl(
                    listOf(ArcSegment("light", "Light"), ArcSegment("dark", "Dark")),
                    if (dark) "dark" else "light", { dark = it == "dark" },
                )
                ArcSegmentedControl(
                    ArcAccent.entries.map { ArcSegment(it.name, it.name) }, accent.name, { accent = ArcAccent.valueOf(it) },
                    Modifier.widthIn(max = 360.dp),
                )
            }
            ButtonSection()
            SwitchSection()
            SegmentedSection()
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ArcText(title, style = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium), color = ArcTheme.colors.textMuted)
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ButtonSection() = Section("Button") {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        ArcButton("Primary", {})
        ArcButton("Secondary", {}, variant = ArcButtonVariant.Secondary)
        ArcButton("Ghost", {}, variant = ArcButtonVariant.Ghost)
        ArcButton("Delete", {}, variant = ArcButtonVariant.Danger)
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        ArcButton("Small", {}, size = ArcButtonSize.Sm, variant = ArcButtonVariant.Secondary)
        ArcButton("Medium", {}, size = ArcButtonSize.Md, variant = ArcButtonVariant.Secondary)
        ArcButton("Large", {}, size = ArcButtonSize.Lg, variant = ArcButtonVariant.Secondary)
        ArcButton("Disabled", {}, enabled = false)
        ArcButton("Disabled", {}, enabled = false, variant = ArcButtonVariant.Secondary)
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        CopyButton()
        SaveButton()
    }
}

/** Label morph: "Copy link" becomes "Copied" with a check, and the button springs to its new width. */
@Composable
fun CopyButton(copiedInitially: Boolean = false) {
    var copied by remember { mutableStateOf(copiedInitially) }
    LaunchedEffect(copied) { if (copied) { delay(1600); copied = false } }
    ArcButton(copied, { copied = true }, variant = ArcButtonVariant.Secondary) { done ->
        ArcIconView(if (done) ArcIcon.Check else ArcIcon.Copy)
        ArcText(if (done) "Copied" else "Copy link", maxLines = 1)
    }
}

/** Loading: the label fades out and the spinner scales in, then the label morphs to "Saved". */
@Composable
fun SaveButton() {
    var phase by remember { mutableStateOf(0) }
    LaunchedEffect(phase) {
        if (phase == 1) { delay(1400); phase = 2 }
        if (phase == 2) { delay(1600); phase = 0 }
    }
    ArcButton(if (phase == 2) "Saved" else "Save changes", { if (phase == 0) phase = 1 }, loading = phase == 1)
}

@Composable
fun SwitchSection() = Section("Switch") {
    var a by remember { mutableStateOf(true) }
    var b by remember { mutableStateOf(false) }
    ArcSwitch(a, { a = it }, label = "Email notifications")
    ArcSwitch(b, { b = it }, label = "Weekly digest")
    ArcSwitch(true, null, label = "Disabled", enabled = false)
}

@Composable
fun SegmentedSection() = Section("Segmented control") {
    var view by remember { mutableStateOf("week") }
    ArcSegmentedControl(listOf(ArcSegment("day", "Day"), ArcSegment("week", "Week"), ArcSegment("month", "Month"), ArcSegment("year", "Year")), view, { view = it })
    var tab by remember { mutableStateOf("overview") }
    ArcSegmentedControl(
        listOf("overview" to "Overview", "analytics" to "Analytics", "reports" to "Reports", "notifications" to "Notifications", "settings" to "Settings", "billing" to "Billing").map { ArcSegment(it.first, it.second) },
        tab, { tab = it }, Modifier.widthIn(max = 300.dp),
    )
}

/** The gallery without its theme controls, at the layout the renderers and the web reference share. */
@Composable
fun GalleryPageForShots() {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(32.dp)) {
            ArcText("Arc for Compose", style = ArcTheme.fonts.display(ArcTextSize.xxl))
            ButtonSection(); SwitchSection(); SegmentedSection()
        }
    }
}
