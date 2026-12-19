package com.mohamed.dev.hathor.engine

import com.mohamed.dev.hathor.core.*
import com.mohamed.dev.hathor.theme.composeThemes
import com.mohamed.dev.hathor.theme.theme
import com.mohamed.dev.hathor.variables.VariableStore
import com.mohamed.dev.hathor.variables.VariableValue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ThemeEvaluatorTest {
    private val accent = hathorVariable(VariableId<Int>("test.accent"), 1, TypeDescriptor.of(Int::class))
    private val other = hathorVariable(VariableId<Int>("test.other"), 0, TypeDescriptor.of(Int::class))
    private val background = themeProperty(PropertyId<Int>("test.background"), TypeDescriptor.of(Int::class), 0)
    private val foreground = themeProperty(PropertyId<Int>("test.foreground"), TypeDescriptor.of(Int::class), 10)
    private var evaluations = 0
    private data class Style(val background: Int, val foreground: Int)
    private val component = ComponentDescriptor(ComponentId("test.component"), setOf(background, foreground)) {
        evaluations++
        Style(it.value(background), it.value(foreground))
    }
    private val registry = hathorRegistry {
        component(component)
        variable(accent)
        variable(other)
    }

    @Test
    fun `variable reference keeps descriptor style type and dependency`() {
        val definition = theme(ThemeId("test"), "Test") { set(background, accent.reference()) }
        val store = VariableStore(VariableValue(accent, 2))
        val evaluator = ThemeEvaluator(definition, registry)
        val style: Style = evaluator.style(component, store.snapshot)
        assertEquals(Style(2, 10), style)
        assertEquals(setOf(accent), evaluator.dependenciesFor(component))
    }

    @Test
    fun `child overrides parent at property level and retains other inherited values`() {
        val parent = theme(ThemeId("parent"), "Parent") {
            set(background, accent.reference())
            set(foreground, 7)
        }
        val child = theme(ThemeId("child"), "Child", parent) { set(background, 3) }
        val evaluator = ThemeEvaluator(child, registry)
        assertEquals(Style(3, 7), evaluator.style(component, VariableStore().snapshot))
        assertTrue(evaluator.dependenciesFor(component).isEmpty())
    }

    @Test
    fun `last composed layer wins and missing properties use defaults`() {
        val base = theme(ThemeId("base"), "Base") {
            set(background, 1)
        }
        val top = theme(ThemeId("top"), "Top") { set(background, 3) }
        val evaluator = ThemeEvaluator(composeThemes(ThemeId("composed"), "Composed", base, top), registry)

        assertEquals(Style(3, 10), evaluator.style(component, VariableStore().snapshot))
    }

    @Test
    fun `layer parent is resolved before layer override`() {
        val parent = theme(ThemeId("layer-parent"), "Layer parent") { set(foreground, 7) }
        val layer = theme(ThemeId("layer"), "Layer", parent) { set(background, 3) }
        val evaluator = ThemeEvaluator( composeThemes(ThemeId("composed"), "Composed", layer), registry)

        assertEquals(Style(3, 7), evaluator.style(component, VariableStore().snapshot))
    }

    @Test
    fun `child of composed theme overrides while retaining composed inheritance`() {
        val base = theme(ThemeId("composed-parent-base"), "Composed parent base") {
            set(background, 1)
            set(foreground, 7)
        }
        val top = theme(ThemeId("composed-parent-top"), "Composed parent top") { set(background, 2) }
        val composed = composeThemes(ThemeId("composed-parent"), "Composed parent", base, top)
        val child = theme(ThemeId("composed-child"), "Composed child", composed) { set(background, 3) }
        val evaluator = ThemeEvaluator(child, registry)

        assertEquals(Style(3, 7), evaluator.style(component, VariableStore().snapshot))
    }

    @Test
    fun `shadowed lower layer dependencies are ignored`() = runTest {
        val base = theme(ThemeId("base"), "Base") { set(background, accent.reference()) }
        val top = theme(ThemeId("top"), "Top") { set(background, 3) }
        val evaluator = ThemeEvaluator(composeThemes(ThemeId("composed"), "Composed", base, top), registry)
        val store = VariableStore()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            evaluator.observe(component, store).collect { }
        }

        assertEquals(setOf< HathorVariable<*>>(), evaluator.dependenciesFor(component))
        assertEquals(1, evaluations)
        store.set(accent, 5)
        assertEquals(1, evaluations)
        job.cancel()
    }

    @Test
    fun `winning composed layer updates style`() = runTest {
        val base = theme(ThemeId("base"), "Base") { set(background, 1) }
        val top = theme(ThemeId("top"), "Top") { set(background, accent.reference()) }
        val evaluator = ThemeEvaluator(composeThemes(ThemeId("composed"), "Composed", base, top), registry)
        val store = VariableStore()
        val received = mutableListOf<Style>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            evaluator.observe(component, store).collect { received += it }
        }

        store.set(accent, 4)

        assertEquals(listOf(Style(1, 10), Style(4, 10)), received)
        job.cancel()
    }

    @Test
    fun `only relevant changes reevaluate style and equal styles are suppressed`() = runTest {
        val definition = theme(ThemeId("test"), "Test") { set(background, accent.reference()) }
        val evaluator = ThemeEvaluator(definition, registry)
        val store = VariableStore()
        val received = mutableListOf<Style>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            evaluator.observe(component, store).collect { received += it }
        }
        assertEquals(1, evaluations)
        store.set(other, 42)
        assertEquals(1, evaluations)
        store.set(accent, 5)
        store.set(accent, 5)
        assertEquals(2, evaluations)
        assertEquals(listOf(Style(1, 10), Style(5, 10)), received)
        job.cancel()
        store.set(accent, 6)
        assertEquals(2, evaluations)
    }

    @Test
    fun `conditional evaluates correct branch and observes its typed variables`() {
        val enabled = hathorVariable(VariableId<Boolean>("test.enabled"), false, TypeDescriptor.of(Boolean::class))
        val conditionalRegistry = hathorRegistry {
            component(component)
            variable(enabled)
            variable(accent)
        }
        val definition = theme(ThemeId("test"), "Test") {
            set(background, choose(enabled.reference(), accent.reference(), constant(8)))
        }
        val evaluator = ThemeEvaluator(definition, conditionalRegistry)
        val store = VariableStore()
        assertEquals(8, evaluator.style(component, store.snapshot).background)
        store.set(enabled, true)
        assertEquals(1, evaluator.style(component, store.snapshot).background)
        assertEquals(setOf(enabled, accent), evaluator.dependenciesFor(component))
    }

    @Test
    fun `unknown variable references fail at evaluator construction`() {
        val definition = theme(ThemeId("test"), "Test") { set(background, accent.reference()) }
        val error = assertThrows(ThemeValidationException::class.java) {
            ThemeEvaluator(definition, hathorRegistry { component(component) })
        }
        assertEquals(ValidationCode.UnregisteredVariable, error.issues.single().code)
    }

    @Test
    fun `unknown properties and unregistered components fail at their boundaries`() {
        val definition = theme(ThemeId("test"), "Test") { set(background, 3) }
        val error = assertThrows(ThemeValidationException::class.java) {
            ThemeEvaluator(definition, hathorRegistry {})
        }
        assertEquals(ValidationCode.UnregisteredProperty, error.issues.single().code)
        val evaluator = ThemeEvaluator(theme(ThemeId("empty"), "Empty"), hathorRegistry {})
        assertThrows(ThemeValidationException::class.java) { evaluator.style(component, VariableStore().snapshot) }
    }

    @Test
    fun `descriptor cannot read undeclared styling properties`() {
        val invalid = ComponentDescriptor(ComponentId("invalid"), setOf(background)) { it.value(foreground) }
        val error = assertThrows(ThemeValidationException::class.java) { invalid.defaultStyle }
        assertEquals(ValidationCode.UnsupportedProperty, error.issues.single().code)
    }
}
