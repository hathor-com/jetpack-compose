package com.mohamed.dev.hathor.format

import java.nio.charset.StandardCharsets
import java.util.Base64

object HathorSourceIndexCodec {
    private const val HEADER = "HATHOR_SOURCE_INDEX\t1"

    fun serialize(index: HathorSourceSetIndex): String = buildString {
        appendLine(HEADER)
        appendLine("fingerprint\t${index.fingerprint}")
        index.entries.forEach { entry ->
            appendLine(
                listOf("entry", encode(entry.logicalPath), entry.byteSize.toString(), entry.sha256)
                    .joinToString("\t")
            )
        }
    }

    fun parse(text: String): HathorSourceSetIndex {
        val lines = text.lineSequence().filter { it.isNotEmpty() }.toList()
        require(lines.firstOrNull() == HEADER) { "Invalid Hathor source index header." }
        val fingerprint = lines.firstOrNull { it.startsWith("fingerprint\t") }
            ?.substringAfter('\t')
            ?: throw IllegalArgumentException("Hathor source index has no fingerprint.")
        val entries = lines.filter { it.startsWith("entry\t") }.map { line ->
            val fields = line.split('\t')
            require(fields.size == 4) { "Invalid Hathor source index entry." }
            HathorSourceIndexEntry(decode(fields[1]), fields[2].toLong(), fields[3])
        }
        return HathorSourceSetIndex(1, entries, fingerprint)
    }

    private fun encode(value: String): String = Base64.getUrlEncoder().withoutPadding()
        .encodeToString(value.toByteArray(StandardCharsets.UTF_8))

    private fun decode(value: String): String = String(
        Base64.getUrlDecoder().decode(value),
        StandardCharsets.UTF_8
    )
}
