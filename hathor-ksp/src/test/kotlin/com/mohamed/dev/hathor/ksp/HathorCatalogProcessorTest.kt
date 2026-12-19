package com.mohamed.dev.hathor.ksp

import com.mohamed.dev.hathor.format.CodecId
import com.mohamed.dev.hathor.format.HathorDeclarationMetadata
import com.mohamed.dev.hathor.format.DeclarationKind
import com.mohamed.dev.hathor.core.TypeId
import org.junit.Assert.assertEquals
import org.junit.Test

class HathorCatalogProcessorTest {
    @Test
    fun `processor metadata uses stable declaration identities`() {
        val metadata = HathorDeclarationMetadata(
            "components.button.background",
            DeclarationKind.Property,
            TypeId("compose.color"),
            CodecId("compose.color"),
            1
        )

        assertEquals("components.button.background", metadata.id)
        assertEquals("compose.color", metadata.typeId.value)
        assertEquals("compose.color", metadata.codecId!!.value)
    }
}
