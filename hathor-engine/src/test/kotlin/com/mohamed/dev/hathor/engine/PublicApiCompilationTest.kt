package com.mohamed.dev.hathor.engine

import java.io.ByteArrayOutputStream
import java.io.PrintStream
import org.jetbrains.kotlin.cli.common.ExitCode
import org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Runs the real, version-aligned Kotlin compiler against public API consumer snippets. */
class PublicApiCompilationTest {
    @get:Rule val temporary = TemporaryFolder()

    private val declarations = """
        import com.mohamed.dev.hathor.core.*
        import com.mohamed.dev.hathor.theme.*
        import com.mohamed.dev.hathor.variables.*
        import com.mohamed.dev.hathor.engine.*
        data class Paint(val argb: Int)
        data class Spacing(val value: Int)
        data class ButtonStyle(val paint: Paint)
        val paint = hathorVariable(VariableId<Paint>("app.paint"), Paint(0), TypeDescriptor.of(Paint::class))
        val background = themeProperty(PropertyId<Paint>("button.background"), TypeDescriptor.of(Paint::class), Paint(0))
        val button = ComponentDescriptor(ComponentId("button"), setOf(background)) { ButtonStyle(it.value(background)) }
    """.trimIndent()

    @Test
    fun `valid consumer compiles`() = compile("""
        val registry = hathorRegistry { component(button); variable(paint) }
        val definition = theme(ThemeId("app"), "App") { set(background, paint.reference()) }
        val store = VariableStore()
        val result: ButtonStyle = ThemeEvaluator(definition, registry).style(button, store.snapshot)
        fun update() { store.set(paint, Paint(1)) }
    """, ExitCode.OK)

    @Test
    fun `wrong literal property type does not compile`() = compile("""
        val definition = theme(ThemeId("app"), "App") { set(background, Spacing(1)) }
    """, ExitCode.COMPILATION_ERROR)

    @Test
    fun `wrong variable assignment does not compile`() = compile("""
        fun update() { VariableStore().set(paint, true) }
    """, ExitCode.COMPILATION_ERROR)

    @Test
    fun `wrong expression result does not compile`() = compile("""
        val definition = theme(ThemeId("app"), "App") { set(background, constant(Spacing(1))) }
    """, ExitCode.COMPILATION_ERROR)

    @Test
    fun `non boolean condition does not compile`() = compile("""
        val invalid = choose(paint.reference(), constant(Paint(1)), constant(Paint(2)))
    """, ExitCode.COMPILATION_ERROR)

    @Test
    fun `wrong component style type does not compile`() = compile("""
        val registry = hathorRegistry { component(button) }
        val evaluator = ThemeEvaluator(theme(ThemeId("app"), "App"), registry)
        val result: Spacing = evaluator.style(button, VariableStore().snapshot)
    """, ExitCode.COMPILATION_ERROR)

    private fun compile(body: String, expected: ExitCode) {
        val source = temporary.newFile("Consumer.kt").apply { writeText(declarations + "\n" + body.trimIndent()) }
        val output = ByteArrayOutputStream()
        val exit = PrintStream(output).use {
            K2JVMCompiler().exec(it, "-no-stdlib", "-no-reflect", "-jvm-target", "11",
                "-classpath", System.getProperty("hathor.test.classpath"),
                "-d", temporary.newFolder("classes").absolutePath, source.absolutePath)
        }
        val diagnostics = output.toString()
        assertEquals(diagnostics, expected, exit)
        if (expected == ExitCode.COMPILATION_ERROR) {
            val hasTypeDiagnostic = diagnostics.contains("type mismatch", ignoreCase = true) ||
                diagnostics.contains("none of the following candidates", ignoreCase = true) ||
                diagnostics.contains("cannot be applied", ignoreCase = true)
            assertTrue(diagnostics, hasTypeDiagnostic)
        }
    }
}
