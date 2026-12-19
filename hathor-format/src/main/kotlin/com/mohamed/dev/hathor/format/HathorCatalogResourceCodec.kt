package com.mohamed.dev.hathor.format

import com.mohamed.dev.hathor.core.TypeId
import java.nio.charset.StandardCharsets
import java.util.Base64

data class HathorCatalogResource(
    val moduleId: String,
    val metadata: List<HathorDeclarationMetadata>
)

object HathorCatalogResourceCodec {
    private const val HEADER = "HATHOR_CATALOG\t1"

    fun serialize(moduleId: String, metadata: List<HathorDeclarationMetadata>): String = buildString {
        appendLine(HEADER)
        appendLine("module\t${encode(moduleId)}")
        metadata.sortedWith(compareBy<HathorDeclarationMetadata> { it.id }.thenBy { it.kind.name }).forEach { entry ->
            val schema = entry.schema
            val fields = mutableListOf(
                "entry",
                encode(entry.id),
                entry.kind.name,
                encode(entry.typeId.value),
                encode(entry.codecId?.value.orEmpty()),
                entry.schemaVersion.toString(),
                encode(schema?.id?.value.orEmpty()),
                schema?.version?.toString().orEmpty(),
                schema?.shape?.name.orEmpty(),
                schema?.constraints?.size?.toString().orEmpty()
            )
            schema?.constraints?.sortedBy { it.key }?.forEach { constraint ->
                fields += encode(constraint.key)
                fields += encode(constraint.value)
            }
            appendLine(fields.joinToString("\t"))
        }
    }

    fun parse(text: String): HathorCatalogResource {
        val lines = text.lineSequence().filter { it.isNotEmpty() }.toList()
        require(lines.firstOrNull() == HEADER) { "Invalid Hathor catalog resource header." }
        val module = lines.firstOrNull { it.startsWith("module\t") }
            ?: throw IllegalArgumentException("Hathor catalog resource has no module id.")
        val moduleId = decode(module.substringAfter('\t'))
        val metadata = lines.filter { it.startsWith("entry\t") }.map { line ->
            val fields = line.split('\t')
            require(fields.size >= 10) { "Invalid Hathor catalog entry." }
            val codecId = decode(fields[4]).ifEmpty { null }
            val schemaId = decode(fields[6]).ifEmpty { null }
            val schema = if (schemaId == null) {
                null
            } else {
                val constraintCount = fields[9].toInt()
                val expectedSize = 10 + constraintCount * 2
                require(fields.size == expectedSize) { "Invalid Hathor catalog schema constraints." }
                HathorCodecSchema(
                    CodecId(schemaId),
                    fields[7].toInt(),
                    HathorAstShape.valueOf(fields[8]),
                    (0 until constraintCount).map { index ->
                        HathorSchemaConstraint(decode(fields[10 + index * 2]), decode(fields[11 + index * 2]))
                    }
                )
            }
            HathorDeclarationMetadata(
                id = decode(fields[1]),
                kind = DeclarationKind.valueOf(fields[2]),
                typeId = TypeId(decode(fields[3])),
                codecId = codecId?.let(::CodecId),
                schemaVersion = fields[5].toInt(),
                schema = schema
            )
        }
        return HathorCatalogResource(moduleId, metadata)
    }

    private fun encode(value: String): String = Base64.getUrlEncoder().withoutPadding()
        .encodeToString(value.toByteArray(StandardCharsets.UTF_8))

    private fun decode(value: String): String = String(
        Base64.getUrlDecoder().decode(value),
        StandardCharsets.UTF_8
    )
}
