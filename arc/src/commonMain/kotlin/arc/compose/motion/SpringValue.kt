package arc.compose.motion

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.mutableFloatStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Motion's `MotionValue` for one number: it can jump synchronously (even during measure or placement) or animate from
 * wherever it is, keeping its velocity across retargets. Read [value] in layout or draw to follow it per frame.
 */
class SpringValue(initial: Float) {
    val state: MutableFloatState = mutableFloatStateOf(initial)
    var velocity = 0f
        private set
    private var job: Job? = null
    val value: Float get() = state.floatValue
    val isAnimating: Boolean get() = job?.isActive == true

    fun jump(to: Float) { job?.cancel(); job = null; state.floatValue = to; velocity = 0f }

    fun animateTo(scope: CoroutineScope, to: Float, spec: AnimationSpec<Float>, initialVelocity: Float = velocity) {
        job?.cancel()
        val from = state.floatValue
        job = scope.launch {
            animate(from, to, initialVelocity, spec) { value, v -> state.floatValue = value; velocity = v }
            velocity = 0f
        }
    }
}
