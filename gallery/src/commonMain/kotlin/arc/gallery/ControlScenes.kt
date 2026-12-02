package arc.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import arc.compose.components.ArcBillingOption
import arc.compose.components.ArcBillingPrice
import arc.compose.components.ArcBillingSize
import arc.compose.components.ArcBillingToggle
import arc.compose.components.ArcTab
import arc.compose.components.ArcTabs
import arc.compose.components.ArcToggleGroup
import arc.compose.components.ArcToggleGroupMultiple
import arc.compose.components.ArcToggleGroupSize
import arc.compose.components.ArcToggleOption
import arc.compose.theme.ArcIcon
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
    }
}

val ControlScenes: Map<String, ReferenceScenes.Scene> = mapOf(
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
