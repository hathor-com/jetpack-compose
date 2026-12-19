package com.mohamed.dev.hathor.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HathorParserTest {
    private val parser = HathorParser()

    @Test
    fun `valid document preserves ordered fields and unicode byte locations`() {
        val source = HathorSourceFile(
            "themes.hathor",
            "{\n  \"themes\": [{\"id\": \"é\", \"name\": \"Brand\", \"overrides\": {}}]\n}"
        )

        val result = parser.parse(source)

        assertTrue(result.diagnostics.isEmpty())
        val root = result.value as HathorAstValue.ObjectValue
        val themes = root.field("themes")!!.value as HathorAstValue.ArrayValue
        val theme = themes.values.single() as HathorAstValue.ObjectValue
        val id = theme.field("id")!!.value as HathorAstValue.StringValue
        assertEquals("é", id.value)
        assertEquals(22, id.location.offset)
        assertEquals(2, id.location.line)
        assertEquals(21, id.location.column)
    }

    @Test
    fun `duplicate object fields produce DuplicateField`() {
        val result = parser.parse(HathorSourceFile("duplicate.hathor", "{\"themes\": [], \"themes\": []}"))

        assertTrue(result.diagnostics.any { it.code == HathorDiagnosticCode.DuplicateField })
        assertNotNull(result.value)
    }

    @Test
    fun `unknown document fields produce UnknownField`() {
        val result = parser.parse(HathorSourceFile("unknown.hathor", "{\"themes\": [], \"imports\": []}"))

        assertTrue(result.diagnostics.any { it.code == HathorDiagnosticCode.UnknownField })
    }

    @Test
    fun `trailing tokens and malformed numbers are rejected`() {
        val trailing = parser.parse(HathorSourceFile("trailing.hathor", "{\"themes\": []} true"))
        val number = parser.parse(HathorSourceFile("number.hathor", "{\"themes\": [{\"id\": 01}]}"))

        assertTrue(trailing.diagnostics.any { it.code == HathorDiagnosticCode.SyntaxError })
        assertTrue(number.diagnostics.any { it.code == HathorDiagnosticCode.SyntaxError })
    }

    @Test
    fun `comments and trailing commas are rejected`() {
        val result = parser.parse(HathorSourceFile("invalid.hathor", "{\"themes\": [], // comment\n}"))

        assertTrue(result.diagnostics.any { it.code == HathorDiagnosticCode.SyntaxError })
    }
}
