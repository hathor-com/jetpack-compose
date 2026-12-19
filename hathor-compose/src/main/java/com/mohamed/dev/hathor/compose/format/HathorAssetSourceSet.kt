package com.mohamed.dev.hathor.compose.format

import android.content.res.AssetManager
import com.mohamed.dev.hathor.format.HathorDiagnostic
import com.mohamed.dev.hathor.format.HathorDiagnosticCode
import com.mohamed.dev.hathor.format.HathorSourceFile
import com.mohamed.dev.hathor.format.HathorSourceIndexCodec
import com.mohamed.dev.hathor.format.HathorSourceSet
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

class HathorAssetSourceException(
    val diagnostics: List<HathorDiagnostic>
) : IllegalArgumentException(
    diagnostics.joinToString("\n") { "${it.code}: ${it.message}" }
)

object HathorAssetSourceSet {
    fun fromAssets(assetManager: AssetManager, indexPath: String): HathorSourceSet {
        val diagnostics = mutableListOf<HathorDiagnostic>()
        val indexText = runCatching {
            assetManager.open(indexPath).use { it.readBytes().decodeUtf8() }
        }.getOrElse { failure ->
            throw HathorAssetSourceException(
                listOf(HathorDiagnostic(
                    HathorDiagnosticCode.SourceSetMismatch,
                    "Cannot read Hathor source index '$indexPath': ${failure.message}"
                ))
            )
        }
        val index = runCatching { HathorSourceIndexCodec.parse(indexText) }.getOrElse { failure ->
            throw HathorAssetSourceException(
                listOf(HathorDiagnostic(
                    HathorDiagnosticCode.SourceSetMismatch,
                    "Hathor source index '$indexPath' is invalid: ${failure.message}"
                ))
            )
        }
        val files = index.entries.mapNotNull { entry ->
            val bytes = runCatching { assetManager.open(entry.logicalPath).use { it.readBytes() } }
                .getOrElse { failure ->
                    diagnostics += HathorDiagnostic(
                        HathorDiagnosticCode.SourceSetMismatch,
                        "Indexed Hathor asset '${entry.logicalPath}' is missing: ${failure.message}"
                    )
                    return@mapNotNull null
                }
            val actualHash = sha256(bytes)
            if (bytes.size.toLong() != entry.byteSize || actualHash != entry.sha256) {
                diagnostics += HathorDiagnostic(
                    HathorDiagnosticCode.SourceSetMismatch,
                    "Indexed Hathor asset '${entry.logicalPath}' does not match its recorded size or hash."
                )
                return@mapNotNull null
            }
            val content = runCatching { bytes.decodeUtf8() }.getOrElse { failure ->
                diagnostics += HathorDiagnostic(
                    HathorDiagnosticCode.SourceSetMismatch,
                    "Indexed Hathor asset '${entry.logicalPath}' is not valid UTF-8: ${failure.message}"
                )
                return@mapNotNull null
            }
            HathorSourceFile(entry.logicalPath, content)
        }
        if (diagnostics.isNotEmpty()) throw HathorAssetSourceException(diagnostics)
        return HathorSourceSet(index, files)
    }

    private fun ByteArray.decodeUtf8(): String = try {
        StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(this))
            .toString()
    } catch (exception: CharacterCodingException) {
        throw IllegalArgumentException("Invalid UTF-8.", exception)
    }

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes)
        .joinToString(separator = "") { "%02x".format(it) }
}
