package com.mohamed.dev.hathor.format

import com.mohamed.dev.hathor.core.RegistryBuilder
import com.mohamed.dev.hathor.core.TypeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class HathorCatalogAggregationTest {
    @Test
    fun `aggregation is independent of fragment order`() {
        val first = fragment("z-module", metadata("z.id"))
        val second = fragment("a-module", metadata("a.id"))

        val left = HathorCatalogAggregator.aggregate(listOf(first, second))
        val right = HathorCatalogAggregator.aggregate(listOf(second, first))

        assertEquals(left.entries, right.entries)
        assertEquals(left.fingerprint, right.fingerprint)
        assertEquals(listOf("a.id", "z.id"), left.entries.map { it.id })
    }

    @Test
    fun `duplicate declaration ids are rejected`() {
        val first = fragment("first", metadata("same.id"))
        val second = fragment("second", metadata("same.id"))

        assertThrows(HathorCatalogAggregationException::class.java) {
            HathorCatalogAggregator.aggregate(listOf(first, second))
        }
    }

    private fun metadata(id: String) = HathorDeclarationMetadata(
        id,
        DeclarationKind.Property,
        TypeId("test.type"),
        CodecId("test.codec"),
        1
    )

    private fun fragment(moduleId: String, entry: HathorDeclarationMetadata) = object : HathorCatalogFragment {
        override val moduleId = moduleId
        override val metadata = listOf(entry)
        override fun registerInto(builder: RegistryBuilder) = Unit
    }
}
