package arc.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import arc.compose.components.ArcShortcutRecorder
import arc.compose.components.ArcPasswordStrength
import arc.compose.components.ArcRadioCardOption
import arc.compose.components.ArcRadioCards
import arc.compose.components.ArcRadioCardsLayout
import arc.compose.components.ArcInlineEdit
import arc.compose.components.ArcInlineEditController
import arc.compose.components.ArcInlineEditVariant
import arc.compose.components.ArcShortcutRecorderController
import arc.compose.components.ArcShortcutKeys
import arc.compose.components.ArcShortcutList
import arc.compose.components.ArcShortcutListGroup
import arc.compose.components.ArcShortcutListItem
import arc.compose.components.ArcShortcutPlatform
import arc.compose.components.ArcKbdSize
import arc.compose.components.ArcKeyStroke
import androidx.compose.runtime.LaunchedEffect
import arc.compose.components.ArcBillingOption
import arc.compose.components.ArcBillingPrice
import arc.compose.components.ArcBillingSize
import arc.compose.components.ArcBillingToggle
import arc.compose.components.ArcTab
import arc.compose.components.ArcMultiSelect
import arc.compose.components.ArcPhoneInput
import arc.compose.components.ArcScrubInput
import arc.compose.components.ArcMentionInput
import arc.compose.components.ArcColorPicker
import arc.compose.components.ArcColorSwatch
import arc.compose.components.ArcMentionPerson
import arc.compose.components.ArcMentionChannel
import arc.compose.components.ArcMentionValue
import arc.compose.components.ArcMention
import arc.compose.components.ArcMentionKind
import arc.compose.components.ArcScrubInputSize
import arc.compose.components.ArcMoneyInput
import arc.compose.components.ArcCombobox
import arc.compose.components.ArcComboboxOption
import arc.compose.components.ArcMultiSelectOption
import arc.compose.components.fields.ArcTagInput
import arc.compose.components.ArcTimePicker
import arc.compose.components.ArcDateRangePicker
import arc.compose.components.ArcDateRange
import arc.compose.components.ArcDateRangePreset
import arc.compose.components.defaultDateRangePresets
import arc.compose.components.ArcDatePicker
import arc.compose.components.ArcCalendar
import arc.compose.components.weekday
import kotlinx.datetime.LocalDate
import arc.compose.components.ArcRangeHistogramSlider
import arc.compose.components.ArcRulerSlider
import arc.compose.components.ArcElasticSlider
import arc.compose.components.ArcElasticSliderMark
import arc.compose.components.ArcFloatingButtonGroup
import arc.compose.components.ArcFloatingButtonGroupAction as FbgA
import arc.compose.components.ArcFloatingButtonGroupSeparator
import arc.compose.components.ArcFloatingButtonGroupSize
import arc.compose.components.ArcFloatingButtonGroupVariant
import arc.compose.components.ArcFloatingButtonGroupOrientation
import arc.compose.components.ArcExpandingButtonGroup
import arc.compose.components.ArcExpandingButtonGroupItem
import arc.compose.components.ArcExpandingButtonGroupSize
import arc.compose.components.ArcExpandingButtonGroupTone
import arc.compose.components.ArcExpandingSearch
import arc.compose.components.ArcExpandingSearchItem
import arc.compose.components.ArcExpandingSearchAnchor
import arc.compose.components.ArcMorphSelect
import arc.compose.components.ArcMorphSelectOption
import arc.compose.components.ArcMorphSelectGroup
import arc.compose.components.ArcConfirmMorph
import arc.compose.components.ArcConfirmMorphState
import arc.compose.components.ArcConfirmMode
import arc.compose.components.ArcConfirmTone
import arc.compose.components.ArcButtonGroup
import arc.compose.components.ArcButtonGroupItem
import arc.compose.components.ArcButtonGroupMenu
import arc.compose.components.ArcButtonGroupVariant
import arc.compose.components.ArcButtonGroupSize
import arc.compose.components.ArcButtonGroupOrientation
import arc.compose.components.ArcIconMorph
import arc.compose.components.ArcIconMorphName
import arc.compose.components.ArcActionSwap
import arc.compose.components.ArcActionSwapState
import arc.compose.components.ArcActionSwapTone
import arc.compose.components.ArcActionSwapSize
import arc.compose.components.ArcActionButton
import arc.compose.motion.frameDelay
import arc.compose.components.ArcHoldToConfirm
import arc.compose.components.ArcHoldTone
import arc.compose.components.ArcOtpInput
import arc.compose.components.ArcThemeSwitch
import arc.compose.components.ArcThemeSwitchVariant
import arc.compose.components.ArcNumberField
import arc.compose.components.ArcNumberFieldSize
import arc.compose.components.ArcChipGroup
import arc.compose.components.ArcChipOption
import arc.compose.components.ArcRating
import arc.compose.components.ArcRatingSize
import arc.compose.components.ArcSlider
import arc.compose.components.ArcRangeSlider
import arc.compose.components.ArcSliderMark
import arc.compose.components.formatEnUs
import arc.compose.components.ArcStep
import arc.compose.components.ArcStepper
import arc.compose.components.ArcStepperOrientation
import arc.compose.components.ArcCopyButton
import arc.compose.components.ArcCopyVariant
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import arc.compose.components.ArcTabs
import arc.compose.components.ArcToggleGroup
import arc.compose.components.ArcToggleGroupMultiple
import arc.compose.components.ArcToggleGroupSize
import arc.compose.components.ArcToggleOption
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTheme

private val tabList = listOf("overview" to "Overview", "analytics" to "Analytics", "reports" to "Reports", "notifications" to "Notifications", "settings" to "Settings").map { ArcTab(it.first, it.second) }
private val panels = mapOf(
    "overview" to "A quick look at this week: traffic is up and two deploys shipped.",
    "analytics" to "Sessions, conversion and retention, broken down by source. Updated every hour from the warehouse, with the last 90 days kept at full resolution.",
    "reports" to "Scheduled exports land here.",
    "notifications" to "Choose what reaches your inbox.",
    "settings" to "Workspace name, members and billing.",
)
private val billing = listOf(ArcBillingOption("monthly", "Monthly"), ArcBillingOption("yearly", "Yearly", badge = "Save 20%", activeBadge = "You save \$48"))
private val ranges = listOf("Day", "Week", "Month").map { ArcToggleOption(it.lowercase(), text = it) }
private val formats = listOf("bold" to ArcIcon.Bold, "italic" to ArcIcon.Italic, "underline" to ArcIcon.Underline, "strike" to ArcIcon.Strikethrough, "code" to ArcIcon.Code)
    .map { ArcToggleOption(it.first, icon = it.second, label = it.first) }

@Composable
private fun TabsDemo(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    ArcTabs(tabList, value, onValueChange, modifier) { ArcText(panels.getValue(it)) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ControlsPage() {
    Column(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {
        var tab by remember { mutableStateOf("overview") }
        TabsDemo(tab, { tab = it }, Modifier.widthIn(max = 520.dp))
        var tab2 by remember { mutableStateOf("settings") }
        TabsDemo(tab2, { tab2 = it }, Modifier.widthIn(max = 300.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            var range by remember { mutableStateOf("week") }
            ArcToggleGroup(ranges, range, { range = it })
            var one by remember { mutableStateOf("italic") }
            ArcToggleGroup(formats, one, { one = it }, size = ArcToggleGroupSize.Sm)
            var fmt by remember { mutableStateOf(listOf("bold", "italic", "code")) }
            ArcToggleGroupMultiple(formats, fmt, { fmt = it })
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            var plan by remember { mutableStateOf("yearly") }
            ArcBillingToggle(plan, { plan = it }, options = billing)
            var plan2 by remember { mutableStateOf("monthly") }
            ArcBillingToggle(plan2, { plan2 = it }, size = ArcBillingSize.Lg)
        }
        ArcBillingPrice(19.0, was = 24.0, period = "per month, billed yearly")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            ArcCopyButton("x", label = "Copy link", copy = { true })
            ArcCopyButton("x", label = "Copy model id", variant = ArcCopyVariant.Plain, copy = { true })
            ArcCopyButton("x", iconOnly = true, copy = { true })
            ArcCopyButton("x", disabled = true, copy = { true })
        }
    }
}

private val steps = listOf(ArcStep("account", "Account", "Name and email"), ArcStep("team", "Team", "Invite people"), ArcStep("plan", "Plan", "Pick a tier"), ArcStep("done", "Launch", "Go live"))
private val stepsErr = steps.mapIndexed { i, s -> if (i == 2) s.copy(error = "Card was declined. Try another one.") else s }

@Composable
fun StepperPage() {
    Column(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp), verticalArrangement = Arrangement.spacedBy(32.dp)) {
        ArcStepper(steps, 2, Modifier.width(640.dp))
        ArcStepper(steps, 1, Modifier.width(360.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(48.dp)) {
            ArcStepper(stepsErr, 2, Modifier.width(260.dp), orientation = ArcStepperOrientation.Vertical)
            ArcStepper(steps, 4, orientation = ArcStepperOrientation.Vertical, compact = true)
        }
    }
}

private val money: (Float) -> String = { "\$" + formatEnUs(it, 0) }

@Composable
fun SliderPage() {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(ArcTheme.colors.background)) { Column(Modifier.width(420.dp).padding(24.dp), verticalArrangement = Arrangement.spacedBy(32.dp)) {
        var a by remember { mutableStateOf(40f) }
        ArcSlider("Volume", a, { a = it })
        var b by remember { mutableStateOf(200f to 800f) }
        ArcRangeSlider("Price", b, { b = it }, min = 0f, max = 1000f, step = 10f, format = money, marks = listOf(250f, 500f, 750f).map { ArcSliderMark(it) })
        var c by remember { mutableStateOf(50f) }
        ArcSlider("Quality", c, { c = it }, step = 25f, marks = listOf(ArcSliderMark(0f, "Low"), ArcSliderMark(25f, "25"), ArcSliderMark(50f, "Medium"), ArcSliderMark(75f, "75"), ArcSliderMark(100f, "High")))
        ArcSlider("Disabled", 30f, {}, disabled = true)
    } }
}

@Composable
fun RatingPage() {
    Column(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {
        var a by remember { mutableStateOf(4f) }
        ArcRating("Overall", a, { a = it })
        var b by remember { mutableStateOf(0f) }
        ArcRating("Delivery", b, { b = it }, size = ArcRatingSize.Sm, description = "Tap a star to rate.")
        var c by remember { mutableStateOf(3.5f) }
        ArcRating("Half stars", c, { c = it }, size = ArcRatingSize.Lg, allowHalf = true)
        ArcRating("Read only", 2f, {}, readOnly = true)
        ArcRating("Disabled", 3f, {}, disabled = true)
    }
}

private val topics = listOf("Design", "Engineering", "Product", "Marketing", "Sales", "Research", "Support", "Operations", "Finance", "Legal").map { ArcChipOption(it.lowercase(), it) }
private val chipSizes = listOf("XS", "S", "M", "L", "XL").map { ArcChipOption(it, it) }

@Composable
fun ChipsPage() {
    Column(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp)) {
        Column(Modifier.width(372.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {
            var a by remember { mutableStateOf(listOf("design", "product")) }
            ArcChipGroup(topics.take(6), a, { a = it }, "Topics")
            var b by remember { mutableStateOf(listOf("M")) }
            ArcChipGroup(chipSizes, b, { b = it }, "Size", multiple = false)
            var c by remember { mutableStateOf(listOf("research")) }
            ArcChipGroup(topics, c, { c = it }, "Teams", maxVisible = 4)
        }
    }
}

private val seats: (Double) -> String = { if (it == 1.0) " seat" else " seats" }
private val dollar: (Double) -> String = { "$" }

@Composable
fun NumbersPage() {
    Column(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        var a by remember { mutableStateOf(3.0) }
        ArcNumberField("Seats", a, { a = it }, min = 1.0, max = 10.0, suffix = seats, description = "Billed per seat each month.")
        var b by remember { mutableStateOf(1250.0) }
        ArcNumberField("Budget", b, { b = it }, step = 50.0, prefix = dollar, scrub = true, size = ArcNumberFieldSize.Lg)
        var c by remember { mutableStateOf(2.5) }
        ArcNumberField("Ratio", c, { c = it }, step = 0.5, max = 5.0, size = ArcNumberFieldSize.Sm)
        ArcNumberField("Disabled", 4.0, {}, disabled = true)
    }
}

@Composable
fun ThemeSwitchPage() {
    Column(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { ArcThemeSwitch(false, { _, _ -> }); ArcThemeSwitch(true, { _, _ -> }) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ArcThemeSwitch(false, { _, _ -> }, iconOnly = true); ArcThemeSwitch(true, { _, _ -> }, iconOnly = true)
            ArcThemeSwitch(true, { _, _ -> }, variant = ArcThemeSwitchVariant.Eclipse, iconOnly = true); ArcThemeSwitch(true, { _, _ -> }, variant = ArcThemeSwitchVariant.Rise, iconOnly = true)
        }
    }
}

@Composable
fun OtpPage() {
    Column(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        var a by remember { mutableStateOf("") }
        ArcOtpInput(a, { a = it }, "Verification code", description = "We sent a code to your phone.")
        var b by remember { mutableStateOf("4821") }
        ArcOtpInput(b, { b = it }, "Partial")
        ArcOtpInput("123456", {}, "Rejected", error = "That code has expired.")
        ArcOtpInput("12", {}, "Disabled", length = 4, disabled = true)
    }
}

@Composable
fun HoldPage() {
    Column(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ArcHoldToConfirm("Hold to delete project", {})
        ArcHoldToConfirm("Hold to revoke access", {}, tone = ArcHoldTone.Danger)
        ArcHoldToConfirm("Hold to publish", {}, tone = ArcHoldTone.Neutral)
        ArcHoldToConfirm("Hold to delete project", {}, confirmedLabel = "Deleted", confirmed = true)
        ArcHoldToConfirm("Hold to archive", {}, disabled = true)
    }
}

@Composable
fun ActionPage() {
    Column(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ArcActionButton("Save changes", { frameDelay(800) })
        ArcActionButton("Publish", { frameDelay(800) }, successLabel = "Published", pendingLabel = "Publishing")
        ArcActionButton("Save changes", { frameDelay(800) }, disabled = true)
    }
}

private val follow = listOf(ArcActionSwapState("follow", "Follow", ArcIcon.Plus), ArcActionSwapState("following", "Following", ArcIcon.Check, ArcActionSwapTone.Success))
private val send = listOf(ArcActionSwapState("send", "Send invite", ArcIcon.Mail, ArcActionSwapTone.Accent), ArcActionSwapState("sent", "Sent", ArcIcon.Check, ArcActionSwapTone.Success))

@Composable
fun SwapPage() {
    Column(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ArcActionSwap(follow)
        ArcActionSwap(follow, value = "following")
        ArcActionSwap(send, size = ArcActionSwapSize.Sm)
        ArcActionSwap(listOf(ArcActionSwapState("a", "Archive", tone = ArcActionSwapTone.Quiet), ArcActionSwapState("b", "Archived", tone = ArcActionSwapTone.Warning)), size = ArcActionSwapSize.Lg)
    }
}

@Composable
private fun MorphRow(on: Boolean) = Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) { ArcIconMorphName.entries.forEach { ArcIconMorph(it, on, size = 32.dp) } }

@Composable
fun IconMorphPage() {
    Column(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) { MorphRow(false); MorphRow(true) }
}

private val bgMenu = ArcButtonGroupMenu("More actions", listOf(
    arc.compose.overlay.ArcMenuItem("Duplicate", icon = ArcIcon.Copy), arc.compose.overlay.ArcMenuItem("Archive", icon = ArcIcon.Archive),
    arc.compose.overlay.ArcMenuItem("Delete", icon = ArcIcon.Trash2, destructive = true),
))
private fun bgDoc(changed: Boolean) = listOf(
    ArcButtonGroupItem("edit", "Edit", ArcIcon.Pencil),
    ArcButtonGroupItem("link", if (changed) "Copied" else "Copy link", if (changed) ArcIcon.Check else ArcIcon.Link, reserve = listOf("Copied")),
    ArcButtonGroupItem("export", if (changed) "Exported as PDF" else "Export", ArcIcon.Download),
)

@Composable
fun ButtonGroupPage() {
    Column(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ArcButtonGroup(bgDoc(false), "Document", menu = bgMenu)
        ArcButtonGroup(listOf(ArcButtonGroupItem("save", "Save"), ArcButtonGroupItem("preview", "Preview"), ArcButtonGroupItem("share", "Share")), "Publish", variant = ArcButtonGroupVariant.Solid, menu = bgMenu)
        ArcButtonGroup(listOf(ArcButtonGroupItem("b", "Bold", ArcIcon.Bold, iconOnly = true), ArcButtonGroupItem("i", "Italic", ArcIcon.Italic, iconOnly = true), ArcButtonGroupItem("u", "Underline", ArcIcon.Underline, iconOnly = true)), "Format", size = ArcButtonGroupSize.Sm)
        ArcButtonGroup(listOf(ArcButtonGroupItem("undo", "Undo", ArcIcon.Undo2), ArcButtonGroupItem("redo", "Redo", ArcIcon.Redo2, disabled = true)), "History", size = ArcButtonGroupSize.Sm)
        ArcButtonGroup(listOf(ArcButtonGroupItem("edit", "Edit", ArcIcon.Pencil), ArcButtonGroupItem("dup", "Duplicate", ArcIcon.Copy), ArcButtonGroupItem("del", "Delete", ArcIcon.Trash2)), "Item", orientation = ArcButtonGroupOrientation.Vertical)
        ArcButtonGroup(listOf(ArcButtonGroupItem("a", "Previous"), ArcButtonGroupItem("b", "Next")), "Off", disabled = true)
    }
}

@Composable
fun ConfirmPage() {
    Column(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ArcConfirmMorph("Delete project", icon = ArcIcon.Trash2, confirmTimeoutMs = 0, resultTimeoutMs = 0)
        ArcConfirmMorph("Delete project", prompt = "Delete 3 files?", defaultState = ArcConfirmMorphState.Confirming, confirmTimeoutMs = 0, resultTimeoutMs = 0)
        ArcConfirmMorph("Archive", tone = ArcConfirmTone.Neutral, confirmLabel = "Archive", defaultState = ArcConfirmMorphState.Confirming, confirmTimeoutMs = 0, resultTimeoutMs = 0)
        ArcConfirmMorph("Delete project", defaultState = ArcConfirmMorphState.Done, onUndo = {}, confirmTimeoutMs = 0, resultTimeoutMs = 0)
        ArcConfirmMorph("Delete project", defaultState = ArcConfirmMorphState.Error, confirmTimeoutMs = 0, resultTimeoutMs = 0)
        ArcConfirmMorph("Delete project", icon = ArcIcon.Trash2, disabled = true, confirmTimeoutMs = 0, resultTimeoutMs = 0)
    }
}

private val msTz = listOf(
    ArcMorphSelectOption("lisbon", "Lisbon", meta = "UTC+0"), ArcMorphSelectOption("zurich", "Zurich", meta = "UTC+1"),
    ArcMorphSelectOption("athens", "Athens", meta = "UTC+2"), ArcMorphSelectOption("dubai", "Dubai", meta = "UTC+4"), ArcMorphSelectOption("tokyo", "Tokyo", meta = "UTC+9"),
)
private val msStatus = listOf(
    ArcMorphSelectOption("backlog", "Backlog", ArcIcon.CircleDashed), ArcMorphSelectOption("todo", "Todo", ArcIcon.Clock),
    ArcMorphSelectOption("progress", "In progress", ArcIcon.CircleDot), ArcMorphSelectOption("done", "Done", ArcIcon.CircleCheck),
    ArcMorphSelectOption("cancelled", "Cancelled", ArcIcon.CircleX, disabled = true),
)
private val msGroups = listOf(
    ArcMorphSelectGroup("Europe", listOf(ArcMorphSelectOption("lisbon", "Lisbon"), ArcMorphSelectOption("zurich", "Zurich"))),
    ArcMorphSelectGroup("Asia", listOf(ArcMorphSelectOption("dubai", "Dubai"), ArcMorphSelectOption("tokyo", "Tokyo"))),
)
private val msCities = listOf("Amsterdam", "Berlin", "Copenhagen", "Dublin", "Helsinki", "Lisbon", "Madrid", "Oslo", "Paris", "Rome", "Vienna", "Zurich").map { ArcMorphSelectOption(it.lowercase(), it) }

@Composable
private fun MsTop(content: @Composable () -> Unit) = androidx.compose.foundation.layout.Box(Modifier.padding(24.dp)) { content() }

@Composable
fun MorphSelectPage() {
    Column(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        ArcMorphSelect("Timezone", msTz, defaultValue = "lisbon")
        ArcMorphSelect("Status", msStatus, defaultValue = "progress")
        ArcMorphSelect("Region", msGroups)
        ArcMorphSelect("City", msCities, defaultValue = "oslo", disabled = true)
    }
}

private val esItems = listOf(
    ArcExpandingSearchItem("design", "Design review", "Doc · Edited 2h ago", "Docs", ArcIcon.FileText),
    ArcExpandingSearchItem("deploy", "Deploy checklist", "Doc · Mara", "Docs", ArcIcon.FileText),
    ArcExpandingSearchItem("roadmap", "Roadmap 2026", "Doc", "Docs", ArcIcon.FileText),
    ArcExpandingSearchItem("dev", "Developer portal", "Project · 12 members", "Projects", ArcIcon.Folder),
    ArcExpandingSearchItem("desk", "Help desk", "Project", "Projects", ArcIcon.Folder),
    ArcExpandingSearchItem("redesign", "Website redesign", "Project · 5 members", "Projects", ArcIcon.Folder),
    ArcExpandingSearchItem("dana", "Dana Reyes", "Person · Design", "People", ArcIcon.Users),
    ArcExpandingSearchItem("devon", "Devon Hale", "Person · Engineering", "People", ArcIcon.Users),
)
private val esRecent = listOf(esItems[0], esItems[3], esItems[6])

@Composable
private fun EsOpen(query: String) = ArcExpandingSearch("Search projects and docs", esItems, suggestions = esRecent, query = query, defaultExpanded = true)

@Composable
private fun EsLane(content: @Composable () -> Unit) = androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().padding(24.dp)) { content() }

@Composable
fun ExpandingSearchPage() {
    Column(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        ArcExpandingSearch("Search projects and docs", esItems, suggestions = esRecent)
        ArcExpandingSearch("Search people", esItems, anchor = ArcExpandingSearchAnchor.Start)
        EsOpen("desk")
    }
}

private fun ebgItems(disabled: Boolean = false) = listOf(
    ArcExpandingButtonGroupItem("edit", "Edit", ArcIcon.Pencil),
    ArcExpandingButtonGroupItem("copy", "Copy", ArcIcon.Copy, doneLabel = "Copied"),
    ArcExpandingButtonGroupItem("archive", "Archive", ArcIcon.Archive, doneLabel = "Archived", disabled = disabled),
    ArcExpandingButtonGroupItem("delete", "Delete", ArcIcon.Trash2, tone = ArcExpandingButtonGroupTone.Danger),
)

@Composable
private fun EbgTop(content: @Composable () -> Unit) = androidx.compose.foundation.layout.Box(Modifier.padding(24.dp)) { content() }

@Composable
fun ExpandingButtonGroupPage() {
    Column(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        ArcExpandingButtonGroup(ebgItems(), "Message actions")
        ArcExpandingButtonGroup(ebgItems(), "Message actions", size = ArcExpandingButtonGroupSize.Sm)
        ArcExpandingButtonGroup(ebgItems(true), "Message actions", defaultExpanded = "archive")
        ArcExpandingButtonGroup(ebgItems(), "Message actions", defaultExpanded = "delete")
    }
}

private val fbgDoc = listOf(FbgA("edit", "Edit", ArcIcon.Pencil), FbgA("link", "Copy link", ArcIcon.Link), FbgA("export", "Export", ArcIcon.Download))
private val fbgFormat = listOf(FbgA("bold", "Bold", ArcIcon.Bold, pressed = true, shortcut = "⌘B"), FbgA("italic", "Italic", ArcIcon.Italic), FbgA("underline", "Underline", ArcIcon.Underline), ArcFloatingButtonGroupSeparator(), FbgA("undo", "Undo", ArcIcon.Undo2), FbgA("redo", "Redo", ArcIcon.Redo2, disabled = true))
private val fbgSm = listOf(FbgA("edit", "Edit", ArcIcon.Pencil), FbgA("archive", "Archive", ArcIcon.Archive, disabled = true), FbgA("delete", "Delete", ArcIcon.Trash2))
private val fbgVert = listOf(FbgA("edit", "Edit", ArcIcon.Pencil), FbgA("dup", "Duplicate", ArcIcon.Copy), ArcFloatingButtonGroupSeparator(), FbgA("del", "Delete", ArcIcon.Trash2))

@Composable
private fun FbgTop(content: @Composable () -> Unit) = androidx.compose.foundation.layout.Box(Modifier.padding(24.dp)) { content() }

@Composable
fun FloatingButtonGroupPage() {
    Column(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        ArcFloatingButtonGroup(fbgDoc, "Document")
        ArcFloatingButtonGroup(fbgFormat, "Format", iconOnly = true, variant = ArcFloatingButtonGroupVariant.Floating)
        ArcFloatingButtonGroup(fbgSm, "Item", size = ArcFloatingButtonGroupSize.Sm)
        ArcFloatingButtonGroup(fbgVert, "Item", orientation = ArcFloatingButtonGroupOrientation.Vertical)
    }
}

private val elMarks = listOf(ArcElasticSliderMark(0f, "Low"), ArcElasticSliderMark(25f, "25"), ArcElasticSliderMark(50f, "Medium"), ArcElasticSliderMark(75f, "75"), ArcElasticSliderMark(100f, "High"))

@Composable
fun ElasticSliderPage() {
    var a by remember { mutableStateOf(40f) }
    var b by remember { mutableStateOf(50f) }
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp)) {
        Column(Modifier.width(372.dp), verticalArrangement = Arrangement.spacedBy(32.dp)) {
            ArcElasticSlider("Volume", value = a, onValueChange = { a = it }, startIcon = { ArcIconView(ArcIcon.Minus, size = 16.dp) }, endIcon = { ArcIconView(ArcIcon.Plus, size = 16.dp) })
            ArcElasticSlider("Quality", value = b, onValueChange = { b = it }, step = 5f, marks = elMarks)
            ArcElasticSlider("Opacity", defaultValue = .6f, min = 0f, max = 1f, step = .05f, format = { "${kotlin.math.round(it * 100).toInt()}%" }, showValue = false)
            ArcElasticSlider("Disabled", defaultValue = 30f, disabled = true)
        }
    }
}

@Composable
fun RulerSliderPage() {
    var a by remember { mutableStateOf(170f) }
    var b by remember { mutableStateOf(72.5f) }
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp)) {
        Column(Modifier.width(372.dp), verticalArrangement = Arrangement.spacedBy(32.dp)) {
            ArcRulerSlider("Height", value = a, onValueChange = { a = it }, min = 100f, max = 220f, unit = "cm")
            ArcRulerSlider("Weight", value = b, onValueChange = { b = it }, min = 30f, max = 150f, step = .5f, unit = "kg")
            ArcRulerSlider("Disabled", defaultValue = 40f, disabled = true)
        }
    }
}

private val hsData: List<Float> = run {
    var seed = 7L
    fun next(): Double { seed = (seed * 16807L) % 2147483647L; return seed / 2147483647.0 }
    List(400) { kotlin.math.round((next() + next() + next()) / 3 * 1000).toFloat() }
}
private val hsMoney: (Float) -> String = { "\$" + arc.compose.components.formatEnUs(it, 0) }

@Composable
fun RangeHistogramPage() {
    var b by remember { mutableStateOf(300f to 650f) }
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp)) {
        Column(Modifier.width(372.dp), verticalArrangement = Arrangement.spacedBy(32.dp)) {
            ArcRangeHistogramSlider("Price", hsData, min = 0f, max = 1000f, step = 10f, defaultValue = 200f to 700f, format = hsMoney)
            ArcRangeHistogramSlider("Budget", hsData, min = 0f, max = 1000f, step = 10f, bins = 20, value = b, onValueChange = { b = it }, format = hsMoney)
            ArcRangeHistogramSlider("Disabled", hsData, min = 0f, max = 1000f, step = 10f, defaultValue = 100f to 900f, disabled = true)
        }
    }
}

@Composable
fun CalendarPage() {
    var a by remember { mutableStateOf(LocalDate(2025, 3, 12)) }
    var b by remember { mutableStateOf(LocalDate(2025, 3, 18)) }
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp)) {
        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(40.dp)) {
            ArcCalendar(Modifier.width(328.dp), value = a, onChange = { a = it }, showToday = true)
            ArcCalendar(Modifier.width(328.dp), value = b, onChange = { b = it }, minDate = LocalDate(2025, 3, 5), disabledDates = { it.weekday == 0 || it.weekday == 6 })
        }
    }
}

@Composable
private fun CalPick() { var v by remember { mutableStateOf(LocalDate(2025, 3, 12)) }; ArcCalendar(Modifier.width(328.dp), value = v, onChange = { v = it }) }

@Composable
fun DatePickerPage() {
    var a by remember { mutableStateOf<LocalDate?>(LocalDate(2025, 3, 12)) }
    var b by remember { mutableStateOf<LocalDate?>(null) }
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp)) {
        Column(Modifier.width(320.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            ArcDatePicker("Due date", value = a, onChange = { a = it })
            ArcDatePicker("Start date", value = b, onChange = { b = it }, description = "When the project kicks off.")
            ArcDatePicker("Locked", value = LocalDate(2025, 1, 6), disabled = true)
        }
    }
}

@Composable
private fun DpPick(open: Boolean) {
    var v by remember { mutableStateOf<LocalDate?>(LocalDate(2025, 3, 12)) }
    androidx.compose.foundation.layout.Box(Modifier.padding(24.dp)) { ArcDatePicker("Due date", Modifier.width(320.dp), value = v, onChange = { v = it }, defaultOpen = open) }
}

private val drpPresets = defaultDateRangePresets.map { p -> ArcDateRangePreset(p.label) { p.range(LocalDate(2025, 3, 20)) } }

@Composable
fun DateRangePickerPage() {
    var a by remember { mutableStateOf<ArcDateRange?>(ArcDateRange(LocalDate(2025, 3, 3), LocalDate(2025, 3, 10))) }
    var b by remember { mutableStateOf<ArcDateRange?>(null) }
    var c by remember { mutableStateOf<ArcDateRange?>(ArcDateRange(LocalDate(2025, 2, 24), LocalDate(2025, 3, 9))) }
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
            ArcDateRangePicker(value = a, onChange = { a = it }, presets = drpPresets)
            ArcDateRangePicker(value = b, onChange = { b = it }, presets = drpPresets)
            ArcDateRangePicker(value = c, onChange = { c = it }, presets = drpPresets)
        }
    }
}

@Composable
private fun DrpScene(open: Boolean) {
    var v by remember { mutableStateOf<ArcDateRange?>(ArcDateRange(LocalDate(2025, 3, 3), LocalDate(2025, 3, 10))) }
    androidx.compose.foundation.layout.Box(Modifier.padding(24.dp)) { ArcDateRangePicker(value = v, onChange = { v = it }, presets = drpPresets, defaultOpen = open) }
}

@Composable
fun TimePickerPage() {
    var a by remember { mutableStateOf("09:00") }
    var b by remember { mutableStateOf("17:30") }
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp)) {
        Column(Modifier.width(320.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            ArcTimePicker("Start time", value = a, onChange = { a = it })
            ArcTimePicker("End time", value = b, onChange = { b = it }, use24h = true, description = "Shown in your local time zone.")
            ArcTimePicker("Locked", value = "12:00", disabled = true)
        }
    }
}

@Composable
private fun TpScene(open: Boolean) {
    var v by remember { mutableStateOf("09:00") }
    androidx.compose.foundation.layout.Box(Modifier.padding(24.dp)) { ArcTimePicker("Start time", Modifier.width(320.dp), value = v, onChange = { v = it }, defaultOpen = open) }
}

@Composable
fun TagInputPage() {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp)) {
        Column(Modifier.width(320.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            ArcTagInput("Topics", defaultValue = listOf("Design", "Motion", "Research"), description = "Press Enter to add a topic.")
            ArcTagInput("Labels")
        }
    }
}

private val tagBase = listOf("Design", "Motion", "Research")

@Composable
private fun TagScene(value: List<String>?) {
    androidx.compose.foundation.layout.Box(Modifier.padding(24.dp)) { ArcTagInput("Topics", Modifier.width(320.dp), value = value, defaultValue = tagBase) }
}

private val msOptions = listOf(
    ArcMultiSelectOption("design", "Design"), ArcMultiSelectOption("engineering", "Engineering"), ArcMultiSelectOption("marketing", "Marketing"),
    ArcMultiSelectOption("sales", "Sales"), ArcMultiSelectOption("legal", "Legal", disabled = true),
)

@Composable
fun MultiSelectPage() {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp)) {
        Column(Modifier.width(320.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            ArcMultiSelect("Teams", msOptions, defaultValue = listOf("design", "engineering", "sales"), description = "Pick every team that should see this.")
            ArcMultiSelect("Reviewers", msOptions)
            ArcMultiSelect("Locked", msOptions, defaultValue = listOf("marketing"), disabled = true)
        }
    }
}

@Composable
private fun MsScene(open: Boolean = false, value: List<String>? = null) {
    androidx.compose.foundation.layout.Box(Modifier.padding(24.dp)) { ArcMultiSelect("Teams", msOptions, Modifier.width(320.dp), value = value, defaultValue = listOf("design"), defaultOpen = open) }
}

private val cbOptions = listOf(
    ArcComboboxOption("react", "React"), ArcComboboxOption("vue", "Vue"), ArcComboboxOption("svelte", "Svelte"),
    ArcComboboxOption("solid", "Solid"), ArcComboboxOption("angular", "Angular", disabled = true), ArcComboboxOption("preact", "Preact"),
)

@Composable
fun ComboboxPage() {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp)) {
        Column(Modifier.width(320.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            ArcCombobox("Framework", cbOptions, defaultValue = "react", description = "Type to filter the list.")
            ArcCombobox("Fallback", cbOptions)
            ArcCombobox("Locked", cbOptions, defaultValue = "vue", disabled = true)
        }
    }
}

@Composable
private fun CbScene(open: Boolean = false, value: String? = null) {
    androidx.compose.foundation.layout.Box(Modifier.padding(24.dp)) { ArcCombobox("Framework", cbOptions, Modifier.width(320.dp), value = value, defaultValue = "react", defaultOpen = open) }
}

@Composable
fun MoneyInputPage() {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp)) {
        Column(Modifier.width(320.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            ArcMoneyInput("Amount", defaultValue = 125000, description = "Sent the same business day.")
            ArcMoneyInput("Budget", defaultCurrency = "EUR", min = 1000, max = 500000)
            ArcMoneyInput("Locked", defaultValue = 4200, currencies = listOf("JPY"), defaultCurrency = "JPY", disabled = true, quickAdd = emptyList())
        }
    }
}

@Composable
private fun MiScene(open: Boolean = false, value: Long? = null, max: Long? = null) {
    androidx.compose.foundation.layout.Box(Modifier.padding(24.dp)) {
        if (value != null) ArcMoneyInput("Amount", Modifier.width(360.dp), value = value, max = max)
        else ArcMoneyInput("Amount", Modifier.width(360.dp), defaultValue = 12000, max = max, defaultMenuOpen = open)
    }
}

@Composable
fun PhoneInputPage() {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp)) {
        Column(Modifier.width(320.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            ArcPhoneInput("Phone", defaultValue = "+14155550132", description = "We text a code to this number.")
            ArcPhoneInput("Mobile", defaultCountry = "GB")
            ArcPhoneInput("Locked", defaultValue = "+33612345678", disabled = true)
        }
    }
}

private val CpSwatches = listOf(ArcColorSwatch("s1", "#E11D48"), ArcColorSwatch("s2", "#F59E0B"), ArcColorSwatch("s3", "#10B981"), ArcColorSwatch("s4", "#2F6BFF"))
// Chromium has an eyedropper, so the web original shows the pipette; a no-op picker shows it here too.
private val CpPick: suspend () -> String? = { null }

@Composable
fun ColorPickerPage() {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ArcColorPicker(label = "Accent", defaultValue = "#2F6BFF", onPickFromScreen = CpPick)
            ArcColorPicker(label = "Overlay", defaultValue = "#11182780", onPickFromScreen = CpPick)
            ArcColorPicker(label = "Brand", defaultValue = "#E11D48", onPickFromScreen = CpPick)
        }
    }
}

@Composable
private fun CpScene(open: Boolean = false, value: String? = null, swatches: Boolean = false) {
    androidx.compose.foundation.layout.Box(Modifier.padding(24.dp)) {
        val sw = if (swatches) CpSwatches else emptyList()
        if (value != null) ArcColorPicker(label = "Accent", value = value, defaultSwatches = sw, defaultOpen = open, onPickFromScreen = CpPick)
        else ArcColorPicker(label = "Accent", defaultValue = "#2F6BFF", defaultSwatches = sw, defaultOpen = open, onPickFromScreen = CpPick)
    }
}

private val MnPeople = listOf(
    ArcMentionPerson("ada", "Ada Lovelace", "Engineering lead"),
    ArcMentionPerson("grace", "Grace Hopper", "Compiler team"),
    ArcMentionPerson("alan", "Alan Turing", "Research"),
    ArcMentionPerson("katherine", "Katherine Johnson", "Flight analysis"),
    ArcMentionPerson("margaret", "Margaret Hamilton", "Apollo software"),
    ArcMentionPerson("linus", "Linus Torvalds", "Kernel"),
)
private val MnChannels = listOf(
    ArcMentionChannel("design", "design", "Critiques and reviews", 24),
    ArcMentionChannel("engineering", "engineering", "Builds, releases, incidents", 112),
    ArcMentionChannel("launch", "launch", "Launch week planning", 18),
    ArcMentionChannel("random", "random", members = 230),
)
private val MnValue = ArcMentionValue("Thanks @Ada Lovelace, can you post in #design?", listOf(
    ArcMention(ArcMentionKind.Person, "ada", "Ada Lovelace", 7, 20),
    ArcMention(ArcMentionKind.Channel, "design", "design", 38, 45),
))

@Composable
fun MentionInputPage() {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp)) {
        Column(Modifier.width(360.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ArcMentionInput(people = MnPeople, channels = MnChannels, defaultValue = MnValue, label = "Comment")
            ArcMentionInput(people = MnPeople, channels = MnChannels, placeholder = "Write a reply, @ to mention", label = "Reply")
            ArcMentionInput(people = MnPeople, channels = MnChannels, placeholder = "Add a note", minRows = 3, label = "Note")
            ArcMentionInput(people = MnPeople, defaultValue = ArcMentionValue("Read only"), disabled = true, label = "Locked")
        }
    }
}

@Composable
private fun MnScene(value: String? = null, defaultValue: String = "") {
    val focus = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) { focus.requestFocus() }
    androidx.compose.foundation.layout.Box(Modifier.padding(24.dp)) {
        val m = Modifier.width(360.dp)
        if (value != null) ArcMentionInput(m, value = ArcMentionValue(value), people = MnPeople, channels = MnChannels, label = "Comment", focusRequester = focus)
        else ArcMentionInput(m, defaultValue = ArcMentionValue(defaultValue), people = MnPeople, channels = MnChannels, label = "Comment", focusRequester = focus)
    }
}

@Composable
fun ScrubInputPage() {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp)) {
        Column(Modifier.width(280.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ArcScrubInput("W", defaultValue = 320.0, unit = "px", min = 0.0, max = 1200.0, resetValue = 320.0)
            ArcScrubInput("Opacity", defaultValue = 64.0, unit = "%", min = 0.0, max = 100.0)
            ArcScrubInput("Rotate", defaultValue = 45.0, unit = "°", min = 0.0, max = 360.0, wrap = true)
            ArcScrubInput("X", defaultValue = 24.0, units = listOf("px", "%"), size = ArcScrubInputSize.Sm)
            ArcScrubInput("Y", defaultValue = 12.0, unit = "px", disabled = true)
        }
    }
}

@Composable
private fun SiScene(value: Double? = null, defaultValue: Double = 64.0, units: List<String>? = null) {
    androidx.compose.foundation.layout.Box(Modifier.padding(24.dp)) {
        val m = Modifier.width(280.dp)
        when {
            units != null -> ArcScrubInput("X", m, defaultValue = 24.0, units = units)
            value != null -> ArcScrubInput("Opacity", m, value = value, unit = "%", min = 0.0, max = 100.0)
            else -> ArcScrubInput("Opacity", m, defaultValue = defaultValue, unit = "%", min = 0.0, max = 100.0)
        }
    }
}

@Composable
private fun PiScene(open: Boolean = false, value: String? = null) {
    androidx.compose.foundation.layout.Box(Modifier.padding(24.dp)) {
        if (value != null) ArcPhoneInput("Phone", Modifier.width(360.dp), value = value)
        else ArcPhoneInput("Phone", Modifier.width(360.dp), defaultValue = "+14155550132", defaultOpen = open)
    }
}

private val SrList = listOf(
    ArcShortcutListGroup("General", listOf(ArcShortcutListItem("Command menu", "mod+k"), ArcShortcutListItem("Search", "mod+f"), ArcShortcutListItem("Settings", "mod+,"))),
    ArcShortcutListGroup("Editing", listOf(ArcShortcutListItem("Paste as plain text", "mod+shift+v"), ArcShortcutListItem("Duplicate line", "alt+shift+down"), ArcShortcutListItem("Toggle sidebar", "mod+b"))),
)
private val Mac = ArcShortcutPlatform.Mac

@Composable
fun ShortcutRecorderPage() {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp)) {
        Column(Modifier.width(272.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            ArcShortcutRecorder("Command menu", platform = Mac, defaultValue = "mod+k")
            ArcShortcutRecorder("Quick search", platform = Mac, description = "Works anywhere in the app")
            androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                ArcShortcutKeys("mod+shift+p", platform = Mac)
                ArcShortcutKeys("ctrl+alt+delete", platform = ArcShortcutPlatform.Other, size = ArcKbdSize.Sm)
            }
        }
    }
}

@Composable
fun ShortcutListPage() {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp)) {
        // Like the web page, the list runs past the bottom of the frame instead of being squeezed into it.
        androidx.compose.foundation.layout.Box(Modifier.wrapContentHeight(androidx.compose.ui.Alignment.Top, unbounded = true)) { SlScene() }
    }
}

/** "meta+shift+k" holds ⌘ and ⇧ and presses K, like the web scene's keyboard events. */
private fun srStroke(chord: String): ArcKeyStroke {
    val p = chord.split("+")
    return ArcKeyStroke(p.last(), meta = "meta" in p, ctrl = "ctrl" in p, alt = "alt" in p, shift = "shift" in p)
}

@Composable
private fun SrScene(record: Boolean = false, pre: String? = null, keys: String? = null, defaultValue: String? = null, value: String? = null, controlled: Boolean = false) {
    val ctl = remember { ArcShortcutRecorderController() }
    LaunchedEffect(Unit) {
        if (record) ctl.startRecording()
        if (pre != null) { arc.compose.motion.frameDelay(60); ctl.keyDown(srStroke(pre)) }
    }
    // Keys land right after the frame that shows the change, as the web scene's effect dispatches them.
    val sent = remember { arrayOf<String?>(null) }
    androidx.compose.runtime.SideEffect { if (keys != null && sent[0] != keys) { sent[0] = keys; ctl.keyDown(srStroke(keys)) } }
    androidx.compose.foundation.layout.Box(Modifier.padding(24.dp).width(320.dp)) {
        ArcShortcutRecorder("Command menu", platform = Mac, value = value, controlled = controlled, defaultValue = defaultValue, controller = ctl)
    }
}

@Composable
private fun SlScene(hold: Boolean = false, query: String? = null) {
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(query) { if (query != null) runCatching { focus.requestFocus() } }
    androidx.compose.foundation.layout.Box(Modifier.padding(24.dp).wrapContentWidth(androidx.compose.ui.Alignment.Start, unbounded = true).width(320.dp)) {
        ArcShortcutList(SrList, platform = Mac, pressedKeys = if (hold) setOf("meta") else emptySet(), query = query ?: "", searchFocusRequester = focus)
    }
}

private val ieValidate: (String) -> String? = { if (it.isEmpty()) "Name can’t be empty" else null }
private fun ieWait(fail: Boolean): suspend (String) -> Unit = { arc.compose.motion.frameDelay(200); if (fail) error("offline") }
private const val IE_BODY = "A quieter onboarding for teams moving over."

@Composable
fun InlineEditPage() {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp)) {
        Column(Modifier.width(332.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ArcInlineEdit("Northwind launch", {}, "Project name", validate = ieValidate)
            ArcInlineEdit("A quieter onboarding for teams moving over from spreadsheets.", {}, "Description", variant = ArcInlineEditVariant.Body, multiline = true)
            ArcInlineEdit("", {}, "Owner", variant = ArcInlineEditVariant.Body, placeholder = "Add an owner")
        }
    }
}

@Composable
private fun IeScene(edit: Boolean = false, draft: String? = null, typed: String? = null, escape: Boolean = false, fail: Boolean = false, multiline: Boolean = false, value: String = "Northwind launch") {
    val ctl = remember { ArcInlineEditController() }
    LaunchedEffect(Unit) {
        if (!edit) return@LaunchedEffect
        ctl.startEditing()
        arc.compose.motion.frameDelay(30)
        if (draft != null) ctl.setDraft(draft)
    }
    val sent = remember { arrayOf<Any?>(null, null) }
    androidx.compose.runtime.SideEffect {
        if (typed != null && sent[0] != typed) { sent[0] = typed; ctl.type(typed) }
        if (escape && sent[1] != true) { sent[1] = true; ctl.cancel() }
    }
    androidx.compose.foundation.layout.Box(Modifier.padding(24.dp).width(360.dp)) {
        if (multiline) ArcInlineEdit(value, ieWait(fail), "Description", variant = ArcInlineEditVariant.Body, multiline = true, controller = ctl)
        else ArcInlineEdit(value, ieWait(fail), "Project name", validate = ieValidate, controller = ctl)
    }
}

@Composable
fun PasswordStrengthPage() {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp)) {
        Column(Modifier.wrapContentHeight(Alignment.Top, unbounded = true).width(332.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {
            ArcPasswordStrength("New password", placeholder = "At least 12 characters")
            ArcPasswordStrength("Confirm", defaultValue = "Tr0ub4dor&3x")
        }
    }
}

@Composable
private fun PwScene(value: String? = null, error: String? = null, revealed: Boolean? = null) {
    androidx.compose.foundation.layout.Box(Modifier.padding(24.dp).width(320.dp)) {
        if (value == null) ArcPasswordStrength("New password", defaultValue = "Tr0ub4dor&3x")
        else ArcPasswordStrength("New password", value = value, error = error, revealed = revealed)
    }
}

private val RC_PLANS = listOf(
    ArcRadioCardOption("starter", "Starter", "For side projects and trying things out.", "$0"),
    ArcRadioCardOption("pro", "Pro", "Unlimited projects and priority support.", "$12"),
    ArcRadioCardOption("team", "Team", "Shared workspaces with roles.", "$29"),
    ArcRadioCardOption("enterprise", "Enterprise", "SSO and audit logs.", "Custom", disabled = true, disabledReason = "Contact sales to enable."),
)
private val RC_SHIPPING = listOf(
    ArcRadioCardOption("standard", "Standard", "3–5 business days", "Free"),
    ArcRadioCardOption("express", "Express", "Next business day", "$9"),
    ArcRadioCardOption("pickup", "Store pickup", "Ready in two hours", "Free", disabled = true, disabledReason = "Not available in your area"),
)

@Composable
fun RadioCardsPage() {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp)) {
        Column(Modifier.wrapContentHeight(Alignment.Top, unbounded = true).width(332.dp), verticalArrangement = Arrangement.spacedBy(32.dp)) {
            ArcRadioCards(RC_PLANS, defaultValue = "pro")
            ArcRadioCards(RC_SHIPPING, layout = ArcRadioCardsLayout.List, defaultValue = "standard")
        }
    }
}

@Composable
private fun RcScene(list: Boolean = false, value: String? = null, controlled: Boolean = true, defaultValue: String? = null) {
    androidx.compose.foundation.layout.Box(Modifier.padding(24.dp).width(380.dp)) {
        val opts = if (list) RC_SHIPPING else RC_PLANS
        val layout = if (list) ArcRadioCardsLayout.List else ArcRadioCardsLayout.Grid
        if (controlled) ArcRadioCards(opts, value = value, controlled = true, layout = layout)
        else ArcRadioCards(opts, defaultValue = defaultValue, layout = layout)
    }
}

val ControlScenes: Map<String, ReferenceScenes.Scene> = mapOf(
    "rc-grid" to ReferenceScenes.Scene(alignTop = true) { changed -> RcScene(value = if (changed) "team" else "starter") },
    "rc-back" to ReferenceScenes.Scene(alignTop = true) { changed -> RcScene(value = if (changed) "pro" else "team") },
    "rc-first" to ReferenceScenes.Scene(alignTop = true) { changed -> RcScene(value = if (changed) "pro" else null) },
    "rc-list" to ReferenceScenes.Scene(alignTop = true) { changed -> RcScene(list = true, value = if (changed) "express" else "standard") },
    "rc-press" to ReferenceScenes.Scene(alignTop = true) { RcScene(list = true, controlled = false, defaultValue = "standard") },
    "pw-type" to ReferenceScenes.Scene(alignTop = true) { changed -> PwScene(if (changed) "abcdefgh" else "abc") },
    "pw-strong" to ReferenceScenes.Scene(alignTop = true) { changed -> PwScene(if (changed) "Abcdefgh12!x" else "Abcdefgh") },
    "pw-clear" to ReferenceScenes.Scene(alignTop = true) { changed -> PwScene(if (changed) "" else "Abcdefgh12!x") },
    "pw-roll" to ReferenceScenes.Scene(alignTop = true) { changed -> PwScene(if (changed) "abcd" else "a") },
    "pw-reveal" to ReferenceScenes.Scene(alignTop = true) { PwScene() },
    "pw-shown" to ReferenceScenes.Scene(alignTop = true) { changed -> PwScene("Tr0ub4dor&3x", revealed = changed) },
    "pw-error" to ReferenceScenes.Scene(alignTop = true) { changed -> PwScene("Abcdefgh12!x", error = if (changed) "You used this password before. Pick a new one." else null) },
    "ie-edit" to ReferenceScenes.Scene(alignTop = true) { IeScene() },
    "ie-type" to ReferenceScenes.Scene(alignTop = true) { changed -> IeScene(edit = true, typed = if (changed) " beta" else null) },
    "ie-save" to ReferenceScenes.Scene(alignTop = true) { IeScene(edit = true, draft = "Northwind relaunch") },
    "ie-fail" to ReferenceScenes.Scene(alignTop = true) { IeScene(edit = true, draft = "Northwind relaunch", fail = true) },
    "ie-invalid" to ReferenceScenes.Scene(alignTop = true) { IeScene(edit = true, draft = "") },
    "ie-cancel" to ReferenceScenes.Scene(alignTop = true) { changed -> IeScene(edit = true, draft = "Northwind relaunch", escape = changed) },
    "ie-multi" to ReferenceScenes.Scene(alignTop = true) { changed -> IeScene(edit = true, multiline = true, value = IE_BODY, typed = if (changed) " Imports keep their history." else null) },
    "ie-value" to ReferenceScenes.Scene(alignTop = true) { changed -> IeScene(value = if (changed) "Northwind relaunch" else "Northwind launch") },
    "sr-record" to ReferenceScenes.Scene(alignTop = true) { SrScene() },
    "sr-chord" to ReferenceScenes.Scene(alignTop = true) { changed -> SrScene(record = true, keys = if (changed) "meta+shift" else null) },
    "sr-commit" to ReferenceScenes.Scene(alignTop = true) { changed -> SrScene(record = true, pre = "meta+shift", keys = if (changed) "meta+shift+k" else null) },
    "sr-conflict" to ReferenceScenes.Scene(alignTop = true) { changed -> SrScene(record = true, defaultValue = "mod+k", keys = if (changed) "meta+w" else null) },
    "sr-nudge" to ReferenceScenes.Scene(alignTop = true) { changed -> SrScene(record = true, keys = if (changed) "k" else null) },
    "sr-clear" to ReferenceScenes.Scene(alignTop = true) { SrScene(defaultValue = "mod+shift+k") },
    "sr-change" to ReferenceScenes.Scene(alignTop = true) { changed -> SrScene(value = if (changed) "mod+shift+k" else "mod+k", controlled = true) },
    "sl-hold" to ReferenceScenes.Scene(alignTop = true) { changed -> SlScene(hold = changed) },
    "sl-search" to ReferenceScenes.Scene(alignTop = true) { changed -> SlScene(query = if (changed) "pa" else null) },
    "cp-open" to ReferenceScenes.Scene(alignTop = true) { CpScene() },
    "cp-area" to ReferenceScenes.Scene(alignTop = true) { CpScene(open = true, swatches = true) },
    "cp-hue" to ReferenceScenes.Scene(alignTop = true) { CpScene(open = true, swatches = true) },
    "cp-format" to ReferenceScenes.Scene(alignTop = true) { CpScene(open = true, swatches = true) },
    "cp-swatch" to ReferenceScenes.Scene(alignTop = true) { CpScene(open = true, swatches = true) },
    "cp-grade" to ReferenceScenes.Scene(alignTop = true) { changed -> CpScene(open = true, swatches = true, value = if (changed) "#FDE68A" else "#2F6BFF") },
    "mn-open" to ReferenceScenes.Scene(alignTop = true) { changed -> MnScene(value = if (changed) "Ping @" else "Ping ") },
    "mn-filter" to ReferenceScenes.Scene(alignTop = true) { changed -> MnScene(value = if (changed) "Ping @gr" else "Ping @") },
    "mn-channel" to ReferenceScenes.Scene(alignTop = true) { changed -> MnScene(value = if (changed) "Shipping to #" else "Shipping to ") },
    "mn-pick" to ReferenceScenes.Scene(alignTop = true) { MnScene(defaultValue = "Ping @") },
    "mn-hover" to ReferenceScenes.Scene(alignTop = true) { MnScene(defaultValue = "Ping @") },
    "si-drag" to ReferenceScenes.Scene(alignTop = true) { SiScene() },
    "si-strain" to ReferenceScenes.Scene(alignTop = true) { SiScene(defaultValue = 90.0) },
    "si-change" to ReferenceScenes.Scene(alignTop = true) { changed -> SiScene(value = if (changed) 80.0 else 20.0) },
    "si-unit" to ReferenceScenes.Scene(alignTop = true) { SiScene(units = listOf("px", "%")) },
    "pi-open" to ReferenceScenes.Scene(alignTop = true) { PiScene() },
    "pi-pick" to ReferenceScenes.Scene(alignTop = true) { PiScene(open = true) },
    "pi-type" to ReferenceScenes.Scene(alignTop = true) { changed -> PiScene(value = if (changed) "+1415555" else "+1415") },
    "pi-valid" to ReferenceScenes.Scene(alignTop = true) { changed -> PiScene(value = if (changed) "+14155550132" else "+1415555013") },
    "pi-country" to ReferenceScenes.Scene(alignTop = true) { changed -> PiScene(value = if (changed) "+447400123456" else "+14155550132") },
    "mi-chip" to ReferenceScenes.Scene(alignTop = true) { MiScene() },
    "mi-menu" to ReferenceScenes.Scene(alignTop = true) { MiScene() },
    "mi-pick" to ReferenceScenes.Scene(alignTop = true) { MiScene(open = true) },
    "mi-change" to ReferenceScenes.Scene(alignTop = true) { changed -> MiScene(value = if (changed) 9876500 else 125000) },
    "mi-limit" to ReferenceScenes.Scene(alignTop = true) { MiScene(max = 14000) },
    "cb-open" to ReferenceScenes.Scene(alignTop = true) { CbScene() },
    "cb-pick" to ReferenceScenes.Scene(alignTop = true) { CbScene(open = true) },
    "cb-change" to ReferenceScenes.Scene(alignTop = true) { changed -> CbScene(value = if (changed) "svelte" else "react") },
    "cb-clear" to ReferenceScenes.Scene(alignTop = true) { changed -> CbScene(value = if (changed) "" else "react") },
    "mss-open" to ReferenceScenes.Scene(alignTop = true) { MsScene() },
    "mss-toggle" to ReferenceScenes.Scene(alignTop = true) { MsScene(open = true) },
    "mss-more" to ReferenceScenes.Scene(alignTop = true) { changed -> MsScene(value = if (changed) listOf("design", "engineering", "sales") else listOf("design", "engineering")) },
    "mss-clear" to ReferenceScenes.Scene(alignTop = true) { changed -> MsScene(value = if (changed) emptyList() else listOf("design", "engineering")) },
    "tag-add" to ReferenceScenes.Scene(alignTop = true) { changed -> TagScene(if (changed) tagBase + "Prototype" else tagBase) },
    "tag-remove" to ReferenceScenes.Scene(alignTop = true) { changed -> TagScene(if (changed) listOf("Design", "Research") else tagBase) },
    "tag-pick" to ReferenceScenes.Scene(alignTop = true) { TagScene(null) },
    "tp-open" to ReferenceScenes.Scene(alignTop = true) { TpScene(false) },
    "tp-pick" to ReferenceScenes.Scene(alignTop = true) { TpScene(true) },
    "tp-change" to ReferenceScenes.Scene(alignTop = true) { changed -> androidx.compose.foundation.layout.Box(Modifier.padding(24.dp)) { ArcTimePicker("Start time", Modifier.width(320.dp), value = if (changed) "08:15" else "09:00") } },
    "drp-open" to ReferenceScenes.Scene(alignTop = true) { DrpScene(false) },
    "drp-pick" to ReferenceScenes.Scene(alignTop = true) { DrpScene(true) },
    "drp-preset" to ReferenceScenes.Scene(alignTop = true) { DrpScene(true) },
    "drp-next" to ReferenceScenes.Scene(alignTop = true) { DrpScene(true) },
    "drp-apply" to ReferenceScenes.Scene(alignTop = true) { DrpScene(true) },
    "drp-compact" to ReferenceScenes.Scene(alignTop = true) { DrpScene(false) },
    "drp-change" to ReferenceScenes.Scene(alignTop = true) { changed -> androidx.compose.foundation.layout.Box(Modifier.padding(24.dp)) { ArcDateRangePicker(value = if (changed) ArcDateRange(LocalDate(2025, 3, 14), LocalDate(2025, 4, 2)) else ArcDateRange(LocalDate(2025, 3, 3), LocalDate(2025, 3, 10)), presets = drpPresets) } },
    "dp-open" to ReferenceScenes.Scene(alignTop = true) { DpPick(false) },
    "dp-pick" to ReferenceScenes.Scene(alignTop = true) { DpPick(true) },
    "dp-change" to ReferenceScenes.Scene(alignTop = true) { changed -> androidx.compose.foundation.layout.Box(Modifier.padding(24.dp)) { ArcDatePicker("Due date", Modifier.width(320.dp), value = if (changed) LocalDate(2025, 4, 3) else LocalDate(2025, 3, 12), onChange = {}) } },
    "cal-pick" to ReferenceScenes.Scene { CalPick() },
    "cal-next" to ReferenceScenes.Scene { CalPick() },
    "cal-month" to ReferenceScenes.Scene { changed -> ArcCalendar(Modifier.width(328.dp), value = LocalDate(2025, 3, 12), month = if (changed) LocalDate(2025, 4, 1) else LocalDate(2025, 3, 1), onChange = {}) },
    "hs-set" to ReferenceScenes.Scene { changed -> ArcRangeHistogramSlider("Price", hsData, Modifier.width(320.dp), min = 0f, max = 1000f, step = 10f, value = if (changed) 300f to 600f else 200f to 700f, onValueChange = {}, format = hsMoney) },
    "hs-press" to ReferenceScenes.Scene { ArcRangeHistogramSlider("Price", hsData, Modifier.width(320.dp), min = 0f, max = 1000f, step = 10f, defaultValue = 200f to 700f, format = hsMoney) },
    "rs-set" to ReferenceScenes.Scene { changed -> ArcRulerSlider("Height", Modifier.width(320.dp), value = if (changed) 182f else 170f, onValueChange = {}, min = 100f, max = 220f, unit = "cm") },
    "rs-grow" to ReferenceScenes.Scene { changed -> ArcRulerSlider("Weight", Modifier.width(320.dp), value = if (changed) 100.5f else 99.5f, onValueChange = {}, min = 0f, max = 200f, step = .5f, unit = "kg") },
    "rs-tap" to ReferenceScenes.Scene { ArcRulerSlider("Height", Modifier.width(320.dp), defaultValue = 170f, min = 100f, max = 220f, unit = "cm") },
    "el-set" to ReferenceScenes.Scene { changed -> ArcElasticSlider("Volume", Modifier.width(320.dp), value = if (changed) 80f else 20f, onValueChange = {}) },
    "el-press" to ReferenceScenes.Scene { ArcElasticSlider("Volume", Modifier.width(320.dp), defaultValue = 20f) },
    "el-detent" to ReferenceScenes.Scene { ArcElasticSlider("Volume", Modifier.width(320.dp), defaultValue = 20f, marks = listOf(ArcElasticSliderMark(25f), ArcElasticSliderMark(50f), ArcElasticSliderMark(75f))) },
    "fbg-hover" to ReferenceScenes.Scene(alignTop = true) { FbgTop { ArcFloatingButtonGroup(fbgDoc, "Document") } },
    "fbg-press" to ReferenceScenes.Scene(alignTop = true) { FbgTop { ArcFloatingButtonGroup(fbgDoc, "Document") } },
    "fbg-format" to ReferenceScenes.Scene(alignTop = true) { FbgTop { ArcFloatingButtonGroup(fbgFormat, "Format", iconOnly = true, variant = ArcFloatingButtonGroupVariant.Floating) } },
    "fbg-vertical" to ReferenceScenes.Scene(alignTop = true) { FbgTop { ArcFloatingButtonGroup(fbgVert, "Item", orientation = ArcFloatingButtonGroupOrientation.Vertical) } },
    "ebg-hover" to ReferenceScenes.Scene(alignTop = true) { EbgTop { ArcExpandingButtonGroup(ebgItems(), "Message actions") } },
    "ebg-done" to ReferenceScenes.Scene(alignTop = true) { EbgTop { ArcExpandingButtonGroup(ebgItems(), "Message actions") } },
    "ebg-danger" to ReferenceScenes.Scene(alignTop = true) { EbgTop { ArcExpandingButtonGroup(ebgItems(), "Message actions") } },
    "es-open" to ReferenceScenes.Scene(alignTop = true) { EsLane { ArcExpandingSearch("Search projects and docs", esItems, suggestions = esRecent) } },
    "es-type" to ReferenceScenes.Scene(alignTop = true) { changed -> EsLane { EsOpen(if (changed) "d" else "") } },
    "es-refine" to ReferenceScenes.Scene(alignTop = true) { changed -> EsLane { EsOpen(if (changed) "de" else "d") } },
    "es-empty" to ReferenceScenes.Scene(alignTop = true) { changed -> EsLane { EsOpen(if (changed) "dez" else "de") } },
    "es-choose" to ReferenceScenes.Scene(alignTop = true) { EsLane { EsOpen("") } },
    "ms-open" to ReferenceScenes.Scene(alignTop = true) { MsTop { ArcMorphSelect("Timezone", msTz, defaultValue = "lisbon") } },
    "ms-close" to ReferenceScenes.Scene(alignTop = true) { MsTop { ArcMorphSelect("Timezone", msTz, defaultValue = "lisbon", defaultOpen = true) } },
    "ms-pick" to ReferenceScenes.Scene(alignTop = true) { MsTop { ArcMorphSelect("Status", msStatus, defaultValue = "todo", defaultOpen = true) } },
    "ms-groups" to ReferenceScenes.Scene(alignTop = true) { MsTop { ArcMorphSelect("Region", msGroups, defaultOpen = true) } },
    "ms-search" to ReferenceScenes.Scene(alignTop = true) { MsTop { ArcMorphSelect("City", msCities, defaultValue = "oslo", maxListHeight = 600.dp) } },
    "confirm-open" to ReferenceScenes.Scene { ArcConfirmMorph("Delete project", icon = ArcIcon.Trash2, confirmTimeoutMs = 0, resultTimeoutMs = 0) },
    "confirm-done" to ReferenceScenes.Scene { changed -> ArcConfirmMorph("Delete project", state = if (changed) ArcConfirmMorphState.Done else ArcConfirmMorphState.Confirming, onUndo = {}, confirmTimeoutMs = 0, resultTimeoutMs = 0) },
    "confirm-pending" to ReferenceScenes.Scene { changed -> ArcConfirmMorph("Delete project", state = if (changed) ArcConfirmMorphState.Pending else ArcConfirmMorphState.Confirming, confirmTimeoutMs = 0, resultTimeoutMs = 0) },
    "confirm-shrink" to ReferenceScenes.Scene { changed -> ArcConfirmMorph("Delete project", icon = ArcIcon.Trash2, state = if (changed) ArcConfirmMorphState.Idle else ArcConfirmMorphState.Confirming, confirmTimeoutMs = 0, resultTimeoutMs = 0) },
    "confirm-count" to ReferenceScenes.Scene { ArcConfirmMorph("Delete project", defaultState = ArcConfirmMorphState.Confirming, confirmMode = ArcConfirmMode.Countdown, confirmTimeoutMs = 0, resultTimeoutMs = 0) },
    "confirm-hold" to ReferenceScenes.Scene { ArcConfirmMorph("Delete project", defaultState = ArcConfirmMorphState.Confirming, confirmMode = ArcConfirmMode.Hold, confirmTimeoutMs = 0, resultTimeoutMs = 0) },
    "bg-swap" to ReferenceScenes.Scene { changed -> ArcButtonGroup(bgDoc(changed), "Document") },
    "bg-hover" to ReferenceScenes.Scene { ArcButtonGroup(bgDoc(false), "Document", menu = bgMenu) },
    "bg-press" to ReferenceScenes.Scene { ArcButtonGroup(bgDoc(false), "Document", menu = bgMenu) },
    "bg-menu" to ReferenceScenes.Scene(alignTop = true) {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.TopEnd) { ArcButtonGroup(bgDoc(false), "Document", menu = bgMenu) }
    },
    "icon-morph" to ReferenceScenes.Scene { changed -> MorphRow(changed) },
    "icon-morph-back" to ReferenceScenes.Scene { changed -> MorphRow(!changed) },
    "swap-follow" to ReferenceScenes.Scene { changed -> ArcActionSwap(follow, value = if (changed) "following" else "follow") },
    "swap-fold" to ReferenceScenes.Scene { ArcActionSwap(send, onAction = { _, _ -> frameDelay(300) }) },
    "action-run" to ReferenceScenes.Scene { ArcActionButton("Save changes", { frameDelay(200) }, resetAfterMs = 0) },
    "hold-done" to ReferenceScenes.Scene { changed -> ArcHoldToConfirm("Hold to delete project", {}, confirmedLabel = "Deleted", confirmed = changed) },
    "hold-press" to ReferenceScenes.Scene { ArcHoldToConfirm("Hold to delete project", {}, tone = ArcHoldTone.Danger) },
    "otp-paste" to ReferenceScenes.Scene { changed -> ArcOtpInput(if (changed) "482193" else "", {}, "Code") },
    "otp-error" to ReferenceScenes.Scene { changed -> ArcOtpInput("482193", {}, "Code", error = if (changed) "That code has expired." else null) },
    "theme-switch" to ReferenceScenes.Scene { changed -> Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) { ArcThemeSwitch(changed, { _, _ -> }, Modifier.fillMaxHeight()); ArcThemeSwitch(changed, { _, _ -> }, iconOnly = true) } },
    "number-roll" to ReferenceScenes.Scene { changed -> ArcNumberField("Budget", if (changed) 1000.0 else 950.0, {}, Modifier.width(240.dp), step = 50.0, prefix = dollar) },
    "number-seats" to ReferenceScenes.Scene { changed -> ArcNumberField("Seats", if (changed) 2.0 else 1.0, {}, Modifier.width(240.dp), min = 1.0, max = 10.0, suffix = seats) },
    "number-limit" to ReferenceScenes.Scene { var v by remember { mutableStateOf(10.0) }; ArcNumberField("Seats", v, { v = it }, Modifier.width(240.dp), min = 1.0, max = 10.0) },
    "chip-toggle" to ReferenceScenes.Scene { changed -> ArcChipGroup(topics.take(6), if (changed) listOf("design", "engineering", "sales") else listOf("design"), {}, "Topics", Modifier.width(340.dp)) },
    "chip-more" to ReferenceScenes.Scene { var v by remember { mutableStateOf(listOf("research")) }; ArcChipGroup(topics, v, { v = it }, "Teams", Modifier.width(340.dp), maxVisible = 4) },
    "rating-set" to ReferenceScenes.Scene { changed -> ArcRating("Overall", if (changed) 4f else 2f, {}, Modifier.width(260.dp)) },
    "rating-down" to ReferenceScenes.Scene { changed -> ArcRating("Overall", if (changed) 1f else 4f, {}, Modifier.width(260.dp)) },
    "rating-click" to ReferenceScenes.Scene { var v by remember { mutableStateOf(2f) }; ArcRating("Overall", v, { v = it }, Modifier.width(260.dp)) },
    "slider-set" to ReferenceScenes.Scene { changed -> ArcSlider("Volume", if (changed) 80f else 20f, {}, Modifier.width(320.dp)) },
    "slider-press" to ReferenceScenes.Scene { var v by remember { mutableStateOf(20f) }; ArcSlider("Volume", v, { v = it }, Modifier.width(320.dp)) },
    "slider-roll" to ReferenceScenes.Scene { changed -> ArcRangeSlider("Price", if (changed) 1000f to 2400f else 950f to 2600f, {}, Modifier.width(320.dp), min = 0f, max = 5000f, step = 50f, format = money) },
    "stepper-next" to ReferenceScenes.Scene { changed -> ArcStepper(steps, if (changed) 2 else 1, Modifier.width(560.dp)) },
    "stepper-jump" to ReferenceScenes.Scene { changed -> ArcStepper(steps, if (changed) 3 else 0, Modifier.width(260.dp), orientation = ArcStepperOrientation.Vertical) },
    "stepper-error" to ReferenceScenes.Scene { changed -> ArcStepper(if (changed) stepsErr else steps, 2, Modifier.width(260.dp), orientation = ArcStepperOrientation.Vertical) },
    "copy" to ReferenceScenes.Scene { ArcCopyButton("arc", label = "Copy model id", copy = { true }) },
    "copy-icon" to ReferenceScenes.Scene { ArcCopyButton("arc", iconOnly = true, copy = { true }) },
    "tabs-switch" to ReferenceScenes.Scene { changed -> TabsDemo(if (changed) "analytics" else "overview", {}, Modifier.width(520.dp).heightIn(min = 200.dp)) },
    "tabs-back" to ReferenceScenes.Scene { changed -> TabsDemo(if (changed) "overview" else "analytics", {}, Modifier.width(520.dp).heightIn(min = 200.dp)) },
    "toggle-single" to ReferenceScenes.Scene { changed -> ArcToggleGroup(ranges, if (changed) "month" else "day", {}) },
    "toggle-multi" to ReferenceScenes.Scene { changed -> ArcToggleGroupMultiple(formats, if (changed) listOf("bold", "italic", "underline") else listOf("bold", "underline", "code"), {}) },
    "billing" to ReferenceScenes.Scene { changed ->
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            ArcBillingToggle(if (changed) "yearly" else "monthly", {}, options = billing)
            ArcBillingPrice(if (changed) 19.0 else 24.0, was = if (changed) 24.0 else null, period = if (changed) "per month, billed yearly" else "per month")
        }
    },
)
