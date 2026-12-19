package com.mohamed.dev.hathor.compose

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import com.mohamed.dev.hathor.core.ComponentDescriptor

/** Timing shared by typed policies; zero duration applies the target immediately. */
data class HathorAnimationConfig(
    val enabled: Boolean = true,
    val durationMillis: Int = 300,
    val easing: Easing = FastOutSlowInEasing
) {
    init {
        require(durationMillis >= 0) { "Animation duration cannot be negative." }
    }

    fun <T> spec(): FiniteAnimationSpec<T> = tween(
        durationMillis = durationMillis,
        easing = easing
    )
}

/** Converts a resolved style target to its current Compose animation value. */
fun interface HathorStyleAnimator<S : Any> {
    @Composable
    fun animate(target: S, config: HathorAnimationConfig): S
}

/** Immutable, opt-in policies for the exact descriptors registered by the caller. */
class HathorAnimationRegistry private constructor(
    private val animators: Map<String, Entry>
) {
    private data class Entry(
        val component: ComponentDescriptor<*>,
        val animator: HathorStyleAnimator<*>
    )

    internal fun <S : Any> animatorFor(
        component: ComponentDescriptor<S>
    ): HathorStyleAnimator<S>? {
        val entry = animators[component.id.value] ?: return null
        if (entry.component !== component) return null
        // Descriptor identity preserves the type captured by register().
        @Suppress("UNCHECKED_CAST")
        return entry.animator as HathorStyleAnimator<S>
    }

    class Builder {
        private val registrations = mutableListOf<Entry>()

        fun <S : Any> register(
            component: ComponentDescriptor<S>,
            animator: HathorStyleAnimator<S>
        ): Builder {
            registrations += Entry(component, animator)
            return this
        }

        fun build(): HathorAnimationRegistry {
            val duplicateIds = registrations
                .groupingBy { it.component.id.value }
                .eachCount()
                .filterValues { it > 1 }
                .keys
            require(duplicateIds.isEmpty()) {
                "Animation policies are registered more than once: ${duplicateIds.sorted().joinToString()}"
            }
            return HathorAnimationRegistry(registrations.associateBy { it.component.id.value })
        }
    }

    companion object {
        private val EMPTY = HathorAnimationRegistry(emptyMap())

        fun empty(): HathorAnimationRegistry = EMPTY
    }
}
