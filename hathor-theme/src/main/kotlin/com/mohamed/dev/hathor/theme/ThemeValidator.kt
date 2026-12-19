package com.mohamed.dev.hathor.theme

import com.mohamed.dev.hathor.core.ThemeValidationException
import com.mohamed.dev.hathor.core.HathorRegistry
import com.mohamed.dev.hathor.core.ThemeId
import com.mohamed.dev.hathor.core.ValidationCode
import com.mohamed.dev.hathor.core.ValidationIssue
import java.util.Collections
import java.util.IdentityHashMap

class ThemeValidator {
    fun validate(theme: ThemeDefinition, registry: HathorRegistry? = null): List<ValidationIssue> {
        val issues = mutableListOf<ValidationIssue>()
        val visited = Collections.newSetFromMap(IdentityHashMap<ThemeDefinition, Boolean>())
        val themeIds = mutableSetOf<ThemeId>()
        val path = mutableListOf<ThemeDefinition>()
        val pathEdges = mutableListOf<Boolean>()

        fun visit(current: ThemeDefinition, incomingComposition: Boolean) {
            val cycleStart = path.indexOfFirst { it === current }
            if (cycleStart >= 0) {
                val cycleContainsComposition =
                    incomingComposition || pathEdges.subList(cycleStart + 1, pathEdges.size).any { it }
                val code = if (cycleContainsComposition) {
                    ValidationCode.ThemeCompositionCycle
                } else {
                    ValidationCode.ThemeParentCycle
                }
                issues += ValidationIssue(code, "Theme graph contains a cycle at '${current.name}'.")
                return
            }
            if (!visited.add(current)) return

            path += current
            pathEdges += incomingComposition

            if (!themeIds.add(current.id)) {
                issues += ValidationIssue(ValidationCode.IdentifierCollision, "Duplicate theme id '${current.id.value}' in inheritance chain.")
            }

            val seenProperties = Collections.newSetFromMap(IdentityHashMap<Any, Boolean>())
            current.overrides.forEach { override ->
                if (!seenProperties.add(override.property)) {
                    issues += ValidationIssue(
                        code = ValidationCode.DuplicateOverride,
                        message = "Theme '${current.name}' overrides property '${override.property.id.value}' more than once."
                    )
                }
                if (registry != null) {
                    if (!registry.contains(override.property)) {
                        issues += ValidationIssue(ValidationCode.UnregisteredProperty, "Unknown property '${override.property.id.value}'.")
                    }
                    override.dependencies.filterNot { registry.contains(it) }.forEach {
                        issues += ValidationIssue(ValidationCode.UnregisteredVariable, "Unknown variable '${it.id.value}'.")
                    }
                }
            }

            current.parent?.let { visit(it, false) }
            current.layers.forEach { visit(it, true) }
            path.removeAt(path.lastIndex)
            pathEdges.removeAt(pathEdges.lastIndex)
        }

        visit(theme, false)

        return issues
    }

    fun requireValid(theme: ThemeDefinition, registry: HathorRegistry? = null) {
        val issues = validate(theme, registry)
        if (issues.isNotEmpty()) throw ThemeValidationException(issues)
    }
}
