package com.mohamed.dev.hathor.core

/** Immutable declaration catalog. Text identifiers are checked once, never used for style reads. */
class HathorRegistry internal constructor(
    components: List<ComponentDescriptor<*>>,
    variables: List<HathorVariable<*>>
) {
    private val components = components.toSet()
    private val variables = variables.toSet()
    private val properties = components.flatMap { it.properties }.toSet()
    private val componentsById = this.components.associateBy { it.id.value }
    private val variablesById = this.variables.associateBy { it.id.value }
    private val propertiesById = properties.associateBy { it.id.value }

    init {
        requireUnique(this.components, { it.id.value })
        requireUnique(this.variables, { it.id.value })
        requireUnique(properties, { it.id.value })
    }

    fun contains(component: ComponentDescriptor<*>): Boolean = component in components
    fun contains(variable: HathorVariable<*>): Boolean = variable in variables
    fun contains(property: ThemeProperty<*>): Boolean = property in properties

    fun findComponent(id: String): ComponentDescriptor<*>? = componentsById[id]

    fun findVariable(id: String): HathorVariable<*>? = variablesById[id]

    fun findProperty(id: String): ThemeProperty<*>? = propertiesById[id]

    private fun <T> requireUnique(declarations: Set<T>, id: (T) -> String) {
        val duplicates = declarations.groupBy(id).filterValues { it.size > 1 }
        if (duplicates.isNotEmpty()) {
            throw ThemeValidationException(duplicates.keys.map {
                ValidationIssue(ValidationCode.IdentifierCollision, "Different declarations use identifier '$it'.")
            })
        }
    }
}

class RegistryBuilder {
    private val components = mutableListOf<ComponentDescriptor<*>>()
    private val variables = mutableListOf<HathorVariable<*>>()

    fun <S : Any> component(descriptor: ComponentDescriptor<S>) { components += descriptor }
    fun <T : Any> variable(declaration: HathorVariable<T>) { variables += declaration }

    fun build(): HathorRegistry = HathorRegistry(components, variables)
}

/** Register library and application declarations once; duplicate references are idempotent. */
fun hathorRegistry(block: RegistryBuilder.() -> Unit): HathorRegistry = RegistryBuilder().apply(block).build()
