package arc.compose.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.presence
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.boxShadow
import arc.compose.theme.ArcShadow
import arc.compose.theme.ShadowLayer

enum class ArcAvatarSize(internal val box: Dp, internal val font: TextUnit, internal val status: Dp, internal val statusBorder: Dp, internal val statusInset: Dp) {
    Sm(28.dp, 10.sp, 8.dp, 1.5.dp, 0.dp), Md(36.dp, 12.sp, 10.dp, 2.dp, 0.dp), Lg(48.dp, 14.sp, 12.dp, 2.dp, 0.dp), Xl(88.dp, 22.sp, 14.dp, 2.dp, 4.dp),
}
enum class ArcAvatarStatus { Online, Offline }

internal fun initials(name: String) = name.trim().split(Regex("\\s+")).take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("")

/** Port of registry/components/avatar: a photo or initials, with a status dot that springs in. */
@Composable
fun ArcAvatar(
    name: String,
    modifier: Modifier = Modifier,
    image: Painter? = null,
    size: ArcAvatarSize = ArcAvatarSize.Md,
    status: ArcAvatarStatus? = null,
    ringColor: Color? = null,
    ringWidth: Dp = 1.dp,
) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    Box(modifier.size(size.box).semantics { contentDescription = name + (status?.let { ", ${it.name.lowercase()}" } ?: "") }) {
        Box(Modifier.fillMaxSize().clip(CircleShape).background(c.surfaceMuted).border(ringWidth, ringColor ?: c.border, CircleShape), contentAlignment = Alignment.Center) {
            if (image != null) Image(image, null, Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
            else ArcText(initials(name), style = ArcTheme.fonts.body(size.font, FontWeight.Medium), color = c.foreground)
        }
        AnimatedVisibility(status != null, Modifier.align(Alignment.BottomEnd).offset(-size.statusInset, -size.statusInset).zIndex(2f), enter = EnterTransition.None, exit = ExitTransition.None) {
            var last by remember { mutableStateOf(status ?: ArcAvatarStatus.Online) }
            if (status != null) last = status
            val m = if (reduced) Modifier else presence(
                MotionFrame(alpha = 0f, scale = .6f), MotionFrame(alpha = 0f, scale = .6f),
                MotionSpecs.all(ArcMotion.Spring.snappy.spec()), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast)),
            )
            Box(
                m.size(size.status)
                    .boxShadow(ArcShadow(listOf(ShadowLayer(0.dp, 0.dp, mixOklab(c.border, Color.Transparent, .7f), spread = 1.dp))), CircleShape)
                    .background(if (last == ArcAvatarStatus.Online) c.success else c.textMuted, CircleShape)
                    .border(size.statusBorder, c.surface, CircleShape),
            )
        }
    }
}

data class ArcAvatarMember(val name: String, val image: Painter? = null, val status: ArcAvatarStatus? = null)

/**
 * Port of registry/components/avatar-group: overlapping avatars; a person joining or leaving opens or closes their slot,
 * the overflow count rolls the way it moved, and on hover a person comes forward with a crisp ring and their name.
 */
@Composable
fun ArcAvatarGroup(members: List<ArcAvatarMember>, modifier: Modifier = Modifier, max: Int = 4, size: ArcAvatarSize = ArcAvatarSize.Md, label: String = "Team members") {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val visible = members.take(max.coerceAtLeast(0))
    val overflow = (members.size - visible.size).coerceAtLeast(0)
    var shownOverflow by remember { mutableStateOf(overflow) }
    var direction by remember { mutableStateOf(1) }
    if (shownOverflow != overflow) { direction = if (overflow < shownOverflow) -1 else 1; shownOverflow = overflow }
    // Every name that has ever been shown keeps a slot, so leavers can close theirs.
    val known = remember { mutableStateOf(visible.map { it.name }) }
    val order = (known.value + visible.map { it.name }).distinct()
    known.value = order
    val byName = remember { mutableMapOf<String, ArcAvatarMember>() }
    visible.forEach { byName[it.name] = it }
    val slot = { show: Boolean -> show }
    Row(modifier.padding(start = 6.dp).semantics { contentDescription = label }, verticalAlignment = Alignment.CenterVertically) {
        for (name in order) key(name) {
            val present = visible.any { it.name == name }
            GroupSlot(present, reduced) {
                val m = byName.getValue(name)
                Lift(m.name) { hovered -> ArcAvatar(m.name, image = m.image, size = size, status = m.status, ringColor = c.surface, ringWidth = 2.dp, modifier = Modifier.ring(if (hovered) c.borderStrong else c.border)) }
            }
        }
        GroupSlot(overflow > 0, reduced) {
            Lift(null) { hovered ->
                Box(
                    Modifier.size(size.box).ring(if (hovered) c.borderStrong else c.border).clip(CircleShape).background(c.surfaceMuted).border(2.dp, c.surface, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    val em = with(LocalDensity.current) { size.font.toDp() }
                    PopSwap(shownOverflow, alignment = Alignment.Center) { n ->
                        val d = direction
                        val m = if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(tween(ArcMotion.Duration.instant)), MotionSpecs.all(tween(ArcMotion.Duration.instant)))
                        else presence(
                            MotionFrame(alpha = 0f, y = em * (.4f * d), blur = ArcMotion.Blur.subtle.dp), MotionFrame(alpha = 0f, y = em * (-.4f * d), blur = ArcMotion.Blur.subtle.dp),
                            MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast)),
                        )
                        ArcText("+$n", m, style = ArcTheme.fonts.body(size.font, FontWeight.Medium).copy(fontFeatureSettings = "tnum"), color = c.textSecondary)
                    }
                }
            }
        }
    }
}

/** The 1px ring outside the 2px surface border (`box-shadow: 0 0 0 1px`), which hover darkens. */
@Composable
private fun Modifier.ring(color: Color): Modifier {
    val animated by animateColorAsState(color, if (ArcTheme.reducedMotion) snap() else ArcMotion.tween(ArcMotion.Duration.fast))
    return boxShadow(ArcShadow(listOf(ShadowLayer(0.dp, 0.dp, animated, spread = 1.dp))), CircleShape)
}

/** A person's slot opens and closes its width on the morph spring, with a small scale and fade. */
@Composable
private fun GroupSlot(visible: Boolean, reduced: Boolean, content: @Composable () -> Unit) {
    val state = remember { MutableTransitionState(visible) }
    state.targetState = visible
    val morph = ArcMotion.Spring.morph
    AnimatedVisibility(
        state,
        enter = if (reduced) EnterTransition.None else expandHorizontally(morph.spec(IntSize(1, 1)), Alignment.Start) + fadeIn(morph.spec()) + scaleIn(morph.spec(), .9f),
        exit = if (reduced) ExitTransition.None else shrinkHorizontally(morph.spec(IntSize(1, 1)), Alignment.Start) + fadeOut(morph.spec()) + scaleOut(morph.spec(), .9f),
    ) { content() }
}

/** Overlap (-6dp) and, on hover, the name above the stack, outside the layout. */
@Composable
private fun Lift(name: String?, content: @Composable (hovered: Boolean) -> Unit) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val tipAlpha by animateFloatAsState(if (hovered) 1f else 0f, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast, delayMs = if (hovered) 60 else 0))
    val tipRise by animateFloatAsState(if (hovered || reduced) 0f else 3f, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast, delayMs = if (hovered) 60 else 0))
    Box(Modifier.layout { m, cst -> val p = m.measure(cst); val o = 6.dp.roundToPx(); layout(p.width - o, p.height) { p.place(-o, 0) } }.zIndex(if (hovered) 1f else 0f).hoverable(source)) {
        content(hovered)
        if (name != null && tipAlpha > 0f) Box(
            Modifier.align(Alignment.TopCenter).wrapContentSize(unbounded = true)
                .layout { m, cst -> val p = m.measure(cst.copy(minWidth = 0, maxWidth = Int.MAX_VALUE)); layout(0, 0) { p.place(-p.width / 2, -p.height - 8.dp.roundToPx()) } }
                .graphicsLayer { alpha = tipAlpha; translationY = tipRise.dp.toPx() }
                .background(c.foreground, CircleShape).padding(horizontal = 8.dp, vertical = 4.dp),
        ) { ArcText(name, style = ArcTheme.fonts.body(ArcTextSize.xs, FontWeight.Medium), color = c.background, maxLines = 1) }
    }
}
