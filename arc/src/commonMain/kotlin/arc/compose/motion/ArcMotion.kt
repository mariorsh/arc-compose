package arc.compose.motion

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import kotlin.math.PI
import kotlin.math.sqrt

/**
 * A spring in the same physics Motion uses (mass 1). Built either from stiffness and damping, or from Motion's
 * `visualDuration` and `bounce`, converted with Motion's own formula so the curve is identical.
 */
class ArcSpring(val stiffness: Float, val damping: Float) {
    val dampingRatio: Float get() = damping / (2f * sqrt(stiffness))
    fun <T> spec(visibilityThreshold: T? = null): SpringSpec<T> = spring(dampingRatio, stiffness, visibilityThreshold)

    companion object {
        /** Motion: root = 2π / (visualDuration × 1.2); stiffness = root²; damping = 2 × clamp(1 − bounce, .05, 1) × √stiffness. */
        fun visual(visualDuration: Float, bounce: Float = 0f): ArcSpring {
            val root = (2 * PI / (visualDuration * 1.2)).toFloat()
            val stiffness = root * root
            return ArcSpring(stiffness, 2f * (1f - bounce).coerceIn(.05f, 1f) * sqrt(stiffness))
        }
    }
}

/** CSS `linear(...)` easing: evenly spaced points joined by straight lines. */
class LinearPointsEasing(private val points: FloatArray) : Easing {
    override fun transform(fraction: Float): Float {
        if (fraction <= 0f) return points.first()
        if (fraction >= 1f) return points.last()
        val pos = fraction * (points.size - 1)
        val i = pos.toInt()
        return points[i] + (points[i + 1] - points[i]) * (pos - i)
    }
}

/** registry/motion-tokens.ts and the motion half of foundation.css, one to one. Durations in milliseconds. */
object ArcMotion {
    object Duration {
        const val instant = 120
        const val fast = 160
        const val exit = 180
        const val standard = 240
        const val considered = 480
        const val spring = 580
    }

    object Ease {
        val enter: Easing = CubicBezierEasing(.16f, 1f, .3f, 1f)
        val exit: Easing = CubicBezierEasing(.7f, 0f, .84f, 0f)
        val standard: Easing = CubicBezierEasing(.22f, 1f, .36f, 1f)
        /** For elements that move while already on screen. */
        val inOut: Easing = CubicBezierEasing(.65f, 0f, .35f, 1f)
        /** `--ease-spring`: critically damped spring sampled as CSS linear(). Pair with [Duration.spring]. */
        val spring: Easing = LinearPointsEasing(floatArrayOf(0f, 0.0213f, 0.0739f, 0.1443f, 0.2235f, 0.305f, 0.3849f, 0.4606f, 0.5305f, 0.594f, 0.6508f, 0.7011f, 0.7452f, 0.7836f, 0.8168f, 0.8454f, 0.8699f, 0.8907f, 0.9084f, 0.9234f, 0.9361f, 0.9467f, 0.9557f, 0.9632f, 0.9694f, 0.9747f, 0.979f, 0.9826f, 0.9857f, 0.9882f, 0.9902f, 0.992f, 0.9934f, 0.9946f, 0.9955f, 0.9963f, 1f))

        /** Motion's named easings, used by a few keyframe animations. */
        val motionEaseOut: Easing = CubicBezierEasing(0f, 0f, .58f, 1f)
        val motionEaseInOut: Easing = CubicBezierEasing(.42f, 0f, .58f, 1f)
    }

    object Spring {
        val responsive = ArcSpring(520f, 44f)
        val gentle = ArcSpring(340f, 34f)
        /** Presses, toggles, thumbs, and small indicators. Settles fast and never overshoots. */
        val snappy = ArcSpring.visual(.26f)
        /** Panels, height changes, and layout shifts. */
        val smooth = ArcSpring.visual(.4f)
        /** Shape morphs, shared layout highlights, and width changes that follow new content. */
        val morph = ArcSpring.visual(.42f)
    }

    /** Stagger steps in milliseconds. */
    object Stagger {
        const val char = 16
        const val word = 40
        const val line = 80
        const val item = 35
    }

    /** Blur radii in dp for text and content crossfades. */
    object Blur {
        const val subtle = 2
        const val soft = 4
        const val text = 8
    }

    fun <T> tween(durationMs: Int, easing: Easing = Ease.standard, delayMs: Int = 0): TweenSpec<T> = tween(durationMs, delayMs, easing)
}

/** Whether the person asked the system for reduced motion. Every Arc animation has a reduced path, as on the web. */
val LocalArcReducedMotion: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }

@Composable
expect fun systemPrefersReducedMotion(): Boolean
