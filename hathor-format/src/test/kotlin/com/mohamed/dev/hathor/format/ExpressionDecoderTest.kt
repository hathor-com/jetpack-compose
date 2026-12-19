package com.mohamed.dev.hathor.format

import com.mohamed.dev.hathor.core.ComponentDescriptor
import com.mohamed.dev.hathor.core.ComponentId
import com.mohamed.dev.hathor.core.PropertyId
import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.TypeId
import com.mohamed.dev.hathor.core.hathorRegistry
import com.mohamed.dev.hathor.core.themeProperty
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpressionDecoderTest {
    @Test
    fun `unknown executable expression forms are rejected`() {
        val type = TypeDescriptor.of(Int::class, TypeId("test.int"), "Int")
        val property = themeProperty(PropertyId<Int>("test.value"), type, 0)
        val component = ComponentDescriptor(ComponentId("test.component"), setOf(property)) { it.value(property) }
        val registry = hathorRegistry { component(component) }
        val diagnostics = mutableListOf<HathorDiagnostic>()
        val decoder = HathorExpressionDecoder(
            registry,
            HathorCodecRegistry.builder().register(IntCodec).build(),
            HathorCatalog.empty(),
            diagnostics
        )
        val location = SourceLocation("expression.hathor", 0, 1, 1)
        val value = HathorAstValue.ObjectValue(
            listOf(
                HathorAstValue.Field(
                    "${'$'}execute",
                    HathorAstValue.StringValue("return 1", location),
                    location
                )
            ),
            location
        )

        assertNull(decoder.decode(property, value, "theme.overrides.test.value"))
        assertTrue(diagnostics.any { it.code == HathorDiagnosticCode.UnknownField })
    }

    private object IntCodec : HathorValueCodec<Int> {
        override val id = CodecId("test.int")
        override val type = TypeDescriptor.of(Int::class, TypeId("test.int"), "Int")
        override val schema = HathorCodecSchema(id, 1, HathorAstShape.NumberValue, emptyList())

        override fun decode(value: HathorAstValue, location: SourceLocation): Int =
            (value as HathorAstValue.NumberValue).value.intValueExact()
    }
}
