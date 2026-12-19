package com.mohamed.dev.hathor.format

enum class HathorDiagnosticSeverity {
    Error,
    Warning
}

enum class HathorDiagnosticCode {
    SyntaxError,
    DuplicateField,
    UnknownField,
    UnknownTheme,
    DuplicateThemeId,
    MissingThemeReference,
    ThemeParentCycle,
    ThemeCompositionCycle,
    UnregisteredProperty,
    UnregisteredVariable,
    TypeMismatch,
    MissingCodec,
    ConflictingCodec,
    CodecSchemaMismatch,
    CatalogDeclarationMismatch,
    SourceSetMismatch,
    CircularExpressionDependency,
    DuplicateOverride
}

data class HathorDiagnostic(
    val code: HathorDiagnosticCode,
    val message: String,
    val severity: HathorDiagnosticSeverity = HathorDiagnosticSeverity.Error,
    val location: SourceLocation? = null,
    val fieldPath: String? = null
)

class HathorCodecRegistrationException(
    val diagnostics: List<HathorDiagnostic>
) : IllegalArgumentException(
    diagnostics.joinToString(separator = "\n") { "${it.code}: ${it.message}" }
)

class HathorValueDecodeException(
    val diagnostic: HathorDiagnostic
) : IllegalArgumentException(diagnostic.message)
