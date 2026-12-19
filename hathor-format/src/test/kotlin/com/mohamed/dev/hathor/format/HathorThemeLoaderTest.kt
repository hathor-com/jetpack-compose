package com.mohamed.dev.hathor.format

import com.mohamed.dev.hathor.core.ComponentDescriptor
import com.mohamed.dev.hathor.core.ComponentId
import com.mohamed.dev.hathor.core.HathorVariable
import com.mohamed.dev.hathor.core.PropertyId
import com.mohamed.dev.hathor.core.ThemeProperty
import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.TypeId
import com.mohamed.dev.hathor.core.VariableId
import com.mohamed.dev.hathor.core.hathorRegistry
import com.mohamed.dev.hathor.core.hathorVariable
import com.mohamed.dev.hathor.core.themeProperty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HathorThemeLoaderTest {
    private val intType = TypeDescriptor.of(Int::class, TypeId("test.int"), "Int")
    private val booleanType = TypeDescriptor.of(Boolean::class, TypeId("hathor.boolean"), "Boolean")
    private val valueProperty = themeProperty(PropertyId<Int>("test.value"), intType, 0)
    private val otherProperty = themeProperty(PropertyId<Int>("test.other"), intType, 0)
    private val valueVariable = hathorVariable(VariableId<Int>("test.variable"), 1, intType)
    private val flagVariable = hathorVariable(VariableId<Boolean>("test.flag"), true, booleanType)
    private val component = ComponentDescriptor(ComponentId("test.component"), setOf(valueProperty, otherProperty)) { it.value(valueProperty) }
    private val registry = hathorRegistry {
        component(component)
        variable(valueVariable)
        variable(flagVariable)
    }
    private val codecs = HathorCodecRegistry.builder()
        .register(IntCodec)
        .register(BooleanCodec)
        .build()

    @Test
    fun `load resolves parent layers and local overrides with last precedence`() {
        val sourceSet = sourceSet(
            "themes.hathor" to """
                {"themes":[
                  {"id":"base","name":"Base","overrides":{"test.value":1}},
                  {"id":"layer","name":"Layer","overrides":{"test.value":2}},
                  {"id":"screen","name":"Screen","parent":"base","layers":["layer"],"overrides":{"test.value":3}}
                ]}
            """.trimIndent()
        )

        val result = loader().load(sourceSet, com.mohamed.dev.hathor.core.ThemeId("screen"))

        val theme = (result as HathorLoadResult.Success).theme
        assertEquals("base", theme.parent!!.id.value)
        assertEquals("layer", theme.compositionLayers().single().id.value)
        assertEquals(3, theme.overrides.single().resolve(emptyVariables()))
    }

    @Test
    fun `cross file references resolve and repeated layer values are valid`() {
        val sourceSet = sourceSet(
            "01-base.hathor" to "{" +
                "\"themes\":[{\"id\":\"base\",\"name\":\"Base\",\"overrides\":{\"test.value\":1}}]}",
            "02-screen.hathor" to "{" +
                "\"themes\":[{\"id\":\"screen\",\"name\":\"Screen\",\"layers\":[\"base\"],\"overrides\":{\"test.value\":2}}]}")

        val result = loader().load(sourceSet, com.mohamed.dev.hathor.core.ThemeId("screen"))

        assertTrue(result is HathorLoadResult.Success)
        assertEquals(2, (result as HathorLoadResult.Success).theme.overrides.single().resolve(emptyVariables()))
    }

    @Test
    fun `variable and nested conditional expressions retain exact dependencies`() {
        val sourceSet = sourceSet(
            "expressions.hathor" to """
                {"themes":[{"id":"expressions","name":"Expressions","overrides":{
                  "test.value":{"${'$'}variable":"test.variable"},
                  "test.other":{"${'$'}if":{"${'$'}variable":"test.flag"},"${'$'}then":{"${'$'}variable":"test.variable"},"${'$'}else":0}
                }}]}
            """.trimIndent()
        )

        val result = loader().load(sourceSet, com.mohamed.dev.hathor.core.ThemeId("expressions"))

        val theme = (result as HathorLoadResult.Success).theme
        assertEquals(setOf(valueVariable), theme.overrides[0].dependencies)
        assertEquals(setOf(valueVariable, flagVariable), theme.overrides[1].dependencies)
    }

    @Test
    fun `unknown references and duplicate ids collect diagnostics without a result`() {
        val sourceSet = sourceSet(
            "invalid.hathor" to """
                {"themes":[
                  {"id":"duplicate","name":"One","parent":"missing"},
                  {"id":"duplicate","name":"Two"}
                ]}
            """.trimIndent()
        )

        val result = loader().load(sourceSet, com.mohamed.dev.hathor.core.ThemeId("duplicate"))

        assertTrue(result is HathorLoadResult.Failure)
        val diagnostics = (result as HathorLoadResult.Failure).diagnostics
        assertTrue(diagnostics.any { it.code == HathorDiagnosticCode.DuplicateThemeId })
        assertTrue(diagnostics.any { it.code == HathorDiagnosticCode.MissingThemeReference })
        assertFalse(diagnostics.isEmpty())
    }

    @Test
    fun `catalog type mismatch prevents runtime resolution`() {
        val catalog = HathorCatalog.fromEntries(
            listOf(
                HathorDeclarationMetadata(
                    valueProperty.id.value,
                    DeclarationKind.Property,
                    TypeId("wrong.type"),
                    CodecId("test.int"),
                    1
                )
            )
        )
        val sourceSet = sourceSet(
            "catalog.hathor" to "{" +
                "\"themes\":[{\"id\":\"catalog\",\"name\":\"Catalog\",\"overrides\":{\"test.value\":1}}]}"
        )

        val result = loader(catalog).load(sourceSet, com.mohamed.dev.hathor.core.ThemeId("catalog"))

        assertTrue(result is HathorLoadResult.Failure)
        assertTrue((result as HathorLoadResult.Failure).diagnostics.any {
            it.code == HathorDiagnosticCode.CatalogDeclarationMismatch
        })
    }

    private fun loader(catalog: HathorCatalog = HathorCatalog.empty()) =
        HathorThemeLoader(registry, codecs, catalog)

    private fun sourceSet(vararg files: Pair<String, String>): HathorSourceSet {
        val sourceFiles = files.map { HathorSourceFile(it.first, it.second) }
        val entries = sourceFiles.map { HathorSourceIndexEntry(it.logicalPath, it.content.length.toLong(), "test") }
        return HathorSourceSet(HathorSourceSetIndex(1, entries, "test"), sourceFiles)
    }

    private fun emptyVariables() = object : com.mohamed.dev.hathor.core.VariableReader {
        override fun <T : Any> read(variable: HathorVariable<T>): T = variable.defaultValue
    }

    private object IntCodec : HathorValueCodec<Int> {
        override val id = CodecId("test.int")
        override val type = TypeDescriptor.of(Int::class, TypeId("test.int"), "Int")
        override val schema = HathorCodecSchema(id, 1, HathorAstShape.NumberValue, emptyList())

        override fun decode(value: HathorAstValue, location: SourceLocation): Int =
            (value as? HathorAstValue.NumberValue)?.value?.intValueExact()
                ?: throw HathorValueDecodeException(HathorDiagnostic(
                    HathorDiagnosticCode.TypeMismatch,
                    "Expected an integer.",
                    location = location
                ))
    }

    private object BooleanCodec : HathorValueCodec<Boolean> {
        override val id = CodecId("test.boolean")
        override val type = TypeDescriptor.of(Boolean::class, TypeId("hathor.boolean"), "Boolean")
        override val schema = HathorCodecSchema(id, 1, HathorAstShape.BooleanValue, emptyList())

        override fun decode(value: HathorAstValue, location: SourceLocation): Boolean =
            (value as? HathorAstValue.BooleanValue)?.value
                ?: throw HathorValueDecodeException(HathorDiagnostic(
                    HathorDiagnosticCode.TypeMismatch,
                    "Expected a boolean.",
                    location = location
                ))
    }
}
