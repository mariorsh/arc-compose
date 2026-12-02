package arc.compose.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Springs this element's width to its content's natural width, without clipping (unlike animateContentSize), the way
 * Arc's ResizeObserver + Motion width does. The first measurement is taken as is.
 */
@Composable
fun Modifier.springWidth(spec: AnimationSpec<Float>, enabled: Boolean = true, centered: Boolean = true): Modifier {
    val width = remember { Animatable(-1f) }
    val scope = rememberCoroutineScope()
    return layout { measurable, constraints ->
        val p = measurable.measure(constraints)
        val target = p.width.toFloat()
        if (width.value < 0f || !enabled) scope.launch { width.snapTo(target) }
        else if (width.targetValue != target) scope.launch { width.animateTo(target, spec) }
        val w = if (width.value < 0f || !enabled) p.width else width.value.roundToInt()
        layout(w, p.height) { p.place(if (centered) (w - p.width) / 2 else 0, 0) }
    }
}
