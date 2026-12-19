package com.mohamed.dev.hathor.format

import com.mohamed.dev.hathor.core.RegistryBuilder
import java.security.MessageDigest

enum class DeclarationKind {
    Component,
    Property,
    Variable
}

data class HathorDeclarationMetadata(
    val id: String,
    val kind: DeclarationKind,
    val typeId: com.mohamed.dev.hathor.core.TypeId,
    val codecId: CodecId?,
    val schemaVersion: Int,
    val schema: HathorCodecSchema? = null
) {
    init {
        require(id.isNotBlank()) { "A catalog declaration id cannot be blank." }
        require(schemaVersion > 0) { "A catalog schema version must be positive." }
    }

    fun canonicalText(): String = listOf(
        id,
        kind.name,
        typeId.value,
        codecId?.value.orEmpty(),
        schemaVersion.toString()
    ).joinToString("|") + "|${schema?.canonicalText().orEmpty()}"
}

interface HathorCatalogFragment {
    val moduleId: String
    val metadata: List<HathorDeclarationMetadata>
    val fingerprint: String
        get() = HathorCatalog.fromEntries(metadata).fingerprint

    fun registerInto(builder: RegistryBuilder)
}

class HathorCatalog private constructor(
    entries: List<HathorDeclarationMetadata>,
    val fingerprint: String
) {
    val entries: List<HathorDeclarationMetadata> = entries.toList()

    fun find(id: String, kind: DeclarationKind): HathorDeclarationMetadata? =
        entries.firstOrNull { it.id == id && it.kind == kind }

    companion object {
        fun empty(): HathorCatalog = fromEntries(emptyList())

        fun fromEntries(entries: List<HathorDeclarationMetadata>): HathorCatalog {
            val duplicates = entries.groupBy { it.id }.filterValues { it.size > 1 }
            if (duplicates.isNotEmpty()) {
                throw HathorCatalogAggregationException(
                    duplicates.keys.map {
                        HathorDiagnostic(
                            HathorDiagnosticCode.CatalogDeclarationMismatch,
                            "More than one declaration uses id '$it'."
                        )
                    }
                )
            }
            val sorted = entries.sortedWith(compareBy<HathorDeclarationMetadata> { it.id }.thenBy { it.kind.name })
            return HathorCatalog(sorted, fingerprint(sorted))
        }

        private fun fingerprint(entries: List<HathorDeclarationMetadata>): String {
            val canonical = entries.joinToString("\n") { it.canonicalText() }
            return MessageDigest.getInstance("SHA-256")
                .digest(canonical.toByteArray())
                .joinToString(separator = "") { "%02x".format(it) }
        }
    }
}

object HathorCatalogAggregator {
    fun aggregate(fragments: Iterable<HathorCatalogFragment>): HathorCatalog {
        val ordered = fragments.sortedBy { it.moduleId }
        val metadata = ordered.flatMap { fragment ->
            fragment.metadata.sortedWith(compareBy<HathorDeclarationMetadata> { it.id }.thenBy { it.kind.name })
        }
        return HathorCatalog.fromEntries(metadata)
    }
}

class HathorCatalogAggregationException(
    val diagnostics: List<HathorDiagnostic>
) : IllegalArgumentException(
    diagnostics.joinToString(separator = "\n") { "${it.code}: ${it.message}" }
)
