package com.mohamed.dev.hathor.format.gradle

import java.nio.file.Files
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HathorFormatPluginTest {
    @Test
    fun `plugin validates and indexes deterministic source sets`() {
        val projectDir = Files.createTempDirectory("hathor-gradle-valid").toFile()
        projectDir.resolve("settings.gradle.kts").writeText("rootProject.name = \"fixture\"\n")
        projectDir.resolve("build.gradle.kts").writeText(
            """
            plugins { id("com.mohamed.dev.hathor.format") }
            hathorFormat { sourceDirectory.set(layout.projectDirectory.dir("themes")) }
            """.trimIndent()
        )
        projectDir.resolve("themes").mkdirs()
        projectDir.resolve("themes/theme.hathor").writeText(
            "{\"themes\":[{\"id\":\"default\",\"name\":\"Default\"}]}"
        )

        val result = GradleRunner.create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments("generateHathorSourceIndexDebug", "validateHathorThemesDebug", "--stacktrace")
            .build()

        assertEquals(TaskOutcome.SUCCESS, result.task(":generateHathorSourceIndexDebug")?.outcome)
        assertEquals(TaskOutcome.SUCCESS, result.task(":validateHathorThemesDebug")?.outcome)
        assertTrue(projectDir.resolve("build/generated/hathor/debug/assets/hathor/index.txt").isFile)
    }

    @Test
    fun `plugin reports missing theme references`() {
        val projectDir = Files.createTempDirectory("hathor-gradle-invalid").toFile()
        projectDir.resolve("settings.gradle.kts").writeText("rootProject.name = \"fixture\"\n")
        projectDir.resolve("build.gradle.kts").writeText("plugins { id(\"com.mohamed.dev.hathor.format\") }\n")
        projectDir.resolve("src/main/hathor").mkdirs()
        projectDir.resolve("src/main/hathor/theme.hathor").writeText(
            "{\"themes\":[{\"id\":\"default\",\"parent\":\"missing\"}]}"
        )

        val result = GradleRunner.create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments("validateHathorThemesDebug")
            .buildAndFail()

        assertTrue(result.output.contains("MissingThemeReference"))
    }
}
