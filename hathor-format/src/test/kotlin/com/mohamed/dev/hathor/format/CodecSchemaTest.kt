package com.mohamed.dev.hathor.format

import com.mohamed.dev.hathor.core.TypeDescriptor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CodecSchemaTest {
    private val stringType = TypeDescriptor.of(String::class, "hathor.string")

    @Test
    fun `registry accepts compatible codecs and exposes canonical schema`() {
        val codec = TestCodec(
            id = CodecId("primitive.string"),
            type = stringType,
            schema = CanonicalCodecSchemas.require(CodecId("primitive.string"))
        )

        val registry = HathorCodecRegistry.builder().register(codec).build()

        assertEquals(codec, registry.require(CodecId("primitive.string")))
    }

    @Test
    fun `registry rejects duplicate codec ids`() {
        val first = TestCodec(CodecId("test.string"), stringType, testSchema("test.string"))
        val second = TestCodec(CodecId("test.string"), stringType, testSchema("test.string"))

        assertThrows(HathorCodecRegistrationException::class.java) {
            HathorCodecRegistry.builder().register(first).register(second).build()
        }
    }

    @Test
    fun `registry rejects conflicting type registrations`() {
        val first = TestCodec(CodecId("test.one"), stringType, testSchema("test.one"))
        val second = TestCodec(CodecId("test.two"), stringType, testSchema("test.two"))

        val exception = assertThrows(HathorCodecRegistrationException::class.java) {
            HathorCodecRegistry.builder().register(first).register(second).build()
        }

        assertEquals(HathorDiagnosticCode.ConflictingCodec, exception.diagnostics.single().code)
    }

    private fun testSchema(id: String): HathorCodecSchema = HathorCodecSchema(
        id = CodecId(id),
        version = 1,
        shape = HathorAstShape.StringValue,
        constraints = emptyList()
    )

    private class TestCodec(
        override val id: CodecId,
        override val type: TypeDescriptor<String>,
        override val schema: HathorCodecSchema
    ) : HathorValueCodec<String> {
        override fun decode(value: HathorAstValue, location: SourceLocation): String =
            (value as HathorAstValue.StringValue).value
    }
}
