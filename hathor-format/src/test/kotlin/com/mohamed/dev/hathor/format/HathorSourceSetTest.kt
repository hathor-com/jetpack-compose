package com.mohamed.dev.hathor.format

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class HathorSourceSetTest {
    @Test
    fun `discovery sorts logical paths and fingerprints content`() {
        val root = Files.createTempDirectory("hathor-source-set")
        Files.createDirectories(root.resolve("nested"))
        Files.writeString(root.resolve("z.hathor"), "{\"themes\": []}")
        Files.writeString(root.resolve("nested/a.hathor"), "{\"themes\": []}")
        Files.writeString(root.resolve("ignore.json"), "{}")

        val first = HathorSourceSet.discover(root)

        assertEquals(listOf("nested/a.hathor", "z.hathor"), first.index.entries.map { it.logicalPath })
        assertEquals(first.index.entries.map { it.logicalPath }, first.files.map { it.logicalPath })
        assertTrue(first.index.fingerprint.isNotBlank())

        Files.writeString(root.resolve("z.hathor"), "{\"themes\": [{\"id\": \"changed\"}]}")
        val second = HathorSourceSet.discover(root)

        assertNotEquals(first.index.fingerprint, second.index.fingerprint)
    }

    @Test
    fun `discovery rejects invalid utf8`() {
        val root = Files.createTempDirectory("hathor-invalid-utf8")
        Files.write(root.resolve("invalid.hathor"), byteArrayOf('{'.code.toByte(), 0xC3.toByte()))

        assertThrows(IllegalArgumentException::class.java) {
            HathorSourceSet.discover(root)
        }
    }
}
