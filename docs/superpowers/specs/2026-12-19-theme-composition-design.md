# Theme composition design

## Goal

Add reusable theme composition to Hathor while preserving the existing
`ThemeDefinition` provider API, single-parent inheritance, typed overrides, and
dependency-filtered Compose updates.

## Public API

Add a factory in `hathor-theme`:

```kotlin
fun composeThemes(
    id: ThemeId,
    name: String,
    vararg layers: ThemeDefinition
): ThemeDefinition
```

The factory requires at least one layer. Layers are supplied in base-to-top
order. The returned `ThemeDefinition` keeps an immutable internal layer list;
the existing public constructor and `theme(...)` DSL continue to create normal
single-parent definitions.

Composition is intentionally represented by `ThemeDefinition`, so these APIs
remain unchanged:

- `HathorProvider(theme: ThemeDefinition, ...)`
- `ThemeEvaluator(theme: ThemeDefinition, ...)`
- `theme(..., parent = ...)`

Callers can add a composed theme as the parent of another theme when they need
one final local override layer.

## Precedence

For a normal theme, the current rule remains: a child override wins over the
same property in its parent, and missing properties use the property default.

For composed themes:

1. Resolve each layer's own parent chain using normal child-over-parent rules.
2. Merge the resolved layers from first to last.
3. The last layer defining a property wins.
4. Missing properties fall back to the typed component property default.

Input themes remain immutable. Composition does not mutate or rewrite any
layer supplied to the factory.

## Validation

`ThemeValidator` will traverse both parent and composition edges. It will keep
identity-based cycle detection so a graph that loops through either edge fails
before evaluation. A new `ThemeCompositionCycle` validation code identifies
cycles that include composition edges; existing parent-only cycles retain
`ThemeParentCycle`.

All overrides and variable dependencies in every reachable layer are checked
against the supplied registry. Duplicate overrides within one theme retain the
current `DuplicateOverride` diagnostic. Reusing the same immutable layer in
multiple places is valid and is visited once for validation.

## Evaluation and reactivity

`ThemeEvaluator` will replace its parent-only walk with a private flattening
operation that produces the same effective `Map<ThemeProperty<*>, ThemeOverride>`
used today. The flattening operation processes parent chains before their child
overrides and processes composition layers in base-to-top order.

Dependency tracking is calculated from the final effective override map. A
variable referenced only by a shadowed lower layer therefore cannot trigger a
style update. Existing component registration and typed value validation remain
unchanged.

## Tests

Add `hathor-theme` tests for:

- one layer and multiple layers
- last-layer-wins property precedence
- default fallback for missing properties
- parent inheritance inside a composed layer
- parent and composition cycle diagnostics
- immutable input definitions

Add `hathor-engine` tests for:

- resolved styles from composed themes
- dependency filtering when a lower layer is shadowed
- variable updates that affect the winning layer

Keep the existing Compose provider tests as compatibility coverage and add one
provider case using a composed theme to prove the public path works end to end.

## Scope limits

This milestone does not add named theme slots, theme serialization, animations,
responsive breakpoints, or automatic theme discovery. Those features can build
on the composed `ThemeDefinition` contract later.
