# Layout components design

## Goal

Expand Hathor's built-in Compose adapter set with themed `Row`, `Box`, and
`Spacer` components. Each adapter uses the existing typed descriptor and style
model, and its properties can be authored in Kotlin themes or `.hathor` files.

## Scope

This milestone includes:

- `HathorRow` with themed horizontal arrangement and vertical alignment
- `HathorBox` with themed content alignment
- `HathorSpacer` with themed fixed width and height in `Dp`
- preserving caller modifiers, including parent-specific `weight` modifiers
- Compose `.hathor` codecs and canonical schemas for the required layout values
- KSP catalog discovery, runtime style resolution, and rendered layout tests

This milestone excludes nested layout DSL changes, responsive layout values,
adaptive measurement, weight as a theme property, arrangement spacing values
such as `spacedBy`, and built-in animations for layout properties. Callers
continue to provide children through normal Compose scopes and use modifiers for
parent-specific sizing behavior.

## Existing boundary

`HathorColumn` already follows the desired adapter pattern:

```text
typed properties -> ComponentDescriptor -> HathorTheme.style -> Compose layout
```

The new adapters live in `hathor-components`. Compose value decoders remain in
`hathor-compose`, and canonical codec schemas remain in platform-neutral
`hathor-format`. `@HathorComponent` and `@HathorProperty` annotations continue to
drive deterministic KSP catalogs. `hathor-core` and `hathor-engine` do not
change.

## Public API and defaults

The component module adds these composables:

```kotlin
@Composable
fun HathorRow(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
)

@Composable
fun HathorBox(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
)

@Composable
fun HathorSpacer(modifier: Modifier = Modifier)
```

Each composable reads its own typed style with `HathorTheme.style` and passes
the caller modifier through to the matching Compose layout. Existing
`HathorColumn` APIs and behavior remain unchanged.

Public style models and properties are:

| Component | Style | Property IDs | Defaults |
| --- | --- | --- | --- |
| Row | `RowStyle(horizontalArrangement: Arrangement.Horizontal, verticalAlignment: Alignment.Vertical)` | `components.row.horizontalArrangement`, `components.row.verticalAlignment` | `Arrangement.Start`, `Alignment.Top` |
| Box | `BoxStyle(contentAlignment: Alignment)` | `components.box.contentAlignment` | `Alignment.TopStart` |
| Spacer | `SpacerStyle(width: Dp, height: Dp)` | `components.spacer.width`, `components.spacer.height` | `0.dp`, `0.dp` |

`SpacerStyle` rejects negative, unspecified, NaN, and infinite dimensions during
construction. Passing a caller modifier such as `Modifier.weight(1f)` remains
supported; weight is supplied by the caller's Row or Column scope and is not a
theme property. `HathorSpacer` places the caller modifier before the themed
width and height modifiers in the Compose chain, preserving caller sizing and
parent-scope constraints.

## Serialized value codecs

The following strict codecs are added to `hathor-compose` and registered by
`composeHathorCodecs()`:

- `compose.arrangement.horizontal`, a string accepting `start`, `center`,
  `end`, `spaceEvenly`, `spaceBetween`, and `spaceAround`.
- `compose.alignment.vertical`, a string accepting `top`, `center`, and
  `bottom`.
- `compose.alignment.box`, a string accepting `topStart`, `topCenter`,
  `topEnd`, `centerStart`, `center`, `centerEnd`, `bottomStart`,
  `bottomCenter`, and `bottomEnd`.
- `compose.dp`, a string dimension such as `0dp` or `12.5dp`; values must be
  finite and non-negative.

`hathor-format` declares matching canonical schemas with string shape and value
or unit constraints. Codecs reject non-string input, unknown names, invalid
units, negative dimensions, and non-finite dimensions with the existing
`TypeMismatch` diagnostic. No aliases or permissive fallback values are added.

KSP discovers each new annotated property and component. The generated catalogs
include their component and property IDs, runtime types, and codec IDs. The
existing Column IDs, property contracts, defaults, and codec IDs remain
unchanged; the generated aggregate includes the additional declarations.

## Resolution and animation

The new descriptors resolve through the existing `ThemeEvaluator` and
`HathorProvider`. Missing properties use the defaults in the table above. Row
arrangement and alignment, Box content alignment, and Spacer dimensions snap to
the new resolved style immediately. `hathorComponentAnimations()` gains no
layout policy registrations because these properties do not have a built-in
interpolator in the current animation model.

## Failure behavior

- A serialized property with the wrong AST shape fails with a `TypeMismatch`
  diagnostic.
- Unknown arrangement or alignment names fail with a `TypeMismatch` diagnostic.
- A `Dp` serialized with a unit other than `dp`, or with a negative or
  non-finite number, fails with a `TypeMismatch` diagnostic.
- Invalid Kotlin `SpacerStyle` dimensions fail at style construction.
- Unregistered new components and unsupported properties retain existing theme
  validation diagnostics.
- A caller modifier retains normal Compose modifier ordering and parent scope
  requirements.

## Verification

JVM codec tests will verify every accepted value, exact returned Compose value,
wrong input shapes, unknown names, wrong units, negative dimensions, and
non-finite dimensions. Component tests will verify descriptor defaults and
Kotlin theme overrides.

Connected Compose tests will verify Row arrangement and vertical alignment,
Box child alignment, Spacer fixed dimensions, caller modifier composition with
`weight`, and Column regression behavior. A packaged `.hathor` test will verify
catalog discovery and runtime loading for all three new component styles.

The full JVM suite, debug assembly and Hathor packaging validation, and
connected Android suite remain part of final verification.
