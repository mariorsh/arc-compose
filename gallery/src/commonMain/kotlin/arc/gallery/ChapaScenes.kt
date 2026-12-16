package arc.gallery

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import arc.compose.motion.ArcMotion
import arc.compose.overlay.ArcDropdownMenu
import arc.compose.overlay.ArcMenuItem
import arc.compose.overlay.rememberAnchor
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcRadius
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme

/** The icons Chapa added to the set, in the order its brief lists them. */
private val chapaIcons = listOf(
    ArcIcon.Mic, ArcIcon.Keyboard, ArcIcon.Volume2, ArcIcon.Pin, ArcIcon.PinOff, ArcIcon.AudioLines, ArcIcon.WifiOff,
    ArcIcon.Cpu, ArcIcon.ListChecks, ArcIcon.Reply, ArcIcon.Lock, ArcIcon.EllipsisVertical, ArcIcon.SquarePen,
)

private val chatMenu = listOf(
    ArcMenuItem("Cambiar título", icon = ArcIcon.Pencil),
    ArcMenuItem("Desfijar chat", icon = ArcIcon.PinOff),
    ArcMenuItem("Eliminar chat", icon = ArcIcon.Trash2, destructive = true, separatorBefore = true),
)

/** The Chapa icons at 16, 20 and 24 dp, one row per size. */
@Composable
fun ChapaIconsPage() {
    val c = ArcTheme.colors
    Column(Modifier.fillMaxSize().background(c.background).padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        for (size in listOf(16, 20, 24)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ArcText("$size", Modifier.width(32.dp), style = ArcTheme.fonts.body(ArcTextSize.xs), color = c.textMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    chapaIcons.forEach { icon -> Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { ArcIconView(icon, size = size.dp, color = c.foreground) } }
                }
            }
        }
    }
}

/** A chat top bar whose ⋮ icon button opens the caller-anchored ArcDropdownMenu. */
@Composable
fun ChapaMenuBar(initiallyOpen: Boolean) {
    val c = ArcTheme.colors
    var open by remember { mutableStateOf(initiallyOpen) }
    val anchor = rememberAnchor()
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val bg by animateColorAsState(if (open || hovered) c.surfaceMuted else c.surfaceMuted.copy(alpha = 0f), ArcMotion.tween(ArcMotion.Duration.fast))
    Box(Modifier.fillMaxSize().background(c.background)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            ArcText("Plan de viaje", Modifier.weight(1f), style = ArcTheme.fonts.body(ArcTextSize.base, FontWeight.Medium), color = c.foreground)
            Box(
                Modifier.then(anchor.modifier).size(44.dp).clip(RoundedCornerShape(ArcRadius.control)).background(bg)
                    .hoverable(source).clickable(interactionSource = source, indication = null) { open = !open },
                contentAlignment = Alignment.Center,
            ) { ArcIconView(ArcIcon.EllipsisVertical, size = 20.dp, color = c.foreground) }
        }
        ArcDropdownMenu(open, { open = it }, anchor, chatMenu, align = arc.compose.overlay.ArcAlign.End, minWidth = 232.dp)
    }
}

val ChapaScenes: Map<String, ReferenceScenes.Scene> = mapOf(
    "chapa-menu" to ReferenceScenes.Scene(alignTop = true) { ChapaMenuBar(initiallyOpen = false) },
)
