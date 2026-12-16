package arc.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import arc.compose.components.ArcButton
import arc.compose.components.ArcButtonVariant
import arc.compose.components.ArcSegment
import arc.compose.components.ArcSegmentedControl
import arc.compose.components.ArcSwitch
import arc.compose.components.fields.ArcInput
import arc.compose.components.fields.ArcPasswordField
import arc.compose.components.fields.ArcSearchField
import arc.compose.components.fields.ArcTextarea
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTheme

/**
 * The Compose half of the reference scenes in scenes.txt; web-reference/src/pages holds the same demos built from the
 * original React components. A page renders at rest; a scene receives `changed`, which flips at t = 0 of a capture.
 */
object ReferenceScenes {
    val pages: Map<String, @Composable () -> Unit> = mapOf(
        "gallery" to { GalleryPageForShots() },
        "fields" to { FieldsPage() },
        "display" to { DisplayPage() },
        "text" to { TextPage() },
        "dialog-open" to { DialogOpenPage() },
        "drawer-open" to { DrawerOpenPage() },
        "command-palette" to { CommandPalettePage() },
        "notifications" to { NotificationsPage() },
        "cookie-bar" to { CookiePage(false) },
        "cookie-panel" to { CookiePage(true) },
        "controls" to { ControlsPage() },
        "stepper" to { StepperPage() },
        "slider" to { SliderPage() },
        "rating" to { RatingPage() },
        "chips" to { ChipsPage() },
        "number" to { NumbersPage() },
        "themeswitch" to { ThemeSwitchPage() },
        "otp" to { OtpPage() },
        "hold" to { HoldPage() },
        "action" to { ActionPage() },
        "swap" to { SwapPage() },
        "iconmorph" to { IconMorphPage() },
        "buttongroup" to { ButtonGroupPage() },
        "confirm" to { ConfirmPage() },
        "morphselect" to { MorphSelectPage() },
        "expandingsearch" to { ExpandingSearchPage() },
        "expandingbuttongroup" to { ExpandingButtonGroupPage() },
        "floatingbuttongroup" to { FloatingButtonGroupPage() },
        "elasticslider" to { ElasticSliderPage() },
        "rulerslider" to { RulerSliderPage() },
        "rangehistogram" to { RangeHistogramPage() },
        "calendar" to { CalendarPage() },
        "datepicker" to { DatePickerPage() },
        "daterangepicker" to { DateRangePickerPage() },
        "timepicker" to { TimePickerPage() },
        "taginput" to { TagInputPage() },
        "multiselect" to { MultiSelectPage() },
        "combobox" to { ComboboxPage() },
        "moneyinput" to { MoneyInputPage() },
        "phoneinput" to { PhoneInputPage() },
        "scrubinput" to { ScrubInputPage() },
        "mentioninput" to { MentionInputPage() },
        "colorpicker" to { ColorPickerPage() },
        "shortcutrecorder" to { ShortcutRecorderPage() },
        "shortcutlist" to { ShortcutListPage() },
        "inlineedit" to { InlineEditPage() },
        "passwordstrength" to { PasswordStrengthPage() },
        "radiocards" to { RadioCardsPage() },
        "chapa-icons" to { ChapaIconsPage() },
        "chapa-menu-open" to { ChapaMenuBar(initiallyOpen = true) },
    )

    /** `alignTop` scenes sit at the top of the frame and fill its width, like the web demos that wrap them in a full-width box. */
    class Scene(val alignTop: Boolean = false, val content: @Composable (changed: Boolean) -> Unit)

    private val days = listOf(ArcSegment("day", "Day"), ArcSegment("week", "Week"), ArcSegment("month", "Month"), ArcSegment("year", "Year"))

    val scenes: Map<String, Scene> = mapOf(
        "segmented" to Scene { changed ->
            var v by remember { mutableStateOf("day") }
            ArcSegmentedControl(days, if (changed && v == "day") "year" else v, { v = it })
        },
        "switch" to Scene { changed -> ArcSwitch(changed, {}) },
        "switch-press" to Scene { var v by remember { mutableStateOf(false) }; ArcSwitch(v, { v = it }) },
        "button-morph" to Scene { changed ->
            ArcButton(changed, {}, variant = ArcButtonVariant.Secondary) { done ->
                ArcIconView(if (done) ArcIcon.Check else ArcIcon.Copy)
                ArcText(if (done) "Copied" else "Copy link", maxLines = 1)
            }
        },
        "button-press" to Scene { ArcButton("Continue", {}) },
        "button-loading" to Scene { changed -> ArcButton("Save changes", {}, loading = changed) },
        "field-error" to Scene(alignTop = true) { changed ->
            var v by remember { mutableStateOf("ab") }
            ArcInput(v, { v = it }, "Username", Modifier.fillMaxWidth(), error = if (changed) "Use at least 3 characters." else null)
        },
        "field-count" to Scene(alignTop = true) { changed ->
            var v by remember { mutableStateOf("") }
            ArcTextarea(v, { v = it }, "Message", Modifier.fillMaxWidth(), description = if (changed) "128 characters left" else "12 characters left")
        },
        "search-clear" to Scene(alignTop = true) { changed ->
            ArcSearchField(if (changed) "button" else "", {}, "Search", Modifier.fillMaxWidth(), placeholder = "Search components")
        },
        "password-toggle" to Scene(alignTop = true) {
            var v by remember { mutableStateOf("hunter2secret") }
            ArcPasswordField(v, { v = it }, "Password", Modifier.fillMaxWidth())
        },
    ) + DisplayScenes + TextScenes + OverlayScenes + ControlScenes + ChapaScenes

    /** Frames a scene the way the web stage does: centred, or full width at the top. */
    @Composable
    fun Stage(scene: Scene, changed: Boolean) {
        Box(Modifier.fillMaxSize().background(ArcTheme.colors.background), contentAlignment = if (scene.alignTop) Alignment.TopStart else Alignment.Center) {
            // Like the web stage, content taller than the frame overflows it instead of being squeezed.
            Box(Modifier.wrapContentHeight(align = if (scene.alignTop) Alignment.Top else Alignment.CenterVertically, unbounded = true)) { scene.content(changed) }
        }
    }
}

@Composable
fun FieldsPage() {
    Column(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        var email by remember { mutableStateOf("") }
        ArcInput(email, { email = it }, "Email", Modifier.fillMaxWidth(), placeholder = "you@example.com", description = "We never share your email.")
        var user by remember { mutableStateOf("ab") }
        ArcInput(user, { user = it }, "Username", Modifier.fillMaxWidth(), error = "Use at least 3 characters.")
        ArcInput("Read only", {}, "Disabled", Modifier.fillMaxWidth(), enabled = false)
        var message by remember { mutableStateOf("") }
        ArcTextarea(message, { message = it }, "Message", Modifier.fillMaxWidth(), placeholder = "Write something…", description = "Up to 500 characters.")
        var search by remember { mutableStateOf("") }
        ArcSearchField(search, { search = it }, "Search", Modifier.fillMaxWidth(), placeholder = "Search components")
        var filled by remember { mutableStateOf("button") }
        ArcSearchField(filled, { filled = it }, "Search", Modifier.fillMaxWidth())
        var pw by remember { mutableStateOf("hunter2secret") }
        ArcPasswordField(pw, { pw = it }, "Password", Modifier.fillMaxWidth(), description = "At least 8 characters.")
    }
}
