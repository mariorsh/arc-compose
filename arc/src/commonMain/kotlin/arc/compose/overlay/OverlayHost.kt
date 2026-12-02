package arc.compose.overlay

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import arc.compose.motion.cssBlurRadiusPx

/**
 * A portal: overlays (popovers, menus, tooltips, dialogs, sheets, toasts) render here, above the app, in the same window.
 * Being in the same window lets a modal blur the page behind it exactly like CSS `backdrop-filter`, and keeps overlays
 * inside screenshots. ArcTheme installs one; nested themes reuse it.
 */
@Stable
class OverlayHost internal constructor() {
    internal class Entry(val id: Any, val z: Float, val content: @Composable BoxScope.() -> Unit)
    internal val entries = mutableStateListOf<Entry>()
    /** The host's own coordinates, to position overlays against their anchors. */
    var coordinates: LayoutCoordinates? by mutableStateOf(null)
        internal set
    /** Backdrop blur requested by open modals; the strongest wins. */
    internal val backdrops = mutableStateListOf<Pair<Any, () -> Dp>>()
    /** Panels that close on a press outside them (Radix's onPointerDownOutside), with the areas that do not count as outside. */
    internal class Dismissable(val inside: () -> List<Rect>, val onDismiss: () -> Unit)
    internal val dismissables = mutableStateListOf<Dismissable>()

    /** An anchor's bounds in host space. */
    fun boundsOf(anchor: LayoutCoordinates?): Rect? {
        val host = coordinates ?: return null
        if (anchor == null || !anchor.isAttached || !host.isAttached) return null
        return host.localBoundingBoxOf(anchor, clipBounds = false)
    }
}

val LocalOverlayHost = compositionLocalOf<OverlayHost?> { null }

/** Installs a host around [content] unless one is already present. */
@Composable
fun OverlayHostProvider(content: @Composable () -> Unit) {
    if (LocalOverlayHost.current != null) { content(); return }
    val host = remember { OverlayHost() }
    CompositionLocalProvider(LocalOverlayHost provides host) {
        Box(
            Modifier.onGloballyPositioned { host.coordinates = it }
                // The root sees every press before its children and never consumes it, so a press outside an open panel
                // both closes the panel and still reaches what was pressed.
                .pointerInput(host) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        host.dismissables.toList().forEach { d -> if (d.inside().none { it.contains(down.position) }) d.onDismiss() }
                    }
                },
            propagateMinConstraints = true,
        ) {
            Box(
                Modifier.graphicsLayer {
                    val blur = host.backdrops.maxOfOrNull { it.second() } ?: 0.dp
                    val r = cssBlurRadiusPx(blur)
                    renderEffect = if (r > .01f) BlurEffect(r, r, TileMode.Clamp) else null
                },
                propagateMinConstraints = true,
            ) { content() }
            host.entries.sortedBy { it.z }.forEach { e -> Box(Modifier.zIndex(e.z), propagateMinConstraints = true) { e.content(this) } }
        }
    }
}

/**
 * Renders [content] in the overlay host while this call is in composition. The content keeps reading the caller's state.
 * Without a host (no ArcTheme above), it renders in place.
 */
@Composable
fun Portal(z: Float = 50f, content: @Composable BoxScope.() -> Unit) {
    val host = LocalOverlayHost.current
    if (host == null) { Box { content() }; return }
    val latest by rememberUpdatedState(content)
    val id = remember { Any() }
    DisposableEffect(host) {
        val entry = OverlayHost.Entry(id, z) { latest(this) }
        host.entries.add(entry)
        onDispose { host.entries.remove(entry) }
    }
}

/** While composed, blurs the page behind the overlays by [amount] (a CSS blur length that may animate). */
@Composable
fun BackdropBlur(amount: () -> Dp) {
    val host = LocalOverlayHost.current ?: return
    val latest by rememberUpdatedState(amount)
    val id = remember { Any() }
    DisposableEffect(host) {
        val entry = id to { latest() }
        host.backdrops.add(entry)
        onDispose { host.backdrops.remove(entry) }
    }
}

/** While composed, a press outside [inside] (host space) calls [onDismiss]. */
@Composable
fun DismissOnOutsidePress(inside: () -> List<Rect>, onDismiss: () -> Unit) {
    val host = LocalOverlayHost.current ?: return
    val latestInside by rememberUpdatedState(inside)
    val latestDismiss by rememberUpdatedState(onDismiss)
    DisposableEffect(host) {
        val d = OverlayHost.Dismissable({ latestInside() }, { latestDismiss() })
        host.dismissables.add(d)
        onDispose { host.dismissables.remove(d) }
    }
}
