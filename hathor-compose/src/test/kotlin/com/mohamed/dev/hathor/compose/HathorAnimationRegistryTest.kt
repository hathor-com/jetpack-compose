package com.mohamed.dev.hathor.compose

import androidx.compose.runtime.Composable
import com.mohamed.dev.hathor.core.ComponentDescriptor
import com.mohamed.dev.hathor.core.ComponentId
import com.mohamed.dev.hathor.core.ThemeId
import com.mohamed.dev.hathor.core.hathorRegistry
import com.mohamed.dev.hathor.theme.theme
import com.mohamed.dev.hathor.variables.VariableStore
import org.junit.Assert.assertSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class HathorAnimationRegistryTest {
    private val component = ComponentDescriptor(
        id = ComponentId("test.animation"),
        properties = emptySet(),
        style = { TestStyle }
    )

    @Test
    fun negative_duration_is_rejected() {
        assertThrows(IllegalArgumentException::class.java) {
            HathorAnimationConfig(durationMillis = -1)
        }
    }

    @Test
    fun duplicate_component_policy_is_rejected() {
        val builder = HathorAnimationRegistry.Builder()
        val animator = HathorStyleAnimator<TestStyle> { target, _ -> target }

        builder.register(component, animator)
        builder.register(component, animator)

        assertThrows(IllegalArgumentException::class.java) { builder.build() }
    }

    @Test
    fun missing_policy_returns_null() {
        assertNull(HathorAnimationRegistry.empty().animatorFor(component))
    }

    @Test
    fun empty_registry_is_shared() {
        assertSame(HathorAnimationRegistry.empty(), HathorAnimationRegistry.empty())
    }

    @Test
    fun different_descriptor_with_same_id_cannot_receive_wrong_style_policy() {
        val other = ComponentDescriptor(component.id, emptySet()) { "different style" }
        val registry = HathorAnimationRegistry.Builder()
            .register(component, HathorStyleAnimator { target, _ -> target }).build()

        assertNull(registry.animatorFor(other))
    }

    @Test
    fun built_registry_is_an_immutable_snapshot() {
        val animator = HathorStyleAnimator<TestStyle> { target, _ -> target }
        val builder = HathorAnimationRegistry.Builder().register(component, animator)
        val registry = builder.build()
        builder.register(component, animator)

        assertSame(animator, registry.animatorFor(component))
        HathorAnimationConfig(durationMillis = 0)
    }

    @Composable
    private fun legacy_positional_provider_call_compiles() {
        val theme = theme(ThemeId("animation.legacy"), "Legacy") { }
        val registry = hathorRegistry { component(component) }
        HathorProvider(theme, VariableStore(), registry, {})
    }

    private data object TestStyle
}
