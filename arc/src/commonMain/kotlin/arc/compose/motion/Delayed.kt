package arc.compose.motion

import androidx.compose.animation.core.AnimationVector
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.VectorizedFiniteAnimationSpec

/** Motion's `delay` for any spec, springs included: holds the start value for [delayMs], then runs [spec]. */
fun <T> delayed(delayMs: Int, spec: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> = DelayedSpec(delayMs, spec)

private class DelayedSpec<T>(private val delayMs: Int, private val spec: FiniteAnimationSpec<T>) : FiniteAnimationSpec<T> {
    override fun <V : AnimationVector> vectorize(converter: TwoWayConverter<T, V>): VectorizedFiniteAnimationSpec<V> =
        VectorizedDelayed(delayMs * 1_000_000L, spec.vectorize(converter))
}

private class VectorizedDelayed<V : AnimationVector>(private val delayNanos: Long, private val inner: VectorizedFiniteAnimationSpec<V>) : VectorizedFiniteAnimationSpec<V> {
    override fun getValueFromNanos(playTimeNanos: Long, initialValue: V, targetValue: V, initialVelocity: V): V =
        if (playTimeNanos < delayNanos) initialValue else inner.getValueFromNanos(playTimeNanos - delayNanos, initialValue, targetValue, initialVelocity)

    override fun getVelocityFromNanos(playTimeNanos: Long, initialValue: V, targetValue: V, initialVelocity: V): V =
        if (playTimeNanos < delayNanos) initialVelocity else inner.getVelocityFromNanos(playTimeNanos - delayNanos, initialValue, targetValue, initialVelocity)

    override fun getDurationNanos(initialValue: V, targetValue: V, initialVelocity: V): Long =
        delayNanos + inner.getDurationNanos(initialValue, targetValue, initialVelocity)
}
