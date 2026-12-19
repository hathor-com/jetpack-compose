# Theme Composition Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add immutable, ordered theme composition with base-to-top precedence while preserving the existing `ThemeDefinition`, `HathorProvider`, and typed evaluator APIs.

**Architecture:** `composeThemes(id, name, vararg layers)` returns a `ThemeDefinition` with an immutable internal layer list. The validator traverses parent and composition edges, and the evaluator resolves each layer's parent chain before merging layers from first to last so the last definition of a property wins.

**Tech Stack:** Kotlin 2.2.10, Gradle Kotlin DSL, JUnit 4, Kotlin coroutines and Flow, Jetpack Compose instrumentation tests.

**Spec:** `docs/superpowers/specs/2026-12-19-theme-composition-design.md`

## Global Constraints

- Layers are supplied in base-to-top order.
- The last layer defining a property wins.
- Existing single-parent child-over-parent behavior remains unchanged.
- Input themes remain immutable; composition does not mutate or rewrite any supplied layer.
- Validation traverses every reachable layer and parent and checks overrides and variable dependencies against the registry.
- Dependency tracking uses only the final effective override map.
- This milestone excludes named slots, serialization, animations, responsive breakpoints, and automatic theme discovery.

## Review Focus

- Empty composition: `composeThemes` rejects zero layers in `ThemeCompositionTest`.
- Parent inheritance inside a layer: `ThemeEvaluatorTest` proves the layer's parent contributes before the layer override.
- Composition cycles: `ThemeValidatorTest` uses a private test-only cyclic graph fixture and expects `ValidationCode.ThemeCompositionCycle` before evaluation; production callers receive no mutable graph API.
- Reused immutable layers: `ThemeValidatorTest` proves using the same layer twice is valid and does not duplicate validation failures.
- Shadowed dependencies: `ThemeEvaluatorTest` proves a variable referenced only by a losing lower layer does not re-evaluate the style.

---

### Task 1: Add the immutable composition model and factory

**Files:**
- Modify: `hathor-theme/src/main/kotlin/com/mohamed/dev/hathor/theme/ThemeDefinition.kt`
- Create: `hathor-theme/src/test/kotlin/com/mohamed/dev/hathor/theme/ThemeCompositionTest.kt`

**Interfaces:**
- Produces `fun composeThemes(id: ThemeId, name: String, vararg layers: ThemeDefinition): ThemeDefinition`.
- Keeps the existing four-argument `ThemeDefinition` constructor and `theme(...)` DSL behavior.
- Stores the ordered layers as an immutable internal `List<ThemeDefinition>` for the validator and evaluator.

- [ ] **Step 1: Write failing theme composition tests**

  Add tests named `empty_composition_is_rejected` and `composition_does_not_mutate_input_definitions`. The first must expect `IllegalArgumentException` from `composeThemes(ThemeId("empty"), "Empty")`; the second must create a layer with one override, compose it, and assert the original layer still has exactly that override and remains usable as a standalone theme.

- [ ] **Step 2: Run the focused theme tests and verify they fail**

  Run `./gradlew.bat :hathor-theme:test --tests "com.mohamed.dev.hathor.theme.ThemeCompositionTest"`.
  Expected: compilation or test failure because `composeThemes` does not exist.

- [ ] **Step 3: Implement `composeThemes` and immutable layer storage**

  Add the factory in `ThemeDefinition.kt`, reject an empty `layers` vararg, copy the input list, and preserve the public normal-theme construction path. Do not expose a mutable list or alter existing parent semantics.

- [ ] **Step 4: Run the focused theme tests and verify they pass**

  Run `./gradlew.bat :hathor-theme:test --tests "com.mohamed.dev.hathor.theme.ThemeCompositionTest"`.
  Expected: PASS.

- [ ] **Step 5: Commit**

  ```bash
  git add hathor-theme/src/main/kotlin/com/mohamed/dev/hathor/theme/ThemeDefinition.kt hathor-theme/src/test/kotlin/com/mohamed/dev/hathor/theme/ThemeCompositionTest.kt
  git commit -m "feat: add ordered theme composition model"
  ```

### Task 2: Validate composition graphs and diagnostics

**Files:**
- Modify: `hathor-core/src/main/kotlin/com/mohamed/dev/hathor/core/Validation.kt`
- Modify: `hathor-theme/src/main/kotlin/com/mohamed/dev/hathor/theme/ThemeValidator.kt`
- Modify: `hathor-theme/src/test/kotlin/com/mohamed/dev/hathor/theme/ThemeCompositionTest.kt`
- Modify: `hathor-theme/src/test/kotlin/com/mohamed/dev/hathor/theme/ThemeValidatorTest.kt`

**Interfaces:**
- Produces `ValidationCode.ThemeCompositionCycle`.
- Preserves `ValidationCode.ThemeParentCycle` for cycles made only through parent links.
- Keeps `ThemeValidator.validate(theme, registry)` and `requireValid(...)` signatures unchanged.

- [ ] **Step 1: Write failing validation tests**

  Add tests named `composition_cycle_is_diagnosed`, `parent_cycle_keeps_parent_diagnostic`, and `reusing_a_layer_is_valid`. Use a private test-only cyclic graph fixture for the first two cases so the production API remains immutable. Assert the first returns `ThemeCompositionCycle`, the second returns `ThemeParentCycle`, and the third returns no cycle or duplicate diagnostic when one immutable layer appears twice in the composition list.

- [ ] **Step 2: Run the focused validation tests and verify they fail**

  Run `./gradlew.bat :hathor-theme:test --tests "com.mohamed.dev.hathor.theme.ThemeCompositionTest" --tests "com.mohamed.dev.hathor.theme.ThemeValidatorTest"`.
  Expected: failure because composition edges are not traversed and the new diagnostic does not exist.

- [ ] **Step 3: Implement graph traversal and cycle classification**

  Traverse parent and layer edges with identity-based `visiting` and `visited` sets. Visit each reachable definition once, retain global theme-id collision checks, preserve override and registry checks, and classify a cycle containing a composition edge as `ThemeCompositionCycle`.

- [ ] **Step 4: Run the focused validation tests and verify they pass**

  Run `./gradlew.bat :hathor-theme:test --tests "com.mohamed.dev.hathor.theme.ThemeCompositionTest" --tests "com.mohamed.dev.hathor.theme.ThemeValidatorTest"`.
  Expected: PASS.

- [ ] **Step 5: Commit**

  ```bash
  git add hathor-core/src/main/kotlin/com/mohamed/dev/hathor/core/Validation.kt hathor-theme/src/main/kotlin/com/mohamed/dev/hathor/theme/ThemeValidator.kt hathor-theme/src/test
  git commit -m "feat: validate composed theme graphs"
  ```

### Task 3: Flatten composed themes in the evaluator

**Files:**
- Modify: `hathor-engine/src/main/kotlin/com/mohamed/dev/hathor/engine/ThemeEvaluator.kt`
- Modify: `hathor-engine/src/test/kotlin/com/mohamed/dev/hathor/engine/ThemeEvaluatorTest.kt`

**Interfaces:**
- Keeps `ThemeEvaluator(theme, registry)`, `style(...)`, `dependenciesFor(...)`, and `observe(...)` signatures unchanged.
- Produces effective overrides by processing each layer's parent chain first, then merging composition layers base-to-top through the immutable read-only `ThemeDefinition.compositionLayers()` accessor, then applying the current theme's own overrides.

- [ ] **Step 1: Write failing evaluator tests**

  Add tests named `last_composed_layer_wins_and_missing_properties_use_defaults`, `layer_parent_is_resolved_before_layer_override`, `shadowed_lower_layer_dependencies_are_ignored`, and `winning_composed_layer_updates_style`. Assert `Style(3, 7)` for a base background of `1`, a base foreground of `7`, and a top background of `3`; assert a layer inherits its parent foreground; assert a lower losing variable is absent from `dependenciesFor`; and assert a winning variable update emits the new style.

- [ ] **Step 2: Run the focused evaluator tests and verify they fail**

  Run `./gradlew.bat :hathor-engine:test --tests "com.mohamed.dev.hathor.engine.ThemeEvaluatorTest"`.
  Expected: composition precedence tests fail because the evaluator currently walks only `parent`.

- [ ] **Step 3: Implement effective override flattening**

  Replace the parent-only initialization walk with a private recursive collector that processes a definition's parent, its internal layers in list order, and its own overrides. Later writes replace earlier properties. Keep the existing typed `property.requireValue`, component registration checks, and Flow filtering over the final map.

- [ ] **Step 4: Run the focused evaluator tests and verify they pass**

  Run `./gradlew.bat :hathor-engine:test --tests "com.mohamed.dev.hathor.engine.ThemeEvaluatorTest"`.
  Expected: PASS.

- [ ] **Step 5: Commit**

  ```bash
  git add hathor-engine/src/main/kotlin/com/mohamed/dev/hathor/engine/ThemeEvaluator.kt hathor-engine/src/test/kotlin/com/mohamed/dev/hathor/engine/ThemeEvaluatorTest.kt
  git commit -m "feat: evaluate ordered theme layers"
  ```

### Task 4: Prove the composed theme through Compose and update architecture docs

**Files:**
- Modify: `app/src/androidTest/java/com/mohamed/dev/ui/hathor/HathorComposeTest.kt`
- Modify: `docs/architecture.md`

**Interfaces:**
- Consumes the unchanged `HathorProvider(theme: ThemeDefinition, variables: VariableStore, registry: HathorRegistry, content)` API.
- Produces an end-to-end Compose test showing a top layer controls the rendered typed component style.

- [ ] **Step 1: Write the failing provider test**

  Add `composed_theme_resolves_through_provider`: create base and top button themes, compose them with `composeThemes`, install the result in `HathorProvider`, and assert the `HathorTheme.style(HathorComponents.Button)` consumer reports the top layer's background.

- [ ] **Step 2: Run the focused instrumentation compilation and verify it fails**

  Run `./gradlew.bat :app:compileDebugAndroidTestKotlin`.
  Expected: failure until the composition factory and evaluator behavior are available.

- [ ] **Step 3: Update the architecture documentation**

  Document ordered composition, base-to-top precedence, parent-chain resolution inside layers, and final-map dependency filtering. Remove the limitation that theme composition is a future milestone while retaining the unrelated animation, responsive, serialization, and KSP limitations.

- [ ] **Step 4: Run the connected Compose suite**

  Run `./gradlew.bat :app:connectedDebugAndroidTest` on the configured Pixel API 36 emulator.
  Expected: all existing tests plus `composed_theme_resolves_through_provider` pass.

- [ ] **Step 5: Commit**

  ```bash
  git add app/src/androidTest/java/com/mohamed/dev/ui/hathor/HathorComposeTest.kt docs/architecture.md
  git commit -m "test: cover composed themes in Compose"
  ```

### Task 5: Run the complete verification suite

**Files:**
- Verify: all changed files from Tasks 1 through 4.

- [ ] **Step 1: Run all JVM tests and the debug build**

  Run `./gradlew.bat test :app:assembleDebug`.
  Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 2: Run the complete connected instrumentation suite**

  Run `./gradlew.bat :app:connectedDebugAndroidTest`.
  Expected: `failures=0` for the full connected test report.

- [ ] **Step 3: Check the final diff**

  Run `git diff --check` and inspect `git status --short`.
  Expected: no whitespace errors and only intentional source, test, documentation, and spec/plan changes.

- [ ] **Step 4: Commit any final documentation or formatting correction**

  If the final diff review finds a required correction, commit it with a focused message; otherwise leave the task commits intact.
