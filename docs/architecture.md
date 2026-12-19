# Hathor foundation architecture

This repository starts Hathor as an Android library hosted by a small Compose
demo application. The first vertical slice proves the typed path from a Kotlin
variable declaration to a resolved component style and a visible Compose update.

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
  cards, text fields, and columns. Each adapter exposes a style data class,
  typed properties, and a `ComponentDescriptor`.

The planned animation and `.hathor` format modules are intentionally absent from
this first slice until their boundary contracts are defined against working
core types.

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

## First slice limitations

- Theme input is Kotlin authored; `.hathor` parsing and source location
  diagnostics are a later module.
- The current provider observes each component's dependency filtered Flow. A
  later optimization can share those subscriptions across repeated consumers.
- The component set is intentionally small. Additional adapters should follow
  the same descriptor and style data class pattern.
- Animation, responsive rules, theme serialization, and KSP generation remain
  separate milestones.
