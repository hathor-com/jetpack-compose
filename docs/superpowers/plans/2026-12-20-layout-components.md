# Layout Components Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add themed `HathorRow`, `HathorBox`, and `HathorSpacer` adapters with typed Kotlin and packaged `.hathor` style support.

**Architecture:** Add strict Compose codecs and canonical schemas for the new layout values, then add typed component descriptors and adapters in `hathor-components`. KSP continues to generate catalogs from annotations; an app asset test verifies the generated catalog and `.hathor` loader resolve the new properties.

**Tech Stack:** Kotlin 2.2.10, Jetpack Compose, Android Gradle Plugin, KSP, Hathor format codecs, JUnit 4, Compose UI instrumentation tests, Gradle Kotlin DSL.

**Spec:** `docs/superpowers/specs/2026-12-20-layout-components-design.md`

## Global Constraints

- Keep existing `HathorColumn` APIs and behavior unchanged.
- Add adapters in `hathor-components`, Compose codecs in `hathor-compose`, and canonical schemas in `hathor-format`; do not change `hathor-core` or `hathor-engine`.
- Row properties are `components.row.horizontalArrangement` and `components.row.verticalAlignment`, defaulting to `Arrangement.Start` and `Alignment.Top`.
- Box property is `components.box.contentAlignment`, defaulting to `Alignment.TopStart`.
- Spacer properties are `components.spacer.width` and `components.spacer.height`, defaulting to `0.dp`; reject negative, unspecified, NaN, and infinite Kotlin dimensions.
- Codec IDs are `compose.arrangement.horizontal`, `compose.alignment.vertical`, `compose.alignment.box`, and `compose.dp`.
- Accept only the values listed in the spec; serialized dp values must be finite and nonnegative.
- Caller modifiers remain supported, including `RowScope.weight`; weight is not a theme property.
- Layout properties update immediately and receive no built-in animation policies.

## Review Focus

- Wrong AST shapes and unknown arrangement/alignment names must return `TypeMismatch`, covered by Task 1 codec tests.
- Wrong dp units and negative or non-finite serialized dimensions must return `TypeMismatch`, covered by Task 1 dimension tests.
- Missing theme values must resolve to the Compose defaults, covered by Task 2 default-style test.
- A caller's sizing and weight modifiers must remain effective with themed Spacer dimensions, covered by Task 2 layout tests.
- KSP catalogs and packaged `.hathor` themes must include and resolve every new component property, covered by Task 3 integration test.

---

### Task 1: Add strict layout value codecs

**Files:**
- Modify: `hathor-format/src/main/kotlin/com/mohamed/dev/hathor/format/CanonicalCodecSchemas.kt`
- Modify: `hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/format/ComposeCodecIds.kt`
- Modify: `hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/format/ComposeCodecs.kt`
- Modify: `hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/format/ComposeHathorCodecs.kt`
- Modify: `docs/superpowers/specs/2026-12-20-layout-components-design.md`
- Test: `hathor-compose/src/test/kotlin/com/mohamed/dev/hathor/compose/format/ComposeCodecTest.kt`

**Interfaces:**
- Adds `ComposeCodecIds.HorizontalArrangement`, `VerticalAlignment`, `BoxAlignment`, and `Dp` with IDs `compose.arrangement.horizontal`, `compose.alignment.vertical`, `compose.alignment.box`, and `compose.dp`.
- Adds registered codecs for `Arrangement.Horizontal`, `Alignment.Vertical`, `Alignment`, and `Dp`, using matching `TypeId` values and canonical schemas.
- Horizontal arrangements accept `start`, `center`, `end`, `spaceEvenly`, `spaceBetween`, and `spaceAround`.
- Vertical alignments accept `top`, `center`, and `bottom`. Box alignments accept `topStart`, `topCenter`, `topEnd`, `centerStart`, `center`, `centerEnd`, `bottomStart`, `bottomCenter`, and `bottomEnd`.
- The dp codec accepts strings ending in `dp` whose numeric value is finite and nonnegative.

- [ ] **Step 1: Write the failing codec tests**

  In `ComposeCodecTest.kt`, add tests that decode every supported horizontal arrangement and both alignment value sets to its exact Compose singleton. Add a dp test for `0dp` and `12.5dp`. Add rejection assertions for non-string AST values, unknown names, wrong dp units, negative dp, `NaNdp`, and `Infinitydp`; assert the diagnostic code is `TypeMismatch`.

- [ ] **Step 2: Run the focused codec tests and verify they fail**

  Run: `./gradlew.bat :hathor-compose:testDebugUnitTest --tests com.mohamed.dev.hathor.compose.format.ComposeCodecTest`

  Expected: compilation fails because the new codec IDs and registrations do not exist.

- [ ] **Step 3: Add canonical schemas and register the codecs**

  In `CanonicalCodecSchemas.kt`, add string schemas with exact `values` constraints for the three enum-like values and a string schema with `units=dp` for `compose.dp`; include all four in `allSchemas`. In `ComposeCodecs.kt`, add strict decoders that use the existing `stringValue` and `fail` helpers. Implement the dp codec with `TypeDescriptor.of(Dp::class, TypeId("compose.dp"), "Dp")` and the existing finite, nonnegative dimension validation. Register all four codecs in `composeHathorCodecs()`. Correct the spec's registration reference to this existing factory.

- [ ] **Step 4: Run format and Compose codec tests**

  Run: `./gradlew.bat :hathor-format:test`, then `./gradlew.bat :hathor-compose:testDebugUnitTest --tests com.mohamed.dev.hathor.compose.format.ComposeCodecTest`

  Expected: both tasks succeed and all new codec assertions pass.

- [ ] **Step 5: Commit**

  ```bash
  git add hathor-format/src/main/kotlin/com/mohamed/dev/hathor/format/CanonicalCodecSchemas.kt hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/format/ComposeCodecIds.kt hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/format/ComposeCodecs.kt hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/format/ComposeHathorCodecs.kt hathor-compose/src/test/kotlin/com/mohamed/dev/hathor/compose/format/ComposeCodecTest.kt docs/superpowers/specs/2026-12-20-layout-components-design.md docs/superpowers/plans/2026-12-20-layout-components.md
  git commit -m "feat: add layout value codecs"
  ```

### Task 2: Add Row, Box, and Spacer adapters

**Files:**
- Create: `hathor-components/src/main/java/com/mohamed/dev/hathor/components/Row.kt`
- Create: `hathor-components/src/main/java/com/mohamed/dev/hathor/components/Box.kt`
- Create: `hathor-components/src/main/java/com/mohamed/dev/hathor/components/Spacer.kt`
- Modify: `hathor-components/src/main/java/com/mohamed/dev/hathor/components/Button.kt`
- Test: `app/src/androidTest/java/com/mohamed/dev/ui/hathor/HathorLayoutComponentsTest.kt`

**Interfaces:**
- `RowStyle(horizontalArrangement: Arrangement.Horizontal, verticalAlignment: Alignment.Vertical)` and `RowProperties.HorizontalArrangement` / `VerticalAlignment`.
- `BoxStyle(contentAlignment: Alignment)` and `BoxProperties.ContentAlignment`.
- `SpacerStyle(width: Dp, height: Dp)` and `SpacerProperties.Width` / `Height`; its initializer rejects values where `Dp.value` is non-finite or negative, including `Dp.Unspecified`.
- Add annotated `HathorComponents.Row`, `Box`, and `Spacer` descriptors with component type IDs `compose.components.row.style`, `compose.components.box.style`, and `compose.components.spacer.style`.
- Add `HathorRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit)`, `HathorBox(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit)`, and `HathorSpacer(modifier: Modifier = Modifier)`.

- [ ] **Step 1: Write the failing Compose adapter tests**

  Add tests named `row_uses_themed_arrangement_and_vertical_alignment`, `box_uses_themed_content_alignment`, `spacer_uses_themed_dimensions_and_caller_weight`, `adapters_use_compose_defaults`, and `spacer_style_rejects_invalid_dimensions`. Use a registry containing the three new descriptors and a theme setting SpaceBetween, Bottom, BottomEnd, and 24.dp by 12.dp. Assert child positions, themed Spacer dimensions, caller size override, a weighted Spacer taking its Row allocation, the defaults, and constructor rejection for negative, unspecified, NaN, and infinite dimensions. Keep the existing Column test as the regression check.

- [ ] **Step 2: Run the focused instrumentation test and verify it fails**

  Run: `./gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.mohamed.dev.ui.hathor.HathorLayoutComponentsTest"`

  Expected: compilation fails because the new component APIs and descriptors do not exist.

- [ ] **Step 3: Implement the typed styles and Compose adapters**

  Define each property with the exact ID, type, codec, and default from the spec; build each `ComponentDescriptor` by resolving its style fields from those properties. Add annotated descriptor properties to `HathorComponents`. Implement Row and Box by passing the resolved arrangement/alignment and caller modifier to their Compose layouts. Implement Spacer with the caller modifier first, then themed width and height modifiers, so caller sizing and parent-scope `weight` remain effective.

- [ ] **Step 4: Run the focused layout and existing component instrumentation tests**

  Run: `./gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.mohamed.dev.ui.hathor.HathorLayoutComponentsTest"` and `./gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.mohamed.dev.ui.hathor.HathorComponentsTest"`

  Expected: all new layout assertions pass and existing Column and other adapter behavior remains green.

- [ ] **Step 5: Commit**

  ```bash
  git add hathor-components/src/main/java/com/mohamed/dev/hathor/components/Row.kt hathor-components/src/main/java/com/mohamed/dev/hathor/components/Box.kt hathor-components/src/main/java/com/mohamed/dev/hathor/components/Spacer.kt hathor-components/src/main/java/com/mohamed/dev/hathor/components/Button.kt app/src/androidTest/java/com/mohamed/dev/ui/hathor/HathorLayoutComponentsTest.kt
  git commit -m "feat: add row box and spacer adapters"
  ```

### Task 3: Verify generated catalogs and document the expanded component set

**Files:**
- Modify: `app/src/main/hathor/demo.hathor`
- Modify: `app/src/main/java/com/mohamed/dev/ui/hathor/MainActivity.kt`
- Create: `app/src/main/java/com/mohamed/dev/ui/hathor/AppVariables.kt`
- Modify: `app/src/androidTest/java/com/mohamed/dev/ui/hathor/HathorFileThemeTest.kt`
- Modify: `docs/architecture.md`

**Interfaces:**
- The packaged demo theme sets Row arrangement to `spaceBetween`, Row vertical alignment to `bottom`, Box content alignment to `bottomEnd`, and Spacer dimensions to `24dp` and `12dp`.
- KSP-generated component/property declarations and the aggregated app catalog remain the source of registration and schema metadata.

- [ ] **Step 1: Add the packaged theme integration test**

  In `HathorFileThemeTest.kt`, add a test that loads the packaged demo theme through the existing `loadTheme()` path, reads all three styles inside `HathorProvider`, and asserts the five configured layout properties. This must exercise `HathorCatalogRuntime.loadFragments`, catalog aggregation, and `HathorThemeLoader`.

- [ ] **Step 2: Run the focused packaged-theme test and verify it fails**

  Run: `./gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.mohamed.dev.ui.hathor.HathorFileThemeTest"`

  Expected: the test fails because the packaged theme has no layout overrides yet.

- [ ] **Step 3: Add demo overrides and update architecture documentation**

  Add all five exact property values to `demo.hathor`. Keep app variable initialization independent of `MainActivity.kt` top-level theme initialization so the generated app fragment can register variables safely. Replace the obsolete small-component-set limitation in `docs/architecture.md` with a Built-in components section listing Button, Card, Text, TextField, Column, Row, Box, and Spacer; state that layout properties apply immediately and Spacer weight remains caller-owned.

- [ ] **Step 4: Run the packaged-theme test and full verification**

  Run: `./gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.mohamed.dev.ui.hathor.HathorFileThemeTest"`, then `./gradlew.bat test :app:assembleDebug`, then `./gradlew.bat :app:connectedDebugAndroidTest`.

  Expected: packaged values resolve, the JVM suite and debug assembly succeed, Hathor theme validation and packaging succeed, and the full connected suite has zero failures.

- [ ] **Step 5: Check and commit the final integration changes**

  Run: `git diff --check` and `git status --short`.

  Expected: no whitespace errors and only the intentional demo asset, app variable initialization fix, packaged-theme test, and architecture documentation changes remain for this task.

  ```bash
    git add app/src/main/hathor/demo.hathor app/src/main/java/com/mohamed/dev/ui/hathor/MainActivity.kt app/src/main/java/com/mohamed/dev/ui/hathor/AppVariables.kt app/src/androidTest/java/com/mohamed/dev/ui/hathor/HathorFileThemeTest.kt docs/architecture.md
  git commit -m "docs: document built-in layout components"
  ```
