package arc.compose.overlay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import arc.compose.components.ArcButton
import arc.compose.components.ArcButtonSize
import arc.compose.components.ArcButtonVariant
import arc.compose.components.ArcSwitch
import arc.compose.components.fields.GhostIconButton
import arc.compose.motion.ArcMotion
import arc.compose.motion.ArcSpring
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.delayed
import arc.compose.motion.presence
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcShadow
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.ShadowLayer
import arc.compose.theme.boxShadow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class ArcCookieCategory(val id: String, val label: String, val description: String? = null, val required: Boolean = false, val defaultEnabled: Boolean = false)
enum class ArcCookieMode { Bar, Panel, Chip }
enum class ArcCookieAction { AcceptAll, RejectAll, Save }

val DefaultCookieCategories = listOf(
    ArcCookieCategory("necessary", "Strictly necessary", "Sign-in, security, and your cart. The site can't work without these.", required = true),
    ArcCookieCategory("preferences", "Preferences", "Remember your language, region, and display settings."),
    ArcCookieCategory("analytics", "Analytics", "Count visits and see which pages help, only in aggregate."),
    ArcCookieCategory("marketing", "Marketing", "Measure campaigns and show relevant ads on other sites."),
)

private val Grow = ArcSpring.visual(.46f)
private val Shrink = ArcSpring.visual(.38f)

/**
 * Port of registry/components/cookie-consent: one surface springs its position, size and corner between a bar, a
 * preferences panel and a round reopen button (growing on a .46s spring, shrinking on .38s), while the faces cross-fade
 * in place. Optional categories start off and refusing is one tap, as easy as accepting.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArcCookieConsent(
    mode: ArcCookieMode?,
    onModeChange: (ArcCookieMode?) -> Unit,
    onChoose: (ArcCookieAction, Map<String, Boolean>) -> Unit = { _, _ -> },
    categories: List<ArcCookieCategory> = DefaultCookieCategories,
    message: String = "We use essential cookies to run this site. With your OK, we'd also use optional ones to remember settings and learn what helps.",
    showReopenButton: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val draft = remember { mutableStateMapOf<String, Boolean>().apply { categories.forEach { put(it.id, it.required || it.defaultEnabled) } } }
    fun choose(action: ArcCookieAction) {
        categories.forEach { if (!it.required) draft[it.id] = when (action) { ArcCookieAction.AcceptAll -> true; ArcCookieAction.RejectAll -> false; ArcCookieAction.Save -> draft[it.id] == true } }
        onChoose(action, draft.toMap()); onModeChange(if (showReopenButton) ArcCookieMode.Chip else null)
    }
    // Surface presence: rises 24dp from .98 on a .5s spring.
    val presenceY = remember { Animatable(24f) }; val presenceScale = remember { Animatable(.98f) }; val presenceAlpha = remember { Animatable(0f) }
    var mounted by remember { mutableStateOf(mode != null) }
    LaunchedEffect(mode != null) {
        if (mode != null) {
            mounted = true
            if (reduced) { presenceY.snapTo(0f); presenceScale.snapTo(1f); presenceAlpha.animateTo(1f, tween(160)); return@LaunchedEffect }
            launch { presenceY.animateTo(0f, ArcSpring.visual(.5f).spec()) }; launch { presenceScale.animateTo(1f, ArcSpring.visual(.5f).spec()) }
            presenceAlpha.animateTo(1f, tween(240, easing = ArcMotion.Ease.enter))
        } else if (mounted) {
            if (!reduced) { launch { presenceY.animateTo(12f, tween(180, easing = ArcMotion.Ease.standard)) }; launch { presenceScale.animateTo(.96f, tween(180, easing = ArcMotion.Ease.standard)) } }
            presenceAlpha.animateTo(0f, tween(if (reduced) 120 else 180, easing = ArcMotion.Ease.standard)); mounted = false
        }
    }
    if (!mounted && mode == null) return
    var lastMode by remember { mutableStateOf(mode ?: ArcCookieMode.Bar) }
    if (mode != null) lastMode = mode
    val heights = remember { mutableStateMapOf<ArcCookieMode, Float>() }
    Portal(z = 60f) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.BottomStart) {
            val layer = maxWidth
            val widths = mapOf(ArcCookieMode.Bar to minOf(layer, 660.dp), ArcCookieMode.Panel to minOf(layer, 420.dp), ArcCookieMode.Chip to 44.dp)
            fun place(w: Dp, m: ArcCookieMode) = if (m == ArcCookieMode.Chip) 0.dp else (layer - w) / 2
            val sx = remember { Animatable(0f) }; val sw = remember { Animatable(0f) }; val sh = remember { Animatable(0f) }; val sr = remember { Animatable(22f) }
            var ready by remember { mutableStateOf(false) }
            val target = lastMode
            val th = if (target == ArcCookieMode.Chip) 44f else heights[target] ?: 0f
            LaunchedEffect(target, th, layer) {
                if (th <= 0f) return@LaunchedEffect
                val w = widths.getValue(target).value; val x = place(widths.getValue(target), target).value
                val r = when (target) { ArcCookieMode.Chip -> 22f; ArcCookieMode.Panel -> 26f; ArcCookieMode.Bar -> 22f }
                if (!ready || reduced) { sx.snapTo(x); sw.snapTo(w); sh.snapTo(th); sr.snapTo(r); ready = true; return@LaunchedEffect }
                val spec = (if (w * th >= sw.value * sh.value) Grow else Shrink).spec<Float>()
                launch { sx.animateTo(x, spec) }; launch { sw.animateTo(w, spec) }; launch { sh.animateTo(th, spec) }; launch { sr.animateTo(r, spec) }
            }
            val shape = RoundedCornerShape(sr.value.dp)
            Box(
                modifier.graphicsLayer { translationY = presenceY.value.dp.toPx(); scaleX = presenceScale.value; scaleY = presenceScale.value; alpha = presenceAlpha.value; transformOrigin = TransformOrigin(.5f, 1f) }
                    .layout { m, cs ->
                        val w = sw.value.dp.roundToPx(); val h = sh.value.dp.roundToPx()
                        val p = m.measure(androidx.compose.ui.unit.Constraints.fixed(w.coerceAtLeast(1), h.coerceAtLeast(1)))
                        layout(cs.maxWidth, h) { p.place(sx.value.dp.roundToPx(), 0) }
                    }
                    .boxShadow(ArcShadow(listOf(ShadowLayer(0.dp, 0.dp, c.border, spread = 1.dp)) + ArcTheme.shadows.floating.layers), shape)
                    .background(c.surfaceRaised, shape).clip(shape),
            ) {
                // Faces sit on the bottom edge at their final width, so the surface grows upward into them.
                PopSwap(target, Modifier.matchParentSize().wrapBottom(), Alignment.BottomCenter) { face ->
                    val m = if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(tween(160)), MotionSpecs.all(tween(100)))
                    else presence(MotionFrame(alpha = 0f, y = 10.dp, blur = ArcMotion.Blur.soft.dp), MotionFrame(alpha = 0f, y = 4.dp, blur = ArcMotion.Blur.soft.dp),
                        MotionSpecs(delayed(40, tween(220, easing = ArcMotion.Ease.enter)), ArcSpring.visual(.42f).spec(), delayed(40, tween(260, easing = ArcMotion.Ease.enter))),
                        MotionSpecs.all(tween(120, easing = ArcMotion.Ease.standard)))
                    Box(m.requiredWidth(widths.getValue(face)).wrapNatural().onSizeChanged { heights[face] = with(density) { it.height.toDp().value } }) {
                        when (face) {
                            ArcCookieMode.Bar -> CookieBar(message, widths.getValue(face) < 560.dp, onCustomize = { onModeChange(ArcCookieMode.Panel) }) { choose(it) }
                            ArcCookieMode.Panel -> CookiePanel(categories, draft, widths.getValue(face) >= 340.dp, onClose = { onModeChange(ArcCookieMode.Bar) }) { choose(it) }
                            ArcCookieMode.Chip -> Box(Modifier.size(44.dp).clip(CircleShape).clickable { onModeChange(ArcCookieMode.Panel) }, contentAlignment = Alignment.Center) {
                                ArcIconView(ArcIcon.Cookie, size = 20.dp, color = c.foreground, strokeWidth = 1.75f)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Faces keep their natural height whatever height the surface is passing through, pinned to its bottom edge. */
private fun Modifier.wrapBottom() = layout { m, cs ->
    val p = m.measure(androidx.compose.ui.unit.Constraints())
    // Pinned bottom-left: the surface grows upward and rightward into the face (centred faces are placed by the surface x).
    layout(cs.maxWidth, cs.maxHeight) { p.place(0, cs.maxHeight - p.height) }
}
private fun Modifier.wrapNatural() = layout { m, cs ->
    val p = m.measure(cs.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
    layout(p.width, p.height) { p.place(0, 0) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CookieBar(message: String, stack: Boolean, onCustomize: () -> Unit, onChoose: (ArcCookieAction) -> Unit) {
    val c = ArcTheme.colors
    val msg = ArcTheme.fonts.body(ArcTextSize.sm)
    val buttons = @Composable { m: Modifier ->
        ArcButton("Customize", onCustomize, m, variant = ArcButtonVariant.Ghost, size = ArcButtonSize.Sm)
    }
    if (!stack) Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 10.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        ArcText(message, Modifier.weight(1f), style = msg, color = c.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            buttons(Modifier)
            ArcButton("Reject all", { onChoose(ArcCookieAction.RejectAll) }, variant = ArcButtonVariant.Secondary, size = ArcButtonSize.Sm)
            ArcButton("Accept all", { onChoose(ArcCookieAction.AcceptAll) }, variant = ArcButtonVariant.Secondary, size = ArcButtonSize.Sm)
        }
    } else Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ArcText(message, style = msg, color = c.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            buttons(Modifier)
            ArcButton("Reject all", { onChoose(ArcCookieAction.RejectAll) }, Modifier.weight(1f), variant = ArcButtonVariant.Secondary, size = ArcButtonSize.Sm)
            ArcButton("Accept all", { onChoose(ArcCookieAction.AcceptAll) }, Modifier.weight(1f), variant = ArcButtonVariant.Secondary, size = ArcButtonSize.Sm)
        }
    }
}

@Composable
private fun CookiePanel(categories: List<ArcCookieCategory>, draft: MutableMap<String, Boolean>, wide: Boolean, onClose: () -> Unit, onChoose: (ArcCookieAction) -> Unit) {
    val c = ArcTheme.colors
    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 0.dp).layout { m, cs -> val p = m.measure(cs); layout(p.width, p.height - 10.dp.roundToPx()) { p.place(0, -4.dp.roundToPx()) } },
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ArcText("Cookie preferences", style = ArcTheme.fonts.body(ArcTextSize.base, FontWeight.Medium), color = c.foreground)
            Box(Modifier.layout { m, cs -> val p = m.measure(cs); layout((p.width - 8.dp.roundToPx()).coerceAtLeast(0), p.height) { p.place(0, 0) } }) {
                GhostIconButton(ArcIcon.X, 32.dp, 16.dp, "Close preferences", 1f, pill = true, strokeWidth = 1.75f, restColor = c.textSecondary, onClick = onClose)
            }
        }
        ArcText("Choose which optional cookies we can use. You can change this any time.", style = ArcTheme.fonts.body(ArcTextSize.sm), color = c.textSecondary)
        Column(Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState()).layout { m, cs ->
            val e = 6.dp.roundToPx(); val p = m.measure(cs.copy(maxWidth = cs.maxWidth + 2 * e, minWidth = cs.minWidth + 2 * e)); layout(p.width - 2 * e, p.height) { p.place(-e, 0) } }) {
            categories.forEachIndexed { i, cat ->
                Row(Modifier.fillMaxWidth().drawBehind { if (i > 0) drawLine(c.borderSubtle, Offset(0f, .5.dp.toPx()), Offset(size.width, .5.dp.toPx()), 1.dp.toPx()) }.padding(horizontal = 6.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        ArcText(cat.label, style = ArcTheme.fonts.body(ArcTextSize.sm, FontWeight.Medium), color = c.foreground)
                        if (cat.description != null) ArcText(cat.description, style = ArcTheme.fonts.body(ArcTextSize.xs), color = c.textMuted)
                    }
                    if (cat.required) ArcText("Always on", style = ArcTheme.fonts.body(ArcTextSize.xs), color = c.textMuted, maxLines = 1)
                    else ArcSwitch(draft[cat.id] == true, { draft[cat.id] = it })
                }
            }
        }
        Column(Modifier.fillMaxWidth().drawBehind { drawLine(c.borderSubtle, Offset(0f, .5.dp.toPx()), Offset(size.width, .5.dp.toPx()), 1.dp.toPx()) }.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (wide) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ArcButton("Reject all", { onChoose(ArcCookieAction.RejectAll) }, variant = ArcButtonVariant.Secondary, size = ArcButtonSize.Sm)
                ArcButton("Accept all", { onChoose(ArcCookieAction.AcceptAll) }, variant = ArcButtonVariant.Secondary, size = ArcButtonSize.Sm)
                ArcButton("Save choices", { onChoose(ArcCookieAction.Save) }, Modifier.weight(1f), size = ArcButtonSize.Sm)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ArcButton("Reject all", { onChoose(ArcCookieAction.RejectAll) }, Modifier.weight(1f), variant = ArcButtonVariant.Secondary, size = ArcButtonSize.Sm)
                    ArcButton("Accept all", { onChoose(ArcCookieAction.AcceptAll) }, Modifier.weight(1f), variant = ArcButtonVariant.Secondary, size = ArcButtonSize.Sm)
                }
                ArcButton("Save choices", { onChoose(ArcCookieAction.Save) }, Modifier.fillMaxWidth(), size = ArcButtonSize.Sm)
            }
        }
    }
}
