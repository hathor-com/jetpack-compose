package com.mohamed.dev.hathor.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.Color
import com.mohamed.dev.hathor.compose.HathorAnimationConfig
import com.mohamed.dev.hathor.compose.HathorAnimationRegistry
import com.mohamed.dev.hathor.compose.HathorStyleAnimator

/** Built-in policies for style fields with a stable color interpolator. */
fun hathorComponentAnimations(): HathorAnimationRegistry = HathorAnimationRegistry.Builder()
    .register(HathorComponents.Button, HathorStyleAnimator { target, config ->
        target.copy(
            background = animateColor(target.background, config, "button background"),
            contentColor = animateColor(target.contentColor, config, "button content"),
            disabledBackground = animateColor(target.disabledBackground, config, "button disabled background"),
            disabledContentColor = animateColor(target.disabledContentColor, config, "button disabled content")
        )
    })
    .register(HathorComponents.Card, HathorStyleAnimator { target, config ->
        target.copy(
            background = animateColor(target.background, config, "card background"),
            contentColor = animateColor(target.contentColor, config, "card content")
        )
    })
    .register(HathorComponents.Text, HathorStyleAnimator { target, config ->
        target.copy(color = animateColor(target.color, config, "text color"))
    })
    .register(HathorComponents.TextField, HathorStyleAnimator { target, config ->
        target.copy(
            containerColor = animateColor(target.containerColor, config, "text field container"),
            contentColor = animateColor(target.contentColor, config, "text field content"),
            disabledContainerColor = animateColor(
                target.disabledContainerColor,
                config,
                "text field disabled container"
            ),
            disabledContentColor = animateColor(
                target.disabledContentColor,
                config,
                "text field disabled content"
            )
        )
    })
    .build()

@androidx.compose.runtime.Composable
private fun animateColor(
    target: Color,
    config: HathorAnimationConfig,
    label: String
): Color = animateColorAsState(
    targetValue = target,
    animationSpec = config.spec<Color>(),
    label = label
).value
