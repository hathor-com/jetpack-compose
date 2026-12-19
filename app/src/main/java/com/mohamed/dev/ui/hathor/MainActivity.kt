package com.mohamed.dev.ui.hathor

import android.os.Bundle
import android.content.res.AssetManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mohamed.dev.hathor.components.ButtonProperties
import com.mohamed.dev.hathor.components.HathorButton
import com.mohamed.dev.hathor.components.HathorComponents
import com.mohamed.dev.hathor.components.hathorComponentAnimations
import com.mohamed.dev.hathor.compose.HathorAnimationConfig
import com.mohamed.dev.hathor.compose.HathorProvider
import com.mohamed.dev.hathor.compose.HathorTheme
import com.mohamed.dev.hathor.compose.format.HathorAssetSourceSet
import com.mohamed.dev.hathor.compose.format.composeHathorCodecs
import com.mohamed.dev.hathor.core.HathorRegistry
import com.mohamed.dev.hathor.core.RegistryBuilder
import com.mohamed.dev.hathor.core.ThemeId
import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.VariableId
import com.mohamed.dev.hathor.core.hathorRegistry
import com.mohamed.dev.hathor.core.hathorVariable
import com.mohamed.dev.hathor.format.HathorVariable
import com.mohamed.dev.hathor.format.HathorCatalogAggregator
import com.mohamed.dev.hathor.format.HathorCatalogRuntime
import com.mohamed.dev.hathor.format.HathorLoadResult
import com.mohamed.dev.hathor.format.HathorThemeLoader
import com.mohamed.dev.hathor.core.reference
import com.mohamed.dev.hathor.theme.theme
import com.mohamed.dev.hathor.variables.VariableStore
import com.mohamed.dev.hathor.variables.VariableValue
import com.mohamed.dev.hathor.theme.ThemeDefinition

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val loaded = loadPackagedTheme(assets)
        val variables = VariableStore(VariableValue(AppVariables.AccentColor, CoolAccent))
        setContent {
            HathorDemo(loaded.theme, loaded.registry, variables)
        }
    }
}

@Composable
private fun HathorDemo(theme: ThemeDefinition, registry: HathorRegistry, variables: VariableStore) {
    HathorProvider(
        theme = theme,
        variables = variables,
        registry = registry,
        animationConfig = HathorAnimationConfig(durationMillis = 300),
        animations = AppAnimations
    ) {
        MaterialTheme {
            Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                val style = HathorTheme.style(HathorComponents.Button)
                Column(
                    modifier = Modifier
                        .padding(innerPadding)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("Hathor typed theme slice", style = MaterialTheme.typography.headlineSmall)
                    Text(if (style.background == CoolAccent) "Accent: Violet" else "Accent: Crimson")
                    HathorButton(
                        label = "Change accent",
                        onClick = {
                            val next = if (variables.snapshot.read(AppVariables.AccentColor) == CoolAccent) {
                                WarmAccent
                            } else {
                                CoolAccent
                            }
                            variables.set(AppVariables.AccentColor, next)
                        }
                    )
                }
            }
        }
    }
}

private val AppAnimations by lazy { hathorComponentAnimations() }

object AppVariables {
    @HathorVariable("app.accent", "compose.color", "compose.color")
    val AccentColor = hathorVariable(
        id = VariableId<Color>("app.accent"),
        defaultValue = CoolAccent,
        type = TypeDescriptor.of(Color::class, com.mohamed.dev.hathor.core.TypeId("compose.color"), "Color")
    )
}

private val CoolAccent = Color(0xFF6750A4)
private val WarmAccent = Color(0xFFB3261E)

private val AppTheme = theme(ThemeId("app.demo"), "Hathor Demo") {
    set(ButtonProperties.Background, AppVariables.AccentColor.reference())
}

private val AppFragments by lazy { HathorCatalogRuntime.loadFragments() }
private val AppCatalog by lazy { HathorCatalogAggregator.aggregate(AppFragments) }
private val AppRegistry by lazy {
    RegistryBuilder().apply {
        AppFragments.forEach { it.registerInto(this) }
    }.build()
}

private data class LoadedTheme(
    val theme: ThemeDefinition,
    val registry: HathorRegistry
)

private fun loadPackagedTheme(assetManager: AssetManager): LoadedTheme {
    val sourceSet = HathorAssetSourceSet.fromAssets(
        assetManager,
        "hathor/index.txt"
    )
    return when (val result = HathorThemeLoader(AppRegistry, composeHathorCodecs(), AppCatalog)
        .load(sourceSet, ThemeId("demo"))) {
        is HathorLoadResult.Success -> LoadedTheme(result.theme, AppRegistry)
        is HathorLoadResult.Failure -> error(
            result.diagnostics.joinToString("\n") { "${it.code}: ${it.message}" }
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HathorDemoPreview() {
    HathorDemo(
        theme = AppTheme,
        registry = AppRegistry,
        variables = remember { VariableStore(VariableValue(AppVariables.AccentColor, CoolAccent)) }
    )
}
