package com.mohamed.dev.hathor.compose.format

import com.mohamed.dev.hathor.format.HathorCodecRegistry
import com.mohamed.dev.hathor.format.primitiveHathorCodecs

fun composeHathorCodecs(): HathorCodecRegistry = HathorCodecRegistry.builder().apply {
    primitiveHathorCodecs().codecs.forEach { register(it) }
    register(ComposeColorCodec)
    register(ComposeShapeCodec)
    register(ComposePaddingValuesCodec)
    register(ComposeTextStyleCodec)
    register(ComposeVerticalArrangementCodec)
    register(ComposeHorizontalAlignmentCodec)
    register(ComposeHorizontalArrangementCodec)
    register(ComposeVerticalAlignmentCodec)
    register(ComposeBoxAlignmentCodec)
    register(ComposeDpCodec)
}.build()
