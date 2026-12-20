# Hathor foundation architecture

This repository hosts Hathor as an Android library with a small Compose demo
application. The demo proves both typed Kotlin themes and deterministic
`.hathor` themes loaded from packaged assets before Compose installs the
provider.

## Module graph

```text
app
└── hathor-components
    └── hathor-compose
        ├── hathor-engine
        │   ├── hathor-theme
        │   ├── hathor-variables
        │   └── hathor-core
        ├── hathor-theme
        ├── hathor-variables
    └── hathor-core
```

The format pipeline adds three JVM modules around that graph:

```text
hathor-format-gradle ──> hathor-format ──> hathor-core + hathor-theme
hathor-ksp ────────────> hathor-format
```

- `hathor-core` contains typed identities, runtime type descriptors, variables,
  expressions, properties, component descriptors, overrides, and diagnostics.
- `hathor-theme` contains immutable theme definitions, the Kotlin theme DSL,
  inheritance, ordered composition, and validation.
- `hathor-variables` contains the Flow backed variable scope and immutable
  snapshots.
- `hathor-engine` evaluates inheritance, typed expressions, overrides, and
  component styles.
- `hathor-compose` connects a variable scope to Compose through
  `HathorProvider`, a registry, and a composition local.
- `hathor-components` contains typed Material 3 adapters for buttons, text,
  cards, text fields, and layouts. Each adapter exposes a style data class,
  typed properties, and a `ComponentDescriptor`.
- `hathor-format` owns the strict `.hathor` parser, source-set index, canonical
  codec schemas, catalog metadata, and typed theme loader.
- `hathor-ksp` emits deterministic declaration catalogs and registry fragments.
- `hathor-format-gradle` aggregates catalogs, validates theme references,
  generates source indexes, and verifies Android asset packaging per variant.

The format pipeline stays platform neutral. Compose codecs and Android asset
loading live in `hathor-compose`; the Gradle plugin never loads Compose classes.

## Foundational decisions

1. Built in declarations are Kotlin objects and properties. Component styles are
   retrieved from `HathorTheme.style(HathorComponents.Button)`, so the style
   type is inferred from the descriptor.
2. A property carries its `TypeDescriptor<T>` and default value. Kotlin rejects
   incompatible theme assignments at authored call sites; serialized input can
   use `requireValue` for an explicit runtime diagnostic at the boundary.
3. Theme overrides store typed `ThemeExpression<T>` values. The internal
   heterogeneous collection is a collection of typed override contracts rather
   than a `Map<String, Any>` API.
4. Variables are identity objects with generic types. `VariableStore` publishes
   immutable snapshots through `StateFlow`, and variable references are typed
   expressions.
5. Parent themes are resolved from ancestor to child, and composed layers are
   merged from base to top. The last matching property wins, and a component
   property falls back to its typed default.
6. Registries validate stable identifiers and declarations at startup. Text
   identifiers are not used for ordinary runtime lookups.
7. Compose observes each component through the evaluator's dependency filtered
   Flow, so unrelated variable updates do not re-evaluate that style.

## External theme loading

`.hathor` files contain theme IDs, parent references, ordered layers, and typed
property expressions. Gradle discovers files in ordinal logical-path order,
aggregates KSP catalog metadata, validates references, and emits an index with
content hashes. Android packaging verifies every indexed file. Runtime reads the
index, verifies each asset hash, loads generated catalog fragments, resolves the
requested theme, and only then calls `HathorProvider`.

The demo uses a parent theme, a composed layer, a local override, and a variable
expression. The parent supplies the button background from `app.accent`, the
layer supplies disabled content color, and the demo theme supplies content color.

## Theme animation

Theme resolution remains synchronous and deterministic. `hathor-compose` receives
the typed target style from `ThemeEvaluator`, then applies an optional
`HathorStyleAnimator<S>` policy at the Compose boundary. `HathorProvider` accepts
`HathorAnimationConfig` and a typed `HathorAnimationRegistry`; an empty registry
keeps existing providers immediate.

Animation state stays alive while the provider theme or variable values change.
The evaluator continues to filter dependencies, so an unrelated variable update
does not start a transition. A new target retargets an active Compose animation
from its current value. Missing policies return the target immediately.

`hathor-components` exposes `hathorComponentAnimations()` with policies for
buttons, cards, text, and text fields. Their color fields use Compose color
animation. Shapes, padding, text styles, arrangement, alignment, and integer
fields use the new target immediately within the same style object. Custom
components can register their own typed policies. Animation specifications are
configured in Kotlin; `.hathor` files contain no animation declarations.

## Responsive themes

`hathor-compose` provides `HathorResponsiveTheme`, an immutable collection of
complete `ThemeDefinition` variants selected by caller-supplied width in `Dp`.
Variants use inclusive minimum widths; the highest matching threshold wins and
the base theme is the fallback below the first threshold. The model validates
and sorts thresholds while keeping the theme graph itself unchanged.

The responsive `HathorProvider` overload resolves the selected theme before
creating the existing evaluator. Callers own width measurement and pass the
current value as state. Crossing a threshold selects a new evaluator target;
the existing animation registry can animate that target transition. Width
changes inside one selected variant keep the same theme. Responsive selection
is configured in Kotlin, and `.hathor` files contain no responsive declarations.

## Provider subscription sharing

`hathor-compose` keeps an internal lazy `HathorStyleSubscriptionCache` in each
provider context. The first request for a component creates one shared
`StateFlow` from `ThemeEvaluator.observe` with `stateIn` and
`SharingStarted.WhileSubscribed()`. Repeated style consumers reuse that state,
so evaluator work and upstream variable observation are shared only for
components that are actually used.

Each consumer still collects the shared state with
`collectAsStateWithLifecycle`, and each applies its own animation policy. A
changed evaluator or variable scope creates and disposes a new cache. Nested
providers keep independent caches and variable scopes. The public provider and
`HathorTheme.style` APIs remain unchanged.

## Built-in components

`hathor-components` provides `HathorButton`, `HathorCard`, `HathorText`,
`HathorTextField`, `HathorColumn`, `HathorRow`, `HathorBox`, and
`HathorSpacer`. Each adapter has a typed style, theme properties, and a
component descriptor that participates in generated catalog registration.

Row arrangement and alignment, Box content alignment, and Spacer dimensions
apply immediately when the resolved theme changes. A caller supplies Spacer
weight through its parent `RowScope` or `ColumnScope`; weight is not a theme
property.
