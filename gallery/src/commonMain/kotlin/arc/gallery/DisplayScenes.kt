package arc.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import arc.compose.components.ArcAlert
import arc.compose.components.ArcAlertTone
import arc.compose.components.ArcAvatar
import arc.compose.components.ArcAvatarGroup
import arc.compose.components.ArcAvatarMember
import arc.compose.components.ArcAvatarSize
import arc.compose.components.ArcAvatarStatus
import arc.compose.components.ArcBadge
import arc.compose.components.ArcBadgeColor
import arc.compose.components.ArcBadgeSize
import arc.compose.components.ArcBadgeTone
import arc.compose.components.ArcBreadcrumb
import arc.compose.components.ArcBreadcrumbItem
import arc.compose.components.ArcCheckState
import arc.compose.components.ArcCheckbox
import arc.compose.components.ArcEmptyState
import arc.compose.components.ArcPagination
import arc.compose.components.ArcProgress
import arc.compose.components.ArcRadioGroup
import arc.compose.components.ArcRadioOption
import arc.compose.components.ArcSkeleton
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcTheme

private val plans = listOf(ArcRadioOption("starter", "Starter", "For individuals"), ArcRadioOption("team", "Team", "For small teams"), ArcRadioOption("scale", "Scale"))
private val people = listOf("Ada Lovelace", "Grace Hopper", "Alan Turing", "Katherine Johnson", "Linus Torvalds", "Margaret Hamilton").map { ArcAvatarMember(it) }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DisplayPage() {
    Column(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            var a by remember { mutableStateOf(ArcCheckState.Checked) }
            ArcCheckbox(a, { a = it }, label = "Email me", description = "Product news")
            var b by remember { mutableStateOf(ArcCheckState.Unchecked) }
            ArcCheckbox(b, { b = it }, label = "Unchecked")
            ArcCheckbox(ArcCheckState.Indeterminate, {}, label = "Mixed")
        }
        var plan by remember { mutableStateOf("team") }
        ArcRadioGroup("Plan", plans, plan, { plan = it }, Modifier.fillMaxWidth())
        ArcProgress(64f, label = "Uploading", showValue = true)
        ArcProgress(100f, label = "Done", showValue = true)
        ArcSkeleton(avatar = true, lines = 3)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            ArcBadge("Neutral"); ArcBadge("Active", tone = ArcBadgeTone.Success, dot = true); ArcBadge("Pending", tone = ArcBadgeTone.Warning)
            ArcBadge("Failed", tone = ArcBadgeTone.Danger, outline = true); ArcBadge("New", tone = ArcBadgeTone.Info, icon = ArcIcon.Sparkles)
            ArcBadge("Beta", color = ArcBadgeColor.Violet, pill = true, size = ArcBadgeSize.Sm); ArcBadge("GET", color = ArcBadgeColor.Teal, size = ArcBadgeSize.Lg)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            ArcAvatar("Ada Lovelace", size = ArcAvatarSize.Sm); ArcAvatar("Grace Hopper", status = ArcAvatarStatus.Online)
            ArcAvatar("Alan Turing", size = ArcAvatarSize.Lg, status = ArcAvatarStatus.Offline); ArcAvatarGroup(people, max = 4)
        }
        ArcBreadcrumb(listOf(ArcBreadcrumbItem("Home") {}, ArcBreadcrumbItem("Projects") {}, ArcBreadcrumbItem("Arc")))
        var page by remember { mutableStateOf(3) }
        ArcPagination(page, 12, { page = it })
        ArcAlert("Changes saved", tone = ArcAlertTone.Success, description = "Your profile is up to date.", onDismiss = {})
        ArcAlert("Payment failed", tone = ArcAlertTone.Danger)
        ArcEmptyState("No projects yet", "Create a project to start tracking your work.")
    }
}

val DisplayScenes: Map<String, ReferenceScenes.Scene> = mapOf(
    "checkbox" to ReferenceScenes.Scene { changed -> ArcCheckbox(if (changed) ArcCheckState.Checked else ArcCheckState.Unchecked, {}, label = "Email me") },
    "checkbox-mixed" to ReferenceScenes.Scene { changed -> ArcCheckbox(if (changed) ArcCheckState.Indeterminate else ArcCheckState.Checked, {}, label = "Email me") },
    "radio" to ReferenceScenes.Scene(alignTop = true) { changed -> ArcRadioGroup("Plan", plans, if (changed) "scale" else "starter", {}, Modifier.fillMaxWidth()) },
    "progress" to ReferenceScenes.Scene { changed -> ArcProgress(if (changed) 100f else 40f, Modifier.fillMaxWidth(), label = if (changed) "Done" else "Uploading", showValue = true) },
    "badge-swap" to ReferenceScenes.Scene { changed -> ArcBadge(if (changed) "Deployed" else "Pending", tone = if (changed) ArcBadgeTone.Success else ArcBadgeTone.Warning, dot = true) },
    "pagination" to ReferenceScenes.Scene { changed -> ArcPagination(if (changed) 7 else 3, 12, {}) },
    "alert-tone" to ReferenceScenes.Scene { changed ->
        ArcAlert(if (changed) "Back online" else "Connection unstable", Modifier.fillMaxWidth(), tone = if (changed) ArcAlertTone.Success else ArcAlertTone.Warning,
            description = if (changed) "All changes synced." else "Retrying in a few seconds.")
    },
    "breadcrumb-add" to ReferenceScenes.Scene { changed ->
        ArcBreadcrumb(listOf(ArcBreadcrumbItem("Home") {}, ArcBreadcrumbItem("Projects") {}) + if (changed) listOf(ArcBreadcrumbItem("Arc") {}, ArcBreadcrumbItem("Settings")) else listOf(ArcBreadcrumbItem("Arc")), Modifier.fillMaxWidth())
    },
    "avatar-group" to ReferenceScenes.Scene { changed -> ArcAvatarGroup(if (changed) people.take(3) else people, max = 4) },
)
