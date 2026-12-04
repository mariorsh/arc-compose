package arc.compose.motion

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent

/**
 * Motion's `layout="position"`: when this element's place in its parent changes, it starts drawn where it was and moves to the new
 * place on [spec]. The jump is applied on the same frame as the layout change, so nothing flickers.
 */
@Composable
fun Modifier.layoutPosition(spec: AnimationSpec<Float>, enabled: Boolean = true): Modifier {
    val scope = rememberCoroutineScope()
    val x = remember { SpringValue(0f) }
    val y = remember { SpringValue(0f) }
    val last = remember { floatArrayOf(Float.NaN, Float.NaN) }
    return this
        .onPlaced { coords ->
            val p = coords.positionInParent()
            if (!last[0].isNaN() && enabled) {
                val dx = last[0] - p.x; val dy = last[1] - p.y
                if (dx != 0f) { x.jump(x.value + dx); x.animateTo(scope, 0f, spec, 0f) }
                if (dy != 0f) { y.jump(y.value + dy); y.animateTo(scope, 0f, spec, 0f) }
            }
            last[0] = p.x; last[1] = p.y
        }
        .graphicsLayer { translationX = x.value; translationY = y.value }
}
