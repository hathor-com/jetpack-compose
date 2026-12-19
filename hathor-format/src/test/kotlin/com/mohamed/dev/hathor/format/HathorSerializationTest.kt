package com.mohamed.dev.hathor.format

import com.mohamed.dev.hathor.core.TypeId
import org.junit.Assert.assertEquals
import org.junit.Test

class HathorSerializationTest {
    @Test
    fun `catalog resources round trip schemas and deterministic ordering`() {
        val metadata = listOf(
            HathorDeclarationMetadata(
                "z.property",
                DeclarationKind.Property,
                TypeId("test.int"),
                CodecId("primitive.int"),
                1,
                CanonicalCodecSchemas.primitiveInt
            ),
            HathorDeclarationMetadata(
                "a.component",
                DeclarationKind.Component,
                TypeId("test.component"),
                null,
                1
            )
        )

        val text = HathorCatalogResourceCodec.serialize("module", metadata)
        val parsed = HathorCatalogResourceCodec.parse(text)

        assertEquals("module", parsed.moduleId)
        assertEquals(listOf("a.component", "z.property"), parsed.metadata.map { it.id })
        assertEquals(CanonicalCodecSchemas.primitiveInt, parsed.metadata.last().schema)
    }

    @Test
    fun `source indexes round trip in logical path order`() {
        val index = HathorSourceSetIndex(
            1,
            listOf(
                HathorSourceIndexEntry("a.hathor", 2, "aa"),
                HathorSourceIndexEntry("nested/b.hathor", 3, "bb")
            ),
            "fingerprint"
        )

        assertEquals(index, HathorSourceIndexCodec.parse(HathorSourceIndexCodec.serialize(index)))
    }
}
