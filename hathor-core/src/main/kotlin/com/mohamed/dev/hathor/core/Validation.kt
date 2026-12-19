package com.mohamed.dev.hathor.core

enum class ValidationSeverity {
    Error,
    Warning
}

/** Stable diagnostic categories; messages are for humans, codes are for tooling. */
enum class ValidationCode {
    IdentifierCollision,
    DuplicateOverride,
    UnregisteredProperty,
    UnregisteredVariable,
    UnregisteredComponent,
    UnsupportedProperty,
    ThemeParentCycle,
    ThemeCompositionCycle
}

data class ValidationIssue(
    val code: ValidationCode,
    val message: String,
    val severity: ValidationSeverity = ValidationSeverity.Error
)

class ThemeValidationException(
    val issues: List<ValidationIssue>
) : IllegalArgumentException(
    issues.joinToString(separator = "\n") { "${it.code}: ${it.message}" }
)
