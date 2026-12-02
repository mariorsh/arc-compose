package arc.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import arc.compose.components.text.ArcAnimatedCounter
import arc.compose.components.text.ArcCountdown
import arc.compose.components.text.ArcCountdownUnit
import arc.compose.components.text.ArcCountdownVariant
import arc.compose.components.text.ArcExpandableText
import arc.compose.components.text.ArcInViewTitle
import arc.compose.components.text.ArcInViewVariant
import arc.compose.components.text.ArcMetricCard
import arc.compose.components.text.ArcSlotText
import arc.compose.components.text.ArcTextMorph
import arc.compose.components.text.ArcTextReveal
import arc.compose.components.text.ArcTextShimmer
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.CssLineHeight

private const val NOW = 1_796_212_800_000L // 2026-12-02T12:00:00Z
private const val LONG = "Arc is a library of components with motion built in. Every item is plain source you own, built on a small set of design tokens, with keyboard support and a reduced motion path for every animation. Install anything or copy the files by hand."

@Composable private fun headline() = ArcTheme.fonts.display(ArcTextSize.xxl, FontWeight.SemiBold)
@Composable private fun body16() = ArcTheme.fonts.body(ArcTextSize.base)
/** The page's inherited text, as `.t`/body in the web demo, for components that take their font from the page. */
@Composable private fun inherited() = ArcTheme.fonts.body(ArcTextSize.base).copy(color = ArcTheme.colors.foreground)
@Composable private fun slotStyle() = ArcTheme.fonts.body(28.sp, FontWeight.Medium)

@Composable
fun TextPage() {
    Column(Modifier.fillMaxSize().background(ArcTheme.colors.background).padding(24.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {
        ArcTextReveal("Motion that feels considered", headline())
        ArcTextMorph("Published", inherited())
        ArcInViewTitle("Built for the details", headline())
        ArcAnimatedCounter(12480.0, label = "Downloads")
        ArcMetricCard("Revenue", 48200.0, "Compared with last month", Modifier.fillMaxWidth(), change = "+12.4%")
        ArcTextShimmer("Generating summary", inherited(), active = false)
        ArcSlotText("12,480", slotStyle(), numeric = true)
        ArcExpandableText(LONG, Modifier.fillMaxWidth())
        ArcCountdown(NOW + 3 * 86_400_000L + 4 * 3_600_000L + 25 * 60_000L + 9_000L, Modifier.fillMaxWidth(), nowMillis = { NOW })
        ArcCountdown(NOW + 2 * 3_600_000L + 5 * 60_000L, units = listOf(ArcCountdownUnit.Hours, ArcCountdownUnit.Minutes, ArcCountdownUnit.Seconds), variant = ArcCountdownVariant.Compact, nowMillis = { NOW })
    }
}

val TextScenes: Map<String, ReferenceScenes.Scene> = mapOf(
    "text-morph" to ReferenceScenes.Scene { changed -> ArcTextMorph(if (changed) "Published" else "Publish", inherited()) },
    "text-reveal" to ReferenceScenes.Scene { changed -> Box(Modifier.fillMaxWidth()) { if (changed) ArcTextReveal("Motion that feels considered", headline()) } },
    "inview-blur" to ReferenceScenes.Scene { changed -> Box(Modifier.fillMaxWidth()) { if (changed) ArcInViewTitle("Built for the details", headline()) } },
    "inview-word" to ReferenceScenes.Scene { changed -> Box(Modifier.fillMaxWidth()) { if (changed) ArcInViewTitle("Built for the details", headline(), variant = ArcInViewVariant.Word) } },
    "counter" to ReferenceScenes.Scene { changed -> ArcAnimatedCounter(if (changed) 12480.0 else 9875.0, label = "Downloads") },
    "slot-text" to ReferenceScenes.Scene { changed -> ArcSlotText(if (changed) "13,095" else "12,480", slotStyle(), numeric = true, rising = true) },
    "metric-card" to ReferenceScenes.Scene { changed ->
        ArcMetricCard("Revenue", if (changed) 51800.0 else 48200.0, if (changed) "Up from last month" else "Compared with last month", Modifier.fillMaxWidth(), change = if (changed) "+18.1%" else "+12.4%")
    },
    "expandable" to ReferenceScenes.Scene(alignTop = true) { changed -> ArcExpandableText(LONG, Modifier.fillMaxWidth(), expanded = changed) },
    "countdown-done" to ReferenceScenes.Scene { changed ->
        ArcCountdown(if (changed) NOW - 1000 else NOW + 3 * 86_400_000L + 4 * 3_600_000L + 25 * 60_000L + 9_000L, Modifier.fillMaxWidth(), nowMillis = { NOW })
    },
)
