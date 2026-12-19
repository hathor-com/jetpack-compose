package com.mohamed.dev.hathor.compose.format

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.mohamed.dev.hathor.format.HathorAstValue
import com.mohamed.dev.hathor.format.HathorCodecRegistry
import com.mohamed.dev.hathor.format.HathorValueCodec
import com.mohamed.dev.hathor.format.CodecId
import com.mohamed.dev.hathor.format.HathorValueDecodeException
import com.mohamed.dev.hathor.format.SourceLocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ComposeCodecTest {
    private val codecs = composeHathorCodecs()
    private val location = SourceLocation("codec.hathor", 0, 1, 1)

    @Test
    fun `color accepts rgb and argb forms`() {
        val codec = codec<Color>(ComposeCodecIds.Color)

        assertEquals(Color(0xFF112233), codec.decode(string("#112233"), location))
        assertEquals(Color(0x80112233), codec.decode(string("#80112233"), location))
    }

    @Test
    fun `color rejects shorthand and named values`() {
        val codec = codec<Color>(ComposeCodecIds.Color)

        assertThrows(HathorValueDecodeException::class.java) { codec.decode(string("red"), location) }
        assertThrows(HathorValueDecodeException::class.java) { codec.decode(string("#123"), location) }
    }

    @Test
    fun `shape and padding decode dp values and reject aggregate conflicts`() {
        val shape = codec<androidx.compose.ui.graphics.Shape>(ComposeCodecIds.Shape).decode(
            objectValue("kind" to string("rounded"), "radius" to string("8dp")),
            location
        )
        val padding = codec<PaddingValues>(ComposeCodecIds.PaddingValues).decode(
            objectValue("horizontal" to string("24dp"), "vertical" to string("8dp")),
            location
        )

        assertTrue(shape is RoundedCornerShape)
        assertEquals(24.dp, padding.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr))
        assertEquals(8.dp, padding.calculateTopPadding())
        assertThrows(HathorValueDecodeException::class.java) {
            codec<PaddingValues>(ComposeCodecIds.PaddingValues).decode(
                objectValue("all" to string("8dp"), "top" to string("2dp")),
                location
            )
        }

        val corners = codec<androidx.compose.ui.graphics.Shape>(ComposeCodecIds.Shape).decode(
            objectValue(
                "kind" to string("rounded"),
                "topStart" to string("1dp"),
                "topEnd" to string("2dp"),
                "bottomEnd" to string("3dp"),
                "bottomStart" to string("4dp")
            ),
            location
        )
        assertTrue(corners is RoundedCornerShape)
        assertThrows(HathorValueDecodeException::class.java) {
            codec<androidx.compose.ui.graphics.Shape>(ComposeCodecIds.Shape).decode(
                objectValue("kind" to string("rounded"), "unknown" to string("1dp")),
                location
            )
        }
    }

    @Test
    fun `text style uses defaults for omitted fields`() {
        val style = codec<TextStyle>(ComposeCodecIds.TextStyle).decode(
            objectValue("fontSize" to string("14sp")),
            location
        )

        assertEquals(TextStyle.Default.color, style.color)
        assertEquals(14f, style.fontSize.value, 0.001f)
    }

    @Test
    fun `arrangement and alignment use stable logical identifiers`() {
        val arrangement = codec<androidx.compose.foundation.layout.Arrangement.Vertical>(ComposeCodecIds.VerticalArrangement)
            .decode(string("spaceBetween"), location)
        val alignment = codec<Alignment.Horizontal>(ComposeCodecIds.HorizontalAlignment).decode(string("start"), location)

        assertEquals(androidx.compose.foundation.layout.Arrangement.SpaceBetween, arrangement)
        assertEquals(Alignment.Start, alignment)
    }

    private fun string(value: String) = HathorAstValue.StringValue(value, location)

    @Suppress("UNCHECKED_CAST")
    private fun <T : Any> codec(id: CodecId): HathorValueCodec<T> =
        codecs.require(id) as HathorValueCodec<T>

    private fun objectValue(vararg fields: Pair<String, HathorAstValue>) = HathorAstValue.ObjectValue(
        fields.map { HathorAstValue.Field(it.first, it.second, location) },
        location
    )
}
