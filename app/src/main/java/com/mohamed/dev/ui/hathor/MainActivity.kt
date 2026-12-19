package com.mohamed.dev.ui.hathor

import android.os.Bundle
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
import com.mohamed.dev.hathor.compose.HathorProvider
import com.mohamed.dev.hathor.compose.HathorTheme
import com.mohamed.dev.hathor.core.ThemeId
import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.VariableId
import com.mohamed.dev.hathor.core.hathorRegistry
import com.mohamed.dev.hathor.core.hathorVariable
import com.mohamed.dev.hathor.format.HathorVariable
import com.mohamed.dev.hathor.core.reference
import com.mohamed.dev.hathor.theme.theme
import com.mohamed.dev.hathor.variables.VariableStore
import com.mohamed.dev.hathor.variables.VariableValue

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HathorDemo()
        }
    }
}

@Composable
private fun HathorDemo() {
    val variables = remember {
        VariableStore(VariableValue(AppVariables.AccentColor, CoolAccent))
    }

    HathorProvider(theme = AppTheme, variables = variables, registry = AppRegistry) {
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

private val AppRegistry = hathorRegistry {
    component(HathorComponents.Button)
    variable(AppVariables.AccentColor)
}

@Preview(showBackground = true)
@Composable
private fun HathorDemoPreview() {
    HathorDemo()
}
