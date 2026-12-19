package com.mohamed.dev.hathor.format

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

data class HathorSourceIndexEntry(
    val logicalPath: String,
    val byteSize: Long,
    val sha256: String
)

data class HathorSourceSetIndex(
    val formatVersion: Int,
    val entries: List<HathorSourceIndexEntry>,
    val fingerprint: String
)

data class HathorSourceSet(
    val index: HathorSourceSetIndex,
    val files: List<HathorSourceFile>
) {
    init {
        require(index.entries.map { it.logicalPath } == files.map { it.logicalPath }) {
            "Source set index and files must have the same deterministic order."
        }
    }

    companion object {
        private const val FORMAT_VERSION = 1

        fun discover(root: Path): HathorSourceSet {
            require(Files.isDirectory(root)) { "Hathor source directory does not exist: $root" }
            val paths = Files.walk(root).use { stream ->
                stream.filter { Files.isRegularFile(it) }
                    .filter { it.fileName.toString().endsWith(".hathor") }
                    .map { root.relativize(it).toString().replace('\\', '/') }
                    .sorted()
                    .toList()
            }
            val files = paths.map { logicalPath ->
                val bytes = Files.readAllBytes(root.resolve(logicalPath.replace('/', java.io.File.separatorChar)))
                HathorSourceFile(logicalPath, decodeUtf8(bytes))
            }
            val entries = paths.map { logicalPath ->
                val bytes = Files.readAllBytes(root.resolve(logicalPath.replace('/', java.io.File.separatorChar)))
                HathorSourceIndexEntry(logicalPath, bytes.size.toLong(), sha256(bytes))
            }
            val fingerprint = sha256(
                buildString {
                    append(FORMAT_VERSION)
                    entries.forEach {
                        append('\n')
                        append(it.logicalPath)
                        append('|')
                        append(it.byteSize)
                        append('|')
                        append(it.sha256)
                    }
                }.toByteArray(StandardCharsets.UTF_8)
            )
            return HathorSourceSet(HathorSourceSetIndex(FORMAT_VERSION, entries, fingerprint), files)
        }

        private fun decodeUtf8(bytes: ByteArray): String = try {
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        } catch (exception: CharacterCodingException) {
            throw IllegalArgumentException("Hathor source is not valid UTF-8.", exception)
        }

        private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString(separator = "") { "%02x".format(it) }
    }
}
