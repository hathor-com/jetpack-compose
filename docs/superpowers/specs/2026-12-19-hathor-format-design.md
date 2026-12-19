# `.hathor` theme loading design

## Goal

Add a deterministic external theme format that can be validated during Gradle
builds and loaded at runtime. The format must preserve Hathor's typed
`ThemeDefinition` graph, ordered `composeThemes()` semantics, registry-backed
identities, dependency-filtered evaluation, and source locations in diagnostics.

The first implementation targets the current Jetpack Compose integration. The
shared language and compiler contracts remain platform-neutral so another
native integration can register codecs later without changing the parser.

## Scope

This milestone includes:

- strict JSON-like `.hathor` syntax with source-spanned parsing
- theme definitions, parent references, ordered composition layers, overrides,
  and typed variable expressions
- a shared parser and schema validator used by Gradle and runtime loading
- deterministic source-set discovery, indexing, packaging, and runtime checks
- KSP generated declaration catalogs and typed registry fragments
- build-time catalog validation and runtime registry consistency checks
- primitive codecs and codecs for every current Compose property type
- diagnostics with stable codes, severity, source file, line, column, and field
  path
- tests for parser behavior, graph resolution, dependency tracking, catalog
  generation, incremental validation, and Compose loading

This milestone excludes file watching, hot reload, imports, animations,
responsive rules, and new component, property, or variable declarations in
`.hathor` files.

## File syntax

A source file contains a strict object with a `themes` array. Files do not
declare components, properties, or variables. Those declarations continue to
come from Kotlin code and the generated Hathor catalog.

```json
{
  "themes": [
    {
      "id": "brand.dark",
      "name": "Brand Dark",
      "parent": "brand.base",
      "layers": ["palette.dark", "density.compact"],
      "overrides": {
        "components.button.background": "#6750A4",
        "components.button.contentColor": {
          "$variable": "brand.accent"
        }
      }
    }
  ]
}
```

The parser rejects malformed JSON, duplicate object keys, unknown fields,
trailing tokens, invalid value shapes, and unsupported expression forms. Every
AST node stores its source file, byte offset, line, column, and field path.

Duplicate JSON object keys are syntax-level `DuplicateField` diagnostics. The
existing `DuplicateOverride` diagnostic remains for semantic or programmatic
construction that places the same `ThemeProperty` more than once in one
`ThemeDefinition`. A property repeated in different composition layers is
valid, and a child override of a parent property is valid; both use the
documented precedence rules.

### Theme references

`parent` and `layers` contain theme IDs. The Gradle task validates all files in
one configured source set together, so references can cross files without an
import language. Runtime loading receives the packaged source set index and
loads the same logical file set.

Theme IDs are globally unique within the source set. A missing parent or layer,
duplicate theme ID, or cycle through parent or layer edges is a critical
diagnostic. The loader does not return a usable `ThemeDefinition` graph while a
critical reference or semantic error remains.

Parent-only cycles use `ThemeParentCycle`. A cycle whose closed path contains
at least one composition-layer edge, including a mixed parent/composition
cycle, uses `ThemeCompositionCycle`. A shared ancestor reached from two
different branches is not a cycle because cycle detection tracks the active
path separately from completed nodes.

## Resolution semantics

Every theme uses the same recursive operation:

```text
resolve(theme):
  effective = resolve(theme.parent), if parent exists
  for layer in theme.layers, from first to last:
    merge(resolve(layer))
  merge(theme.overrides)
```

Precedence is therefore:

```text
parent < layer 1 < layer 2 < ... < final layer < current theme overrides
```

Each composition layer resolves its own parent chain, layers, and local
overrides before it is merged. A normal parent-child theme has no layers, so a
child override retains the current child-over-parent behavior. A theme can
combine a parent, ordered layers, and local overrides without introducing a
second inheritance model.

### Normal parent-child theme

```json
{
  "themes": [
    { "id": "base", "overrides": { "button.background": "#111111" } },
    {
      "id": "dark",
      "parent": "base",
      "overrides": { "button.background": "#222222" }
    }
  ]
}
```

`dark.button.background` resolves to `#222222`.

### Multiple composition layers

```json
{
  "themes": [
    { "id": "palette", "overrides": { "button.background": "#111111" } },
    { "id": "density", "overrides": { "button.background": "#222222" } },
    { "id": "screen", "layers": ["palette", "density"] }
  ]
}
```

`screen.button.background` resolves to `#222222` because `density` is the last
layer.

### Parent, composition, and local overrides

```json
{
  "themes": [
    { "id": "base", "overrides": { "button.background": "#111111" } },
    { "id": "palette", "overrides": { "button.background": "#222222" } },
    {
      "id": "screen",
      "parent": "base",
      "layers": ["palette"],
      "overrides": { "button.background": "#333333" }
    }
  ]
}
```

`screen.button.background` resolves to `#333333`. Removing the local override
resolves to `#222222`.

Repeated properties across layers use the last layer's value. Duplicate
overrides in one theme retain the existing `DuplicateOverride` validation
diagnostic.

## Typed expressions

Constant values are decoded by the property codec. Variable references and
conditionals preserve the existing `ThemeExpression<T>` model:

```json
{ "$variable": "brand.accent" }
```

```json
{
  "$if": { "$variable": "brand.highContrast" },
  "$then": "#FFFFFF",
  "$else": "#111111"
}
```

The resolver verifies that every referenced variable exists in the registry
and that every branch decodes to the property's declared type. Nested
expressions collect the union of their variable dependencies. A property is
reevaluated only when one of those dependencies changes; unrelated updates do
not invalidate it. Multiple properties can share a variable without changing
the existing per-component dependency filtering.

The resolver also builds a dependency graph for any derived expression entries
provided by generated catalog metadata. It rejects circular variable or
expression dependencies before constructing the theme graph. Current
`HathorVariable` declarations are leaves, so ordinary variable references do
not create cycles; the graph check protects the format boundary and future
derived declarations.

## Source sets and deterministic packaging

The Gradle plugin exposes one source directory per configured source set. The
default is `src/main/hathor`. Discovery is deterministic:

1. collect files with the `.hathor` extension below the source directory
2. normalize paths to `/` relative to that directory
3. sort by normalized logical path using ordinal ordering
4. parse and validate in that order
5. generate a source-set index containing each logical path, content hash, and
   format version

The index is a build output and a packaging input. The Android packaging step
copies every indexed file and the index to the application assets. Runtime
loading reads the index instead of scanning a directory, verifies that every
indexed file exists, and checks each content hash before parsing. An omitted or
changed packaged file is a critical `SourceSetMismatch` diagnostic.

The runtime loader accepts a `HathorSourceSet` created from that index and a
requested `ThemeId`. It does not depend on filesystem discovery order. Build
and runtime therefore resolve the same ordered logical source set.

Gradle and runtime use the same grammar, AST model, codec schemas, source-set
rules, reference resolution, precedence rules, and diagnostic codes. Gradle
does not load Compose or other native implementations; it validates the
platform-neutral schema and catalog metadata. Runtime performs those same
checks and additionally verifies the actual registry and native codec
implementations before decoding values.

## Module responsibilities

### `hathor-format`

This is a pure Kotlin/JVM module with dependencies on `hathor-core` and
`hathor-theme` only. It contains:

- the lexer and strict parser
- source-spanned AST types
- stable format diagnostics
- platform-neutral codec interfaces and schemas
- primitive codecs
- source-set index models
- semantic resolution into existing `ThemeDefinition` values

It has no Android, Jetpack Compose, or native UI dependency.

### `hathor-ksp`

The declaration annotations and catalog interfaces are published by the normal
`hathor-format` runtime API, so application and component modules can use them
without depending on processor execution. This module contains only the KSP
processor. It reads annotated Kotlin declarations and emits, in deterministic
declaration order:

- catalog metadata with declaration ID, kind, `TypeId`, `CodecId`, schema
  version, and the serialized platform-neutral `HathorCodecSchema`
- a typed registry fragment for the actual declarations
- a catalog fingerprint

The metadata, serialized codec schemas, and registry fragment are generated
from the same source declarations. KSP incremental regeneration removes stale
entries and updates the fingerprint when a declaration or codec metadata
changes.

### `hathor-format-gradle`

This Gradle plugin depends on `hathor-format` and Gradle APIs. It consumes
generated catalog metadata and codec schemas without loading native framework
classes. It registers source-set inputs, the validation task, the source-set
index task, and packaging verification.

### `hathor-compose`

This existing integration module depends on `hathor-format` and supplies the
actual Compose codecs. It exposes a typed builder such as:

```kotlin
fun composeHathorCodecs(): HathorCodecRegistry =
    HathorCodecRegistry.builder()
        .register(composeColorCodec())
        .register(composeShapeCodec())
        .register(composePaddingValuesCodec())
        .register(composeTextStyleCodec())
        .register(composeVerticalArrangementCodec())
        .register(composeHorizontalAlignmentCodec())
        .build()
```

The parser only sees `HathorAstValue` and a codec ID. Compose codecs perform
native object construction at runtime.

## Stable types and codec contracts

`TypeDescriptor` remains platform-independent. It carries a stable Hathor
`TypeId` and uses its runtime class only for local value checking. Native class
names are not exported into `.hathor` metadata or used as schema identities.

Each codec has:

```kotlin
interface HathorValueCodec<T : Any> {
    val id: CodecId
    val type: TypeDescriptor<T>
    val schema: HathorCodecSchema

    fun decode(value: HathorAstValue, location: SourceLocation): T
}
```

`HathorCodecSchema` is platform-neutral data containing the codec ID, schema
version, accepted AST shape, and constraints. The Gradle plugin validates this
schema from generated metadata. Runtime registration compares the implementation
codec's schema with the generated schema before loading.

The schema has one canonical source. The format module owns the immutable
schema declarations and the KSP catalog serializes those declarations. Runtime
codecs return the same canonical schema instance for their codec ID; they do
not maintain a second hand-written schema. A schema change updates the catalog
fingerprint and is compatible only when its declared version policy allows it.

`HathorCodecRegistry` uses typed `register(codec)` calls. It reports explicit
diagnostics for missing codecs, duplicate codec IDs, conflicting type IDs,
schema version incompatibility, and incompatible codec/type registrations.

### Current Compose value contracts

The current Compose schemas are data-only declarations and do not require the
Gradle process to load Compose classes. The runtime implementations live in
`hathor-compose`.

- `Color` accepts `#RRGGBB` with implicit opaque alpha or `#AARRGGBB` with
  explicit leading alpha. Three- and four-digit shorthand, named colors, and
  out-of-range values are rejected.
- `Shape` accepts `{"kind":"circle"}`, `{"kind":"rounded", "radius":"8dp"}`,
  `{"kind":"cut", "radius":"8dp"}`, or a rounded/cut object with the four
  logical corner fields `topStart`, `topEnd`, `bottomEnd`, and `bottomStart`.
  An aggregate `radius` cannot be combined with individual corners.
- `PaddingValues` accepts `all`, `horizontal`, `vertical`, or the individual
  logical sides `start`, `top`, `end`, and `bottom`. All dimensions use explicit
  `dp` strings. `all` conflicts with every other field; aggregate fields
  conflict with any individual side they would assign. Conflicts are errors,
  with no implicit precedence.
- `TextStyle` accepts the documented fields `color`, `fontSize`, `fontWeight`,
  `fontStyle`, `textDecoration`, `lineHeight`, and `letterSpacing`. Font sizes,
  line heights, and letter spacing use explicit `sp` strings. Font weights use
  stable names (`normal`, `medium`, `semiBold`, `bold`) or the integer range
  100 through 900. Omitted fields use `TextStyle.Default`; omitted fields do
  not merge with an inherited `TextStyle` because a property override remains
  one typed value.
- `Arrangement.Vertical` accepts the stable identifiers `top`, `center`,
  `bottom`, `spaceEvenly`, `spaceBetween`, and `spaceAround`.
- `Alignment.Horizontal` accepts `start`, `center`, and `end`. These are logical
  alignment values and retain Compose's layout-direction behavior; `left` and
  `right` are not accepted.

All dimensional fields require explicit units. `dp` values are interpreted as
Compose density-independent pixels and `sp` values as scaled pixels. The
format stores logical `start` and `end` padding/alignment, leaving RTL
resolution to Compose at layout time.

## Catalog and runtime consistency

Before runtime resolution, the loader compares generated catalog metadata with
the actual `HathorRegistry` and registered codecs:

- declaration IDs must match
- declaration kinds must match
- stable `TypeId` values must match
- `CodecId` values must match
- schema versions must be compatible
- codec schemas must match the generated schema metadata

The comparison produces all independent mismatches in one diagnostic report.
The loader returns no usable `ThemeDefinition` graph when a critical mismatch
exists. Build-time validation performs the corresponding checks using catalog
metadata and reports equivalent codes wherever native runtime context is not
required.

## Diagnostics and error handling

Diagnostics use stable codes and include severity, message, source file, line,
column, byte offset, and field path when the issue belongs to a source node.
Representative codes include:

- `SyntaxError`
- `DuplicateField`
- `UnknownField`
- `UnknownTheme`
- `DuplicateThemeId`
- `MissingThemeReference`
- `ThemeParentCycle`
- `ThemeCompositionCycle`
- `UnregisteredProperty`
- `UnregisteredVariable`
- `TypeMismatch`
- `MissingCodec`
- `ConflictingCodec`
- `CodecSchemaMismatch`
- `CatalogDeclarationMismatch`
- `SourceSetMismatch`
- `CircularExpressionDependency`

Validation parses every file and collects independent diagnostics. A file with
invalid syntax is excluded from semantic resolution after reporting its parse
issues, so other files can still contribute diagnostics. Critical graph,
reference, catalog, codec, and type errors prevent a usable result. Warnings
may accompany a successful result.

## Public loading boundary

The format module exposes a runtime loader that accepts a validated source set,
the actual registry, and a codec registry. It returns a resolved
`ThemeDefinition` for a requested ID or a diagnostic report. The existing
`HathorProvider`, `ThemeEvaluator`, `ThemeValidator`, and component APIs remain
the consumers of that definition.

The loader does not expose an untyped property map. String IDs exist only at
the external file and catalog boundary; resolved overrides, expressions, and
variables use the existing typed contracts.

## Testing

### Shared parser and resolver

- source locations for tokens, fields, and nested values
- malformed syntax, duplicate keys, unknown fields, and trailing input
- deterministic source-set ordering across files
- normal inheritance and shared ancestors
- ordered layers, repeated property overrides, and final local overrides
- parent, composition, and mixed cycles
- unknown IDs, duplicate IDs, missing references, and duplicate overrides
- primitive and codec schema validation
- equivalent invalid input produces equivalent build/runtime diagnostic codes

### Expression dependencies

- unrelated variable changes do not reevaluate unaffected properties
- referenced variable changes reevaluate dependent properties
- nested conditional dependency unions
- multiple properties sharing one variable dependency
- circular variable and expression dependency rejection

### KSP and Gradle

- deterministic catalog contents and fingerprints
- incremental catalog regeneration after declaration changes
- stale catalog detection after removal or rename
- codec schema compatibility changes invalidate the catalog
- incremental Gradle validation reruns when a source file, catalog, schema, or
  source-set index changes
- invalid files fail the build with source locations
- packaging verification detects omitted or modified indexed files

### Compose integration

- all current Compose codecs decode documented values
- runtime catalog and registry consistency checks
- loading a packaged source set through `HathorProvider`
- composed theme precedence and variable expressions rendered by typed
  components
- missing or incompatible Compose codec diagnostics

## Compatibility and limits

Existing Kotlin-authored themes continue to work unchanged. Parsed themes are
ordinary `ThemeDefinition` values and use the same evaluator precedence and
dependency filtering as Kotlin-authored themes.

This milestone does not add file watching, hot reload, imports, animations,
responsive rules, or declarations of new components, properties, or variables
inside `.hathor` files.
