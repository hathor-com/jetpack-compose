# Theme animation design

## Goal

Animate typed Hathor style changes in Compose while keeping theme resolution,
`.hathor` loading, and the platform-neutral evaluator synchronous and
deterministic. A theme or variable update produces the same target style as it
does today; Compose can move from the previous target to the new target over
time.

## Scope

This milestone includes:

- an opt-in Compose animation configuration
- typed style animation policies registered for `ComponentDescriptor` values
- stable animation state across theme and variable updates
- built-in animation policies for the current component styles where a useful
  interpolator exists
- tests for theme changes, variable changes, disabled animation, missing
  policies, retargeting, and registry validation

This milestone excludes animation declarations in `.hathor` files, serialized
animation specifications, animation changes to the evaluator or registry
contracts, layout transition orchestration, and automatic reduced-motion
policy discovery.

## Boundary

Animation belongs in `hathor-compose` because it depends on Compose runtime and
animation primitives. `hathor-format`, `hathor-core`, `hathor-theme`, and
`hathor-engine` continue to resolve a target `ThemeDefinition` and typed style
values without time or frame state. `hathor-components` supplies policies for
its own style data classes and remains the owner of component-specific
interpolation choices.

```text
ThemeDefinition + VariableStore
          |
          v
     ThemeEvaluator ---- typed target style ----> HathorTheme.style
                                                    |
                                      optional HathorStyleAnimator<S>
                                                    |
                                                    v
                                             animated style S
```

## API

`hathor-compose` provides:

```kotlin
data class HathorAnimationConfig(
    val enabled: Boolean = true,
    val durationMillis: Int = 300,
    val easing: Easing = FastOutSlowInEasing
) {
    init { require(durationMillis >= 0) }

    fun <T> spec(): FiniteAnimationSpec<T> = tween(durationMillis, easing)
}

fun interface HathorStyleAnimator<S : Any> {
    @Composable
    fun animate(target: S, config: HathorAnimationConfig): S
}

class HathorAnimationRegistry private constructor(...) {
    class Builder {
        fun <S : Any> register(
            component: ComponentDescriptor<S>,
            animator: HathorStyleAnimator<S>
        ): Builder

        fun build(): HathorAnimationRegistry
    }
}
```

`HathorProvider` accepts optional `animationConfig` and `animations`
parameters. Their defaults preserve current immediate behavior and keep all
existing call sites source compatible. `HathorTheme.style(component)` looks up
the component policy, returns the target directly when animation is disabled
or no policy is registered, and otherwise delegates to the typed policy.

The registry is keyed by stable component identity and rejects duplicate
registrations. Registration remains typed at the call site; the internal
heterogeneous map is private to the registry. A missing policy is valid and
means that the component changes immediately.

## State and retargeting

`HathorTheme.style` keeps its evaluator subscription and collected target style
alive while the provider's theme or variable values change. Animation state is
not keyed by the provider context, because disposing that state during a theme
switch would make the new target appear immediately. A new target retargets the
active Compose animation using the normal Compose animation behavior.

The evaluator remains responsible for dependency filtering. An unrelated
variable update produces no new target and therefore starts no animation.

## Built-in policies

`hathor-components` exposes a registry factory for its built-in policies. The
initial policies animate fields with clear Compose interpolators, including
button colors. Fields without a stable or useful interpolator retain the new
target immediately within the same style object. Custom components can provide
their own policy without changing `ComponentDescriptor` or the evaluator.

## Failure behavior

- Invalid animation configuration is rejected when constructed.
- Duplicate component policy registration fails while building the registry.
- A missing policy is not an error; the target style is returned immediately.
- Policy exceptions follow normal Compose exception behavior and are not
  converted into theme loading diagnostics.
- `.hathor` parsing and runtime source verification do not change for this
  milestone.

## Verification

Compose tests will use a controllable clock and a small typed test component to
verify:

1. the initial target is rendered immediately;
2. a theme switch moves through an intermediate animated value and reaches the
   final value after the configured duration;
3. a variable-driven target change animates through the same path;
4. a second target retargets an active animation without resetting to the old
   value;
5. disabled animation and missing policies return target styles immediately;
6. duplicate registry entries fail deterministically; and
7. the built-in button policy animates its supported color properties.

The existing JVM suite, connected Compose suite, and packaged `.hathor`
loading tests remain part of final verification.
