package com.mohamed.dev.ui.hathor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mohamed.dev.hathor.components.HathorComponents
import com.mohamed.dev.hathor.compose.HathorProvider
import com.mohamed.dev.hathor.compose.HathorTheme
import com.mohamed.dev.hathor.compose.format.HathorAssetSourceException
import com.mohamed.dev.hathor.compose.format.HathorAssetSourceSet
import com.mohamed.dev.hathor.compose.format.composeHathorCodecs
import com.mohamed.dev.hathor.core.HathorRegistry
import com.mohamed.dev.hathor.core.RegistryBuilder
import com.mohamed.dev.hathor.core.ThemeId
import com.mohamed.dev.hathor.format.HathorCatalogAggregator
import com.mohamed.dev.hathor.format.HathorCatalogRuntime
import com.mohamed.dev.hathor.format.HathorDiagnosticCode
import com.mohamed.dev.hathor.format.HathorLoadResult
import com.mohamed.dev.hathor.format.HathorThemeLoader
import com.mohamed.dev.hathor.variables.VariableStore
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HathorFileThemeTest {
    @get:Rule val composeRule = createComposeRule()

    private val appContext = InstrumentationRegistry.getInstrumentation().targetContext
    private val cool = Color(0xFF6750A4)
    private val warm = Color(0xFFB3261E)
    private val layerRed = Color(0xFFFF0000)

    @Test
    fun packaged_theme_resolves_parent_layer_local_override_and_variable_expression() {
        val loaded = loadTheme()
        val variables = VariableStore()

        composeRule.setContent {
            MaterialTheme {
                HathorProvider(loaded.theme, variables, loaded.registry) {
                    val style = HathorTheme.style(HathorComponents.Button)
                    Text(
                        "background:${if (style.background == cool) "cool" else "warm"} " +
                            "content:${if (style.contentColor == Color.White) "white" else "other"} " +
                            "disabled:${if (style.disabledContentColor == layerRed) "red" else "other"}"
                    )
                }
            }
        }

        composeRule.onNodeWithText("background:cool content:white disabled:red").assertIsDisplayed()
        composeRule.runOnIdle { variables.set(AppVariables.AccentColor, warm) }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasText("background:warm content:white disabled:red"))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    @Test
    fun packaged_theme_resolves_layout_component_overrides() {
        val loaded = loadTheme()

        composeRule.setContent {
            MaterialTheme {
                HathorProvider(loaded.theme, VariableStore(), loaded.registry) {
                    val row = HathorTheme.style(HathorComponents.Row)
                    val box = HathorTheme.style(HathorComponents.Box)
                    val spacer = HathorTheme.style(HathorComponents.Spacer)
                    Text(
                        "row:${if (row.horizontalArrangement == Arrangement.SpaceBetween) "spaceBetween" else "other"}/" +
                            "${if (row.verticalAlignment == Alignment.Bottom) "bottom" else "other"} " +
                            "box:${if (box.contentAlignment == Alignment.BottomEnd) "bottomEnd" else "other"} " +
                            "spacer:${spacer.width.value}dp/${spacer.height.value}dp"
                    )
                }
            }
        }

        composeRule.onNodeWithText("row:spaceBetween/bottom box:bottomEnd spacer:24.0dp/12.0dp")
            .assertIsDisplayed()
    }

    @Test
    fun missing_packaged_index_reports_source_set_mismatch() {
        val failure = assertThrows(HathorAssetSourceException::class.java) {
            HathorAssetSourceSet.fromAssets(appContext.assets, "hathor/missing-index.txt")
        }

        assertTrue(failure.diagnostics.any { it.code == HathorDiagnosticCode.SourceSetMismatch })
    }

    @Test
    fun catalog_registry_mismatch_fails_before_theme_resolution() {
        val sourceSet = HathorAssetSourceSet.fromAssets(appContext.assets, "hathor/index.txt")
        val catalog = HathorCatalogAggregator.aggregate(fragments())
        val result = HathorThemeLoader(
            RegistryBuilder().build(),
            composeHathorCodecs(),
            catalog
        ).load(sourceSet, ThemeId("demo"))

        assertTrue(result is HathorLoadResult.Failure)
        assertTrue(
            (result as HathorLoadResult.Failure).diagnostics.any {
                it.code == HathorDiagnosticCode.CatalogDeclarationMismatch
            }
        )
    }

    private fun loadTheme(): LoadedFileTheme {
        val fragments = fragments()
        val registry = RegistryBuilder().apply {
            fragments.forEach { it.registerInto(this) }
        }.build()
        val result = HathorThemeLoader(
            registry,
            composeHathorCodecs(),
            HathorCatalogAggregator.aggregate(fragments)
        ).load(
            HathorAssetSourceSet.fromAssets(appContext.assets, "hathor/index.txt"),
            ThemeId("demo")
        )
        return when (result) {
            is HathorLoadResult.Success -> LoadedFileTheme(result.theme, registry)
            is HathorLoadResult.Failure -> error(
                result.diagnostics.joinToString("\n") { "${it.code}: ${it.message}" }
            )
        }
    }

    private fun fragments() = HathorCatalogRuntime.loadFragments(appContext.classLoader)

    private data class LoadedFileTheme(
        val theme: com.mohamed.dev.hathor.theme.ThemeDefinition,
        val registry: HathorRegistry
    )
}
