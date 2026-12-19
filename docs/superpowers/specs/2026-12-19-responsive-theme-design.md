# Responsive theme design

## Goal

Select a typed Hathor `ThemeDefinition` from caller-supplied Compose width so
the same component APIs can render different complete theme variants at
different sizes. Keep theme resolution, `.hathor` loading, evaluator logic, and
component descriptors unchanged.

## Scope

This milestone includes:

- an immutable responsive theme model owned by `hathor-compose`
- whole-theme variants selected by minimum width in density-independent pixels
- caller-supplied current width, with no direct window or configuration lookup
- provider integration that preserves the existing `HathorProvider` API
- validation for empty, duplicate, negative, unspecified, and non-finite widths
- Compose coverage for fallback selection, threshold changes, and stable
  selection within one breakpoint

This milestone excludes per-component responsive style tables, responsive
expressions inside `.hathor` files, automatic window observation, named
breakpoint systems, and layout orchestration.

## Boundary

Responsive selection belongs in `hathor-compose` because it consumes Compose's
`Dp` width and chooses a complete `ThemeDefinition` before the existing
`ThemeEvaluator` is created.

```text
caller width: Dp + HathorResponsiveTheme
                 |
                 v
       selected ThemeDefinition
                 |
                 v
         existing HathorProvider
                 |
                 v
           ThemeEvaluator
```

`hathor-core`, `hathor-theme`, `hathor-engine`, and `hathor-format` remain
platform neutral and time independent. A responsive theme can contain themes
loaded from `.hathor` assets, but the file format does not gain responsive
declarations in this milestone.

## API

`hathor-compose` provides:

```kotlin
data class HathorThemeVariant(
    val minWidth: Dp,
    val theme: ThemeDefinition
)

class HathorResponsiveTheme(
    val base: ThemeDefinition,
    variants: List<HathorThemeVariant>
) {
    val variants: List<HathorThemeVariant>

    fun resolve(width: Dp): ThemeDefinition
}
```

The constructor copies and sorts variants by ascending `minWidth`. It rejects
an empty variant list, duplicate minimum widths, unspecified or non-finite
minimum widths, and negative minimum widths. The supplied theme references are
immutable and are retained by reference.

`resolve(width)` rejects an unspecified, non-finite, or negative width. It
returns the theme from the highest `minWidth` that is less than or equal to the
width. The base theme is returned when no variant matches.

`HathorProvider` adds a responsive overload:

```kotlin
@Composable
fun HathorProvider(
    responsiveTheme: HathorResponsiveTheme,
    width: Dp,
    variables: VariableStore,
    registry: HathorRegistry,
    animationConfig: HathorAnimationConfig = HathorAnimationConfig(),
    animations: HathorAnimationRegistry = HathorAnimationRegistry.empty(),
    content: @Composable () -> Unit
)
```

The overload resolves the theme and delegates to the existing provider. Existing
three-argument plus content calls and the animation-enabled provider overload
remain source compatible. Callers own width measurement and pass updated width
as state. A width change that remains within the same selected theme does not
create a new evaluator; crossing a threshold selects the matching theme.

## Selection and animation

Minimum width thresholds are inclusive. Variants may be supplied in any order;
the immutable model sorts them before resolution. A responsive theme with a
base and `600.dp` and `840.dp` variants selects the base below `600.dp`, the
first variant from `600.dp` through `839.99.dp`, and the second variant from
`840.dp` upward.

When the selected theme changes, the existing provider creates the corresponding
evaluator target. Registered `HathorStyleAnimator` policies continue to animate
the target transition because their state is independent of the provider
context. Without a policy, the new target is returned immediately.

## Failure behavior

- An empty variant list fails during `HathorResponsiveTheme` construction.
- Duplicate thresholds fail deterministically during construction.
- Negative, unspecified, and non-finite thresholds fail during construction.
- Negative, unspecified, and non-finite resolve widths fail at the call site.
- A width below the first threshold returns the base theme.
- Theme validation and policy exceptions retain their existing behavior.

## Verification

JVM tests will verify:

1. empty, duplicate, negative, unspecified, and non-finite inputs fail;
2. variants are sorted and the highest matching threshold wins;
3. the base theme is returned below the first threshold; and
4. input theme references remain unchanged.

Compose tests will verify:

1. the responsive provider renders the base theme below a threshold;
2. changing caller-supplied width across a threshold renders the variant;
3. changing width within one threshold keeps the selected theme; and
4. an animation policy receives the target generated by a responsive theme
   switch through the existing provider path.

The existing JVM, connected Compose, animation, and packaged `.hathor` tests
remain part of final verification.
