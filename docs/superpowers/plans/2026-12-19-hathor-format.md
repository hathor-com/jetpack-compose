# `.hathor` Theme Format Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a deterministic, typed `.hathor` theme loading pipeline that validates source files during Gradle builds and resolves packaged files at runtime into the existing Hathor theme graph.

**Architecture:** `hathor-format` owns the platform-neutral AST, parser, source-set index, codec contracts, canonical schemas, diagnostics, and resolver. `hathor-ksp` generates declaration metadata and typed registry fragments; `hathor-format-gradle` validates indexed files without loading native classes; `hathor-compose` registers the current Compose codecs and uses the resolved `ThemeDefinition` through the existing provider and evaluator.

**Tech Stack:** Kotlin 2.2.10, KSP `2.2.10-2.0.2`, Gradle Kotlin DSL, JUnit 4, Gradle TestKit, Kotlin coroutines and Flow, Jetpack Compose, Android instrumentation tests.

**Spec:** `docs/superpowers/specs/2026-12-19-hathor-format-design.md`

## Global Constraints

- `hathor-format` has no Android, Jetpack Compose, or native UI dependency.
- `.hathor` files contain themes and overrides only; they do not declare components, properties, or variables.
- Gradle and runtime share the same grammar, AST model, codec schemas, source-set rules, reference resolution, precedence rules, and diagnostic codes.
- Runtime packaged loading uses the generated source-set index and verifies every indexed file and content hash.
- Resolution precedence is `parent < layer 1 < layer 2 < ... < final layer < current theme overrides`.
- Parent-only cycles use `ThemeParentCycle`; any cycle path containing a composition edge uses `ThemeCompositionCycle`.
- Duplicate JSON keys use `DuplicateField`; duplicate properties in one semantic `ThemeDefinition` use `DuplicateOverride`; repeated properties across layers and parent-child overrides are valid.
- Critical semantic, catalog, codec, type, reference, cycle, or source-set errors produce no usable `ThemeDefinition` graph.
- Stable `TypeId` and `CodecId` values are used in metadata; native class names are never schema identities.
- Codec schemas have one canonical declaration and are serialized into KSP metadata; runtime codecs return the canonical schema for their IDs.
- Independent KSP fragments are aggregated by explicit module ID and declaration ID order; duplicate declaration IDs fail aggregation and the combined catalog has one deterministic fingerprint.
- Source files are decoded as strict UTF-8. Source offsets are UTF-8 byte offsets; lines and columns are one-based, columns count Unicode scalar values, and CRLF is one line break.
- KSP, catalog aggregation, validation, source indexing, and Android packaging are connected by explicit variant-aware Gradle task dependencies.
- Expressions are a closed, deterministic AST vocabulary with strict declared types and existing Hathor observable dependency updates; they never execute arbitrary code.
- No file watching, hot reload, imports, animations, responsive rules, or new declarations inside `.hathor` are included.

## Review Focus

- Duplicate keys versus repeated layer overrides: parser and resolver tests must keep `DuplicateField`, `DuplicateOverride`, and last-layer-wins behavior distinct.
- Packaged source omission or ordering changes: source-index and Android asset tests must fail with `SourceSetMismatch` and remain independent of filesystem order.
- Shared ancestors and mixed cycles: graph tests must avoid false cycles for reused ancestors and classify every mixed cycle as `ThemeCompositionCycle`.
- Codec/catalog drift: tests must reject missing, conflicting, stale, incompatible, or schema-mismatched registrations before producing a theme.
- Nested dependency behavior: Flow tests must cover unrelated changes, referenced changes, nested conditionals, shared dependencies, and circular dependency rejection.
- Kotlin and `.hathor` compatibility: equivalent themes must produce the same effective values and dependency invalidation behavior through the existing evaluator.

---

### Task 1: Add stable type identities and the platform-neutral format module

**Files:**
- Modify: `settings.gradle.kts`
- Modify: `build.gradle.kts`
- Modify: `gradle/libs.versions.toml`
- Modify: `hathor-core/src/main/kotlin/com/mohamed/dev/hathor/core/TypeDescriptor.kt`
- Create: `hathor-format/build.gradle.kts`
- Create: `hathor-format/src/main/kotlin/com/mohamed/dev/hathor/format/SourceLocation.kt`
- Create: `hathor-format/src/main/kotlin/com/mohamed/dev/hathor/format/HathorAst.kt`
- Create: `hathor-format/src/main/kotlin/com/mohamed/dev/hathor/format/CodecSchema.kt`
- Create: `hathor-format/src/main/kotlin/com/mohamed/dev/hathor/format/CanonicalCodecSchemas.kt`
- Create: `hathor-format/src/main/kotlin/com/mohamed/dev/hathor/format/CodecRegistry.kt`
- Create: `hathor-format/src/main/kotlin/com/mohamed/dev/hathor/format/Diagnostics.kt`
- Create: `hathor-core/src/test/kotlin/com/mohamed/dev/hathor/core/TypeDescriptorTest.kt`
- Create: `hathor-format/src/test/kotlin/com/mohamed/dev/hathor/format/CodecSchemaTest.kt`

**Interfaces:**
- `TypeId` is a nonblank value class in `hathor-core`.
- `TypeDescriptor<T>` exposes `val id: TypeId` while retaining `isValid`, `requireValue`, and the existing `TypeDescriptor.of(...)` call shape. Add `of(type, id, name)` for explicit stable IDs; the source-compatible two-argument overload derives its ID from the supplied stable name.
- `CodecId` is a nonblank value class in `hathor-format`.
- `HathorCodecSchema` contains `CodecId`, integer schema version, accepted AST shape metadata, and constraints as immutable typed values.
- `HathorValueCodec<T : Any>` exposes `id`, `type`, `schema`, and `decode(value: HathorAstValue, location: SourceLocation): T`.
- `HathorCodecRegistry.builder().register(codec).build()` rejects duplicate IDs and conflicting type/schema registrations with stable diagnostics.
- `CanonicalCodecSchemas` is the only schema definition source. It exposes primitive schemas and the current Compose schema descriptors as platform-neutral data keyed by `CodecId`; runtime codecs and the KSP processor both resolve schemas through it.
- `CanonicalCodecSchemas` is also the boundary between validation and construction: `hathor-format` validates AST shape, units, fields, and constraints from the schema, while integration codecs only construct native values after shared validation succeeds. A canonical schema version or constraint change is included in the catalog fingerprint and invalidates dependent Gradle tasks.

- [ ] **Step 1: Write failing identity and codec contract tests**

  Test explicit stable IDs, invalid blank IDs, preservation of existing `TypeDescriptor.of(type, name)` calls, duplicate codec IDs, conflicting `TypeId` registrations, and schema version mismatch diagnostics.

- [ ] **Step 2: Run the focused tests and verify they fail**

  Run `./gradlew.bat :hathor-core:test --tests "com.mohamed.dev.hathor.core.TypeDescriptorTest" :hathor-format:test --tests "com.mohamed.dev.hathor.format.CodecSchemaTest"`.
  Expected: compilation failure because the format module and stable identity APIs do not exist.

- [ ] **Step 3: Implement the module and contracts**

  Add `hathor-format` as a JVM module with only `hathor-core` and `hathor-theme` dependencies. Add KSP plugin version `2.2.10-2.0.2` to the version catalog for later tasks, but do not apply it to application modules yet. Keep native runtime classes private to their integrations. Define the source-spanned AST value types here so codec contracts compile before the parser implementation is added.

- [ ] **Step 4: Run focused tests and verify they pass**

  Run the same focused command. Expected: PASS.

- [ ] **Step 5: Commit**

  ```bash
  git add settings.gradle.kts build.gradle.kts gradle/libs.versions.toml hathor-core hathor-format
  git commit -m "feat: add hathor format contracts"
  ```

### Task 2: Implement source-spanned AST parsing and deterministic source sets

**Files:**
- Create: `hathor-format/src/main/kotlin/com/mohamed/dev/hathor/format/HathorParser.kt`
- Create: `hathor-format/src/main/kotlin/com/mohamed/dev/hathor/format/HathorSourceSet.kt`
- Modify: `hathor-format/src/main/kotlin/com/mohamed/dev/hathor/format/Diagnostics.kt`
- Create: `hathor-format/src/test/kotlin/com/mohamed/dev/hathor/format/HathorParserTest.kt`
- Create: `hathor-format/src/test/kotlin/com/mohamed/dev/hathor/format/HathorSourceSetTest.kt`

**Interfaces:**
- `data class SourceLocation(val sourceName: String, val offset: Int, val line: Int, val column: Int)`.
- `sealed interface HathorAstValue` with source-spanned object, array, string, number, boolean, and null nodes; object fields retain order and individual field locations.
- `data class HathorSourceFile(val logicalPath: String, val content: String)`.
- `class HathorParser { fun parse(source: HathorSourceFile): HathorParseResult }`.
- `data class HathorSourceSetIndex(val formatVersion: Int, val entries: List<HathorSourceIndexEntry>, val fingerprint: String)`.
- `data class HathorSourceSet(val index: HathorSourceSetIndex, val files: List<HathorSourceFile>)` and `HathorSourceSet.discover(root: Path)` normalize `/`, sort ordinally, hash contents, and return an immutable source set.

- [ ] **Step 1: Write parser and source-set RED tests**

  Add tests for valid objects, nested field spans, duplicate keys producing `DuplicateField`, unknown fields, trailing input, malformed strings/numbers, and deterministic ordering for files created in reverse order. Assert the fingerprint changes when content changes.

- [ ] **Step 2: Run format parser tests and verify they fail**

  Run `./gradlew.bat :hathor-format:test --tests "com.mohamed.dev.hathor.format.HathorParserTest" --tests "com.mohamed.dev.hathor.format.HathorSourceSetTest"`.
  Expected: compilation failure because parser and source-set APIs are absent.

- [ ] **Step 3: Implement the strict parser and source-set index**

  Use a small hand-written lexer/parser so duplicate fields and exact source spans are preserved without a JSON dependency. Decode input as strict UTF-8, track UTF-8 byte offsets directly, report one-based Unicode-scalar columns, treat CRLF as one newline, and reject invalid UTF-8, comments, trailing commas, duplicate object fields, and trailing tokens. Make source-set discovery independent of filesystem enumeration order.

- [ ] **Step 4: Run tests and verify they pass**

  Run the same focused command. Expected: PASS.

- [ ] **Step 5: Commit**

  ```bash
  git add hathor-format/src/main
  git commit -m "feat: parse hathor source sets deterministically"
  ```

### Task 3: Extend the existing theme graph for parsed parent and layer combinations

**Files:**
- Modify: `hathor-theme/src/main/kotlin/com/mohamed/dev/hathor/theme/ThemeDefinition.kt`
- Modify: `hathor-theme/src/main/kotlin/com/mohamed/dev/hathor/theme/ThemeValidator.kt`
- Modify: `hathor-core/src/main/kotlin/com/mohamed/dev/hathor/core/HathorRegistry.kt`
- Modify: current component and app `TypeDescriptor.of(...)` declarations to assign explicit stable `TypeId` values.
- Create: `hathor-theme/src/test/kotlin/com/mohamed/dev/hathor/theme/ThemeWithLayersTest.kt`
- Modify: `hathor-theme/src/test/kotlin/com/mohamed/dev/hathor/theme/ThemeCompositionTest.kt`

**Interfaces:**
- Preserve the current `ThemeDefinition` constructor, `theme(...)` DSL, `composeThemes(...)`, `ThemeValidator.validate(...)`, and `ThemeValidator.requireValid(...)` behavior.
- Add `themeWithLayers(id, name, parent, layers, block): ThemeDefinition` for a normal definition that combines parent, ordered layers, and local overrides.
- Keep `composeThemes(id, name, vararg layers)` as the convenience definition with no parent or local overrides.
- Make `RegistryBuilder` usable by generated registry fragments while preserving `hathorRegistry { ... }` source compatibility.
- Add registry boundary lookups for property, variable, and component IDs and stable declaration metadata needed by the format resolver.

- [ ] **Step 1: Write failing graph and registry tests**

  Test `themeWithLayers` precedence as `parent < layer 1 < layer 2 < local`, parent inheritance inside each layer, shared ancestors visited without false cycles, parent-only and mixed cycle codes, and registry lookups returning the original typed declarations.

- [ ] **Step 2: Run focused theme/core tests and verify they fail**

  Run `./gradlew.bat :hathor-core:test :hathor-theme:test --tests "com.mohamed.dev.hathor.theme.ThemeWithLayersTest" --tests "com.mohamed.dev.hathor.theme.ThemeCompositionTest"`.
  Expected: compilation or assertion failures because combined definitions and registry lookups do not exist.

- [ ] **Step 3: Implement the compatible graph and registry extensions**

  Add the new factory without changing the existing four-argument constructor or DSL calls. Keep validation identity-based with an active path and completed set. Report `ThemeCompositionCycle` when the closed path includes any layer edge.

- [ ] **Step 4: Run focused tests and verify they pass**

  Run the same command. Expected: PASS.

- [ ] **Step 5: Commit**

  ```bash
  git add hathor-core hathor-theme hathor-components app/src/main
  git commit -m "feat: support parsed parent and layer graphs"
  ```

### Task 4: Resolve parsed documents into typed theme definitions

**Files:**
- Create: `hathor-format/src/main/kotlin/com/mohamed/dev/hathor/format/HathorDocument.kt`
- Create: `hathor-format/src/main/kotlin/com/mohamed/dev/hathor/format/HathorThemeLoader.kt`
- Create: `hathor-format/src/main/kotlin/com/mohamed/dev/hathor/format/ExpressionDecoder.kt`
- Modify: `hathor-format/src/main/kotlin/com/mohamed/dev/hathor/format/Diagnostics.kt`
- Create: `hathor-format/src/test/kotlin/com/mohamed/dev/hathor/format/HathorThemeLoaderTest.kt`
- Create: `hathor-format/src/test/kotlin/com/mohamed/dev/hathor/format/ExpressionDecoderTest.kt`
- Create: `hathor-format/src/test/kotlin/com/mohamed/dev/hathor/format/KotlinHathorCompatibilityTest.kt`

**Interfaces:**
- `data class HathorDeclarationMetadata(val id: String, val kind: DeclarationKind, val typeId: TypeId, val codecId: CodecId?, val schemaVersion: Int)`.
- `interface HathorCatalogFragment { val metadata: List<HathorDeclarationMetadata>; fun registerInto(builder: RegistryBuilder) }`.
- `sealed interface HathorLoadResult { data class Success(val theme: ThemeDefinition, val warnings: List<HathorDiagnostic>); data class Failure(val diagnostics: List<HathorDiagnostic>) }`.
- `class HathorThemeLoader(registry: HathorRegistry, codecs: HathorCodecRegistry, catalog: HathorCatalog)` with `fun load(sourceSet: HathorSourceSet, themeId: ThemeId): HathorLoadResult`.

- [ ] **Step 1: Write failing resolver tests**

  Cover normal parent-child resolution, multiple layers, combined parent/layers/local overrides, cross-file references, last-layer-wins, defaults, unknown IDs, duplicate IDs, missing references, duplicate semantic overrides, parent and composition cycles, and no-success-result behavior after critical errors.

- [ ] **Step 2: Write failing expression dependency tests**

  Cover unrelated variable changes, referenced variable changes, nested conditionals, multiple properties sharing a variable, deterministic repeated evaluation, strict branch and variable type mismatches, rejection of unknown expression fields or executable content, and a synthetic circular derived-variable/expression catalog that must return `CircularExpressionDependency` without recursion overflow. Assert that resolved expressions retain the existing `ThemeExpression` dependency set so the current `ThemeEvaluator`/Flow update path invalidates exactly dependent properties.

- [ ] **Step 3: Write the Kotlin compatibility tests**

  Build equivalent Kotlin-authored and `.hathor`-authored themes against the same registry, evaluate both through the existing `ThemeEvaluator`, and compare effective values for constants, parent/layer precedence, and variable expressions. Change unrelated and referenced variables through the existing observable update mechanism and assert identical invalidation behavior.

- [ ] **Step 4: Run focused resolver tests and verify they fail**

  Run `./gradlew.bat :hathor-format:test --tests "com.mohamed.dev.hathor.format.HathorThemeLoaderTest" --tests "com.mohamed.dev.hathor.format.ExpressionDecoderTest" --tests "com.mohamed.dev.hathor.format.KotlinHathorCompatibilityTest"`.
  Expected: compilation failure because the document resolver is absent.

- [ ] **Step 5: Implement parse, catalog, registry, codec, and expression validation**

  Parse all files first and retain independent diagnostics. Build the theme ID table, then resolve references with memoization and an active identity path. Decode constants through the selected typed codec, build only `constant`, `reference`, and `choose` expressions, and call `themeWithLayers` so the existing evaluator receives the same graph semantics. Validate catalog entries against the registry and `CanonicalCodecSchemas` before decoding; return `Failure` whenever any critical diagnostic remains. Keep evaluation deterministic and side-effect free, reject executable or unknown expression forms, and preserve dependency sets for the existing evaluator and Flow-based update mechanism.

- [ ] **Step 6: Run focused tests and verify they pass**

  Run the same command. Expected: PASS, including Kotlin/`.hathor` effective-value and dependency-equivalence tests.

- [ ] **Step 7: Commit**

  ```bash
  git add hathor-format/src/main
  git commit -m "feat: resolve hathor documents into typed themes"
  ```

### Task 5: Add KSP annotations, catalogs, and generated registry fragments

**Files:**
- Create: `hathor-ksp/build.gradle.kts`
- Create: `hathor-format/src/main/kotlin/com/mohamed/dev/hathor/format/HathorDeclarationAnnotations.kt`
- Create: `hathor-format/src/main/kotlin/com/mohamed/dev/hathor/format/HathorCatalog.kt`
- Create: `hathor-ksp/src/main/kotlin/com/mohamed/dev/hathor/ksp/HathorCatalogProcessor.kt`
- Create: `hathor-ksp/src/main/resources/META-INF/services/com.google.devtools.ksp.processing.SymbolProcessorProvider`
- Create: `hathor-ksp/src/test/kotlin/com/mohamed/dev/hathor/ksp/HathorCatalogProcessorTest.kt`
- Create: `hathor-format/src/test/kotlin/com/mohamed/dev/hathor/format/HathorCatalogAggregationTest.kt`
- Create: `hathor-ksp/src/test/resources/fixtures/...` source fixtures
- Modify: `hathor-components/build.gradle.kts`
- Modify: `app/build.gradle.kts`
- Annotate the current component, property, and app variable declarations.

**Interfaces:**
- Runtime annotations are published by `hathor-format`; application/component modules do not depend on the KSP processor to compile their declarations.
- Publish `@HathorComponent`, `@HathorProperty`, and `@HathorVariable` from `hathor-format`; each carries the declaration ID, stable `TypeId`, and `CodecId` where applicable. The processor emits deterministic metadata, serialized schemas resolved from `CanonicalCodecSchemas`, a fingerprint, a logical `moduleId`, and a `HathorCatalogFragment` whose `registerInto(builder)` references the annotated declarations. It also emits a metadata resource consumed by the application aggregator.
- `HathorCatalogFragment` exposes `moduleId`, sorted declaration metadata, and `registerInto(builder)`. `HathorCatalogAggregator.aggregate(fragments)` sorts fragments by `moduleId`, then entries by declaration ID, rejects duplicate declaration IDs, and fingerprints the canonical combined serialization.
- The application automatically aggregates the component and application fragments from generated metadata resources on its resolved runtime classpath; no declaration list is maintained by hand.
- Catalog generation reads the existing declaration IDs and stable `TypeId`/`CodecId` metadata and emits a mismatch diagnostic when source metadata and declaration initialization disagree.

- [ ] **Step 1: Write failing KSP fixture tests**

  Compile a fixture with a property, variable, and component annotation. Assert generated metadata order, IDs, type IDs, codec IDs, serialized schema versions, registry fragment calls, and fingerprint. Add a fixture that removes a declaration and assert stale output is removed. Add aggregation tests with fragments supplied in different orders, duplicate declaration IDs, and schema changes; assert identical combined output/fingerprint for equivalent inputs and explicit diagnostics for conflicts.

- [ ] **Step 2: Run KSP tests and verify they fail**

  Run `./gradlew.bat :hathor-ksp:test --tests "com.mohamed.dev.hathor.ksp.HathorCatalogProcessorTest"`.
  Expected: compilation failure because the processor and generated fixture output do not exist.

- [ ] **Step 3: Implement the processor and apply it to component/app modules**

  Use KSP `2.2.10-2.0.2`, emit files in stable sorted order, resolve every annotation's codec ID through `CanonicalCodecSchemas`, and make generated registry fragments depend only on public Hathor declarations. Do not load Compose implementations during catalog generation. Fail processing with a catalog diagnostic when an annotation names an unknown codec or its declared type/schema does not match the canonical schema.

- [ ] **Step 4: Run KSP tests and verify they pass**

  Run the same command. Expected: PASS.

- [ ] **Step 5: Commit**

  ```bash
  git add settings.gradle.kts gradle/libs.versions.toml hathor-format hathor-ksp hathor-components app/build.gradle.kts app/src/main
  git commit -m "feat: generate hathor declaration catalogs"
  ```

### Task 6: Implement the current Compose codec set

**Files:**
- Create: `hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/format/ComposeHathorCodecs.kt`
- Create: `hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/format/ColorCodec.kt`
- Create: `hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/format/ShapeCodec.kt`
- Create: `hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/format/PaddingValuesCodec.kt`
- Create: `hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/format/TextStyleCodec.kt`
- Create: `hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/format/ArrangementCodec.kt`
- Create: `hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/format/AlignmentCodec.kt`
- Create: `hathor-compose/src/test/kotlin/com/mohamed/dev/hathor/compose/format/ComposeCodecTest.kt`
- Modify: `hathor-components/src/main/java/com/mohamed/dev/hathor/components/*.kt` for explicit stable type IDs and codec metadata.

**Interfaces:**
- `fun composeHathorCodecs(): HathorCodecRegistry` registers the six current Compose codecs.
- `Color` accepts `#RRGGBB` and `#AARRGGBB` only.
- Shape, padding, text style, arrangement, and alignment follow the exact schemas in the spec, including explicit `dp`/`sp`, aggregate/side conflict rejection, omitted `TextStyle.Default` fields, and logical RTL identifiers.

- [ ] **Step 1: Write failing codec tests**

  Test every accepted form and rejection rule from the spec, alpha defaults, dimension units, shape aggregate/side conflicts, padding conflicts, text style defaults, stable arrangement/alignment IDs, and RTL logical values.

- [ ] **Step 2: Run codec tests and verify they fail**

  Run `./gradlew.bat :hathor-compose:test --tests "com.mohamed.dev.hathor.compose.format.ComposeCodecTest"`.
  Expected: compilation failure because the codec implementations are absent.

- [ ] **Step 3: Implement codecs using canonical schemas**

  Keep schema definitions in `hathor-format`; each Compose codec returns `CanonicalCodecSchemas.require(id)` and performs only native object construction in `hathor-compose`. The Compose module owns decoding to native values, while the shared module owns the literal shape and constraint metadata.

- [ ] **Step 4: Run codec tests and verify they pass**

  Run the same command. Expected: PASS.

- [ ] **Step 5: Commit**

  ```bash
  git add hathor-compose hathor-components
  git commit -m "feat: add compose hathor codecs"
  ```

### Task 7: Add Gradle validation, source indexing, and packaging verification

**Files:**
- Create: `hathor-format-gradle/build.gradle.kts`
- Create: `hathor-format-gradle/src/main/kotlin/com/mohamed/dev/hathor/format/gradle/HathorFormatPlugin.kt`
- Create: `hathor-format-gradle/src/main/kotlin/com/mohamed/dev/hathor/format/gradle/HathorFormatExtension.kt`
- Create: `hathor-format-gradle/src/main/kotlin/com/mohamed/dev/hathor/format/gradle/HathorFormatTasks.kt`
- Create: `hathor-format-gradle/src/test/kotlin/com/mohamed/dev/hathor/format/gradle/HathorFormatPluginTest.kt`
- Create: `hathor-format-gradle/src/test/resources/fixtures/...`
- Modify: `settings.gradle.kts`
- Modify: `app/build.gradle.kts`
- Create: `app/src/main/hathor/base.hathor`
- Create: `app/src/main/hathor/demo.hathor`

**Interfaces:**
- Gradle extension `hathorFormat { sourceDirectory.set(layout.projectDirectory.dir("src/main/hathor")) }`.
- Variant-aware task `aggregateHathorCatalog<Variant>` consumes KSP metadata resources from the application and all required component dependencies, writes one combined catalog and fingerprint, and fails on duplicate IDs or schema conflicts.
- Variant-aware task `validateHathorThemes<Variant>` consumes the aggregated catalog and sorted `.hathor` files, reports all diagnostics, and fails on critical errors.
- Variant-aware task `generateHathorSourceIndex<Variant>` emits the deterministic index and fingerprint.
- Variant-aware task `verifyHathorPackaging<Variant>` checks that every indexed file is included in the configured asset output.
- `aggregateHathorCatalog<Variant>` explicitly depends on all relevant KSP generation tasks; validation and source indexing explicitly depend on aggregation; packaging explicitly depends on validation, source indexing, and the Android variant's asset merge task. Registration uses the Android Components variant API and `TaskProvider` wiring rather than implicit task ordering.

- [ ] **Step 1: Write failing Gradle TestKit tests**

  Test valid source sets, malformed files, cross-file references, missing catalog entries, deterministic index output, incremental reruns after one file changes, stale catalog detection, schema compatibility changes, and omitted packaged files.

- [ ] **Step 2: Run plugin tests and verify they fail**

  Run `./gradlew.bat :hathor-format-gradle:test --tests "com.mohamed.dev.hathor.format.gradle.HathorFormatPluginTest"`.
  Expected: compilation failure because the plugin and tasks are absent.

- [ ] **Step 3: Implement the plugin and wire app packaging**

  Make all file, catalog, schema, and index inputs explicit Gradle inputs. Wire KSP generation to catalog aggregation, aggregation to validation and source indexing, and those outputs to variant asset packaging with explicit `dependsOn`/`builtBy` relationships. Write the index and generated assets in deterministic order. Use the shared `hathor-format` parser and schema validator; never load Compose classes in the plugin process.

- [ ] **Step 4: Run plugin tests and verify they pass**

  Run the same command. Expected: PASS.

- [ ] **Step 5: Commit**

  ```bash
  git add settings.gradle.kts hathor-format-gradle app/build.gradle.kts app/src/main/hathor
  git commit -m "feat: validate and index hathor source sets"
  ```

### Task 8: Load packaged themes through Compose and verify end to end

**Files:**
- Modify: `hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/HathorProvider.kt`
- Create: `hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/format/HathorAssetSourceSet.kt`
- Modify: `app/src/main/java/com/mohamed/dev/ui/hathor/MainActivity.kt`
- Create: `app/src/androidTest/java/com/mohamed/dev/ui/hathor/HathorFileThemeTest.kt`
- Modify: `docs/architecture.md`

**Interfaces:**
- `HathorAssetSourceSet.fromAssets(assetManager, indexPath): HathorSourceSet` verifies indexed files and hashes.
- App startup loads the generated catalog fragments, `composeHathorCodecs()`, and the packaged source set through `HathorThemeLoader` before calling `HathorProvider`.
- Existing Kotlin-authored `HathorProvider(theme = ..., registry = ...)` usage remains valid.

- [ ] **Step 1: Write the failing Android integration tests**

  Add tests for packaged file loading, composed layer precedence, parent plus layers plus local override, variable expressions, missing packaged file diagnostics, and catalog/registry mismatch diagnostics. Assert the rendered typed component output.

- [ ] **Step 2: Run the focused instrumentation compilation and verify it fails**

  Run `./gradlew.bat :app:compileDebugAndroidTestKotlin`.
  Expected: failure because asset source-set loading and `.hathor` integration are absent.

- [ ] **Step 3: Implement asset loading and app integration**

  Read only the generated index, verify every asset, resolve the requested `ThemeId`, and pass the resulting `ThemeDefinition` to the existing provider/evaluator path. Keep runtime diagnostics available to the caller before provider installation.

- [ ] **Step 4: Run connected tests and verify they pass**

  Run `./gradlew.bat :app:connectedDebugAndroidTest` on Pixel API 36. Expected: all existing tests plus the file-theme tests pass with zero failures.

- [ ] **Step 5: Update architecture documentation and commit**

  Document the new format module, deterministic source-set pipeline, generated catalogs, Compose codecs, and runtime loading boundary. Then commit:

  ```bash
  git add hathor-compose app/src/main app/src/androidTest docs/architecture.md
  git commit -m "feat: load packaged hathor themes in Compose"
  ```

### Task 9: Run complete verification and inspect the final result

**Files:**
- Verify all files changed by Tasks 1 through 8.

- [ ] **Step 1: Run all JVM tests and the debug build**

  Run `./gradlew.bat test :app:assembleDebug`.
  Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 2: Run the complete connected instrumentation suite**

  Run `./gradlew.bat :app:connectedDebugAndroidTest`.
  Expected: zero failures and zero errors in the connected report.

- [ ] **Step 3: Check whitespace, generated catalog determinism, and status**

  Run `git diff --check`, regenerate the catalog twice and compare output, and inspect `git status --short`.
  Expected: no whitespace errors, identical generated output, and only intentional source, test, documentation, and plan changes.

- [ ] **Step 4: Commit any required final correction**

  If verification finds a required correction, commit it with a focused message; otherwise leave the task commits intact.
