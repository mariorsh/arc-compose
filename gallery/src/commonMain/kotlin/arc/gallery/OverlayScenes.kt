package arc.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import arc.compose.components.ArcButton
import arc.compose.components.ArcButtonVariant
import arc.compose.overlay.ArcDialog
import arc.compose.overlay.ArcHoverCard
import arc.compose.overlay.ArcHoverCardProfile
import arc.compose.overlay.ArcHoverStat
import arc.compose.overlay.ArcContextMenu
import arc.compose.theme.ArcIcon
import arc.compose.overlay.ArcDropdownMenu
import arc.compose.overlay.ArcMenuItem
import arc.compose.overlay.ArcSelect
import arc.compose.overlay.ArcSelectOption
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import arc.compose.overlay.ArcPopover
import arc.compose.overlay.ArcTooltip
import arc.compose.overlay.rememberAnchor
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme

@Composable private fun note() = ArcTheme.fonts.body(ArcTextSize.sm)

private val menuItems = listOf(
    ArcMenuItem("Rename", icon = ArcIcon.Pencil), ArcMenuItem("Duplicate", icon = ArcIcon.Copy), ArcMenuItem("Archive", icon = ArcIcon.Archive),
    ArcMenuItem("Delete", icon = ArcIcon.Trash2, destructive = true, separatorBefore = true),
)
private val regions = listOf(
    ArcSelectOption("eu", "Europe (Frankfurt)"), ArcSelectOption("us", "United States (Virginia)"), ArcSelectOption("ap", "Asia Pacific (Tokyo)"),
    ArcSelectOption("sa", "South America (São Paulo)", disabled = true),
)

private val splitActions = listOf(ArcMenuItem("Copy as Markdown", icon = ArcIcon.Copy), ArcMenuItem("Duplicate", icon = ArcIcon.Archive), ArcMenuItem("Delete page", icon = ArcIcon.Trash2, destructive = true))

private val notes = listOf(
    arc.compose.overlay.ArcNotification("1", "Deploy finished", "2m", "Version 2.4 is live in production.", tone = arc.compose.overlay.ArcNotificationTone.Success),
    arc.compose.overlay.ArcNotification("2", "New comment", "14m"),
    arc.compose.overlay.ArcNotification("3", "Usage at 80%", "1h", "You are close to your monthly limit.", tone = arc.compose.overlay.ArcNotificationTone.Warning),
    arc.compose.overlay.ArcNotification("4", "Weekly report", "Mon", read = true),
)

val OverlayScenes: Map<String, ReferenceScenes.Scene> = mapOf(


    "split-morph" to ReferenceScenes.Scene { changed ->
        arc.compose.components.ArcSplitButton(if (changed) "Copied" else "Copy page", splitActions, {}, icon = if (changed) ArcIcon.Check else ArcIcon.Copy)
    },
    "split-menu" to ReferenceScenes.Scene(alignTop = true) {
        Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.TopEnd) { arc.compose.components.ArcSplitButton("Copy page", splitActions, {}, icon = ArcIcon.Copy) }
    },
    "toast-stack" to ReferenceScenes.Scene(alignTop = true) { changed ->
        val stack = arc.compose.overlay.rememberToastStack()
        androidx.compose.runtime.LaunchedEffect(Unit) {
            stack.toast("Deployed to production", arc.compose.overlay.ArcToastType.Success, "Version 2.4 is live.", duration = Long.MAX_VALUE)
            stack.toast("New comment", arc.compose.overlay.ArcToastType.Info, "Ada replied to your note.", duration = Long.MAX_VALUE)
        }
        androidx.compose.runtime.LaunchedEffect(changed) { if (changed) stack.toast("Uploading files", arc.compose.overlay.ArcToastType.Loading, "3 of 12 done.") }
        Box(Modifier.fillMaxWidth().height(320.dp)) { arc.compose.overlay.ArcToastStack(stack) }
    },
    "bottom-sheet" to ReferenceScenes.Scene(alignTop = true) { changed ->
        Box(Modifier.fillMaxWidth().height(640.dp), contentAlignment = Alignment.Center) { ArcButton("Open", {}) }
        arc.compose.overlay.ArcBottomSheet(changed, {}, "Share", description = "Send this project to your team.") {
            ArcText("Anyone with the link can view it.", style = note(), color = ArcTheme.colors.textSecondary)
        }
    },
    "toast" to ReferenceScenes.Scene { changed ->
        Box(Modifier.fillMaxWidth().padding(24.dp)) { arc.compose.components.ArcToast("Changes saved", description = "Your profile is up to date.", open = changed, durationMs = 0) }
    },
    "hover-card" to ReferenceScenes.Scene(alignTop = true) {
        Box(Modifier.padding(24.dp)) {
            ArcHoverCard(openDelayMs = 100, trigger = { m ->
                ArcText("@ada", m.padding(horizontal = 2.dp, vertical = 4.dp), style = ArcTheme.fonts.control(ArcTextSize.sm, FontWeight.Medium), color = ArcTheme.colors.accentStrong)
            }) {
                ArcHoverCardProfile("Ada Lovelace", "Analyst", "Writes the first algorithms meant for a machine.", listOf(ArcHoverStat("Notes", "12"), ArcHoverStat("Followers", "2.4k")))
            }
        }
    },
    "context-menu" to ReferenceScenes.Scene(alignTop = true) {
        ArcContextMenu(menuItems, Modifier.fillMaxWidth().height(300.dp)) {
            Box(Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) { ArcText("Right click anywhere", style = note(), color = ArcTheme.colors.textMuted) }
        }
    },
    "dropdown" to ReferenceScenes.Scene(alignTop = true) {
        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.TopEnd) { ArcDropdownMenu("Options", menuItems) }
    },
    "select" to ReferenceScenes.Scene(alignTop = true) {
        var v by remember { mutableStateOf<String?>("us") }
        ArcSelect("Region", regions, v, { v = it }, Modifier.fillMaxWidth().padding(24.dp), description = "Where your data is stored.")
    },
    "popover" to ReferenceScenes.Scene(alignTop = true) { changed ->
        val anchor = rememberAnchor()
        Box(Modifier.padding(24.dp)) {
            ArcButton("Share", {}, anchor.modifier, variant = ArcButtonVariant.Secondary)
            ArcPopover(changed, {}, anchor) {
                ArcText("Share this project", style = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium), color = ArcTheme.colors.foreground)
                ArcText("Anyone with the link can view it.", Modifier.padding(top = 4.dp), style = note(), color = ArcTheme.colors.textSecondary)
            }
        }
    },
    "tooltip" to ReferenceScenes.Scene(alignTop = true) {
        Box(Modifier.fillMaxWidth().height(160.dp).padding(bottom = 20.dp), contentAlignment = Alignment.BottomCenter) {
            ArcTooltip("Copy to clipboard") { m -> ArcButton("Copy", {}, m, variant = ArcButtonVariant.Secondary) }
        }
    },
    "dialog" to ReferenceScenes.Scene(alignTop = true) { changed ->
        Box(Modifier.fillMaxWidth().height(420.dp), contentAlignment = Alignment.Center) { ArcButton("Open", {}) }
        ArcDialog(changed, {}, "Delete project", description = "This permanently removes the project and its files.") {
            ArcText("Type the project name to confirm.", style = note(), color = ArcTheme.colors.textSecondary)
        }
    },
)

@Composable
fun DialogOpenPage() {
    Box(Modifier.fillMaxSize().background(ArcTheme.colors.background), contentAlignment = Alignment.Center) { ArcButton("Open", {}) }
    ArcDialog(true, {}, "Delete project", description = "This permanently removes the project and its files.") {
        ArcText("Type the project name to confirm.", style = note(), color = ArcTheme.colors.textSecondary)
    }
}

@Composable
fun DrawerOpenPage() {
    Box(Modifier.fillMaxSize().background(ArcTheme.colors.background), contentAlignment = Alignment.Center) { ArcButton("Open", {}) }
    arc.compose.overlay.ArcDrawer(true, {}, "Filters", description = "Narrow the list by status and owner.") {
        ArcText("Show archived projects too.", style = note(), color = ArcTheme.colors.textSecondary)
    }
}

@Composable
fun CommandPalettePage() {
    val commands = listOf(
        arc.compose.overlay.ArcCommandItem("new", "New project", "Start from a template", "Projects", icon = ArcIcon.Plus, shortcut = "⌘ N"),
        arc.compose.overlay.ArcCommandItem("search", "Search projects", group = "Projects", icon = ArcIcon.Search, shortcut = "⌘ P"),
        arc.compose.overlay.ArcCommandItem("invite", "Invite teammates", "Share access", "Team", icon = ArcIcon.Users),
        arc.compose.overlay.ArcCommandItem("theme", "Toggle dark mode", group = "Preferences", icon = ArcIcon.Moon, shortcut = "Shift+D"),
        arc.compose.overlay.ArcCommandItem("settings", "Open settings", group = "Preferences", icon = ArcIcon.Settings),
        arc.compose.overlay.ArcCommandItem("logout", "Log out", group = "Account", icon = ArcIcon.LogOut),
    )
    Box(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp)) { arc.compose.overlay.ArcCommandPalette(commands, onClose = {}) }
}

@Composable
fun NotificationsPage() {
    Box(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(top = 16.dp), contentAlignment = Alignment.TopCenter) { arc.compose.overlay.ArcNotificationCenter(notes, open = true) }
}

@Composable
fun CookiePage(panel: Boolean) {
    Box(Modifier.fillMaxSize().background(ArcTheme.colors.background))
    arc.compose.overlay.ArcCookieConsent(if (panel) arc.compose.overlay.ArcCookieMode.Panel else arc.compose.overlay.ArcCookieMode.Bar, {})
}
