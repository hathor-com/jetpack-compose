package com.mohamed.dev.ui.hathor

import androidx.compose.ui.graphics.Color
import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.TypeId
import com.mohamed.dev.hathor.core.VariableId
import com.mohamed.dev.hathor.core.hathorVariable
import com.mohamed.dev.hathor.format.HathorVariable

internal val CoolAccent = Color(0xFF6750A4)

object AppVariables {
    @HathorVariable("app.accent", "compose.color", "compose.color")
    val AccentColor = hathorVariable(
        id = VariableId<Color>("app.accent"),
        defaultValue = CoolAccent,
        type = TypeDescriptor.of(Color::class, TypeId("compose.color"), "Color")
    )
}
