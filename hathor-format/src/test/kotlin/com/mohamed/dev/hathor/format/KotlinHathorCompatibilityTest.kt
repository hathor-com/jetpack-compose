package com.mohamed.dev.hathor.format

import com.mohamed.dev.hathor.core.ComponentDescriptor
import com.mohamed.dev.hathor.core.ComponentId
import com.mohamed.dev.hathor.core.PropertyId
import com.mohamed.dev.hathor.core.ThemeId
import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.TypeId
import com.mohamed.dev.hathor.core.VariableId
import com.mohamed.dev.hathor.core.hathorRegistry
import com.mohamed.dev.hathor.core.hathorVariable
import com.mohamed.dev.hathor.core.reference
import com.mohamed.dev.hathor.core.themeProperty
import com.mohamed.dev.hathor.engine.ThemeEvaluator
import org.junit.Assert.assertEquals
import org.junit.Test

class KotlinHathorCompatibilityTest {
    @Test
    fun `equivalent Kotlin and Hathor themes have the same values and dependencies`() {
        val type = TypeDescriptor.of(Int::class, TypeId("test.int"), "Int")
        val property = themeProperty(PropertyId<Int>("test.value"), type, 0)
        val variable = hathorVariable(VariableId<Int>("test.variable"), 7, type)
        val component = ComponentDescriptor(ComponentId("test.component"), setOf(property)) { it.value(property) }
        val registry = hathorRegistry {
            component(component)
            variable(variable)
        }
        val codecs = HathorCodecRegistry.builder().register(IntCodec).build()
        val kotlinTheme = com.mohamed.dev.hathor.theme.theme(ThemeId("kotlin"), "Kotlin") {
            set(property, variable.reference())
        }
        val sourceSet = HathorSourceSet(
            HathorSourceSetIndex(
                1,
                listOf(HathorSourceIndexEntry("theme.hathor", 91, "test")),
                "test"
            ),
            listOf(
                HathorSourceFile(
                    "theme.hathor",
                    "{\"themes\":[{\"id\":\"file\",\"name\":\"File\",\"overrides\":{\"test.value\":{\"${'$'}variable\":\"test.variable\"}}}]}"
                )
            )
        )
        val fileTheme = (HathorThemeLoader(registry, codecs).load(sourceSet, ThemeId("file")) as HathorLoadResult.Success).theme
        val kotlinEvaluator = ThemeEvaluator(kotlinTheme, registry)
        val fileEvaluator = ThemeEvaluator(fileTheme, registry)

        assertEquals(kotlinEvaluator.style(component, variableReader(variable)), fileEvaluator.style(component, variableReader(variable)))
        assertEquals(kotlinEvaluator.dependenciesFor(component), fileEvaluator.dependenciesFor(component))
    }

    private fun variableReader(variable: com.mohamed.dev.hathor.core.HathorVariable<Int>) =
        object : com.mohamed.dev.hathor.core.VariableReader {
            override fun <T : Any> read(value: com.mohamed.dev.hathor.core.HathorVariable<T>): T = value.defaultValue
        }

    private object IntCodec : HathorValueCodec<Int> {
        override val id = CodecId("test.int")
        override val type = TypeDescriptor.of(Int::class, TypeId("test.int"), "Int")
        override val schema = HathorCodecSchema(id, 1, HathorAstShape.NumberValue, emptyList())

        override fun decode(value: HathorAstValue, location: SourceLocation): Int =
            (value as HathorAstValue.NumberValue).value.intValueExact()
    }
}
