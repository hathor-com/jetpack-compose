# Responsive Theme Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add caller supplied width based selection of immutable whole theme variants at the Compose boundary while preserving existing theme, provider, evaluator, and component APIs.

**Architecture:** `hathor-compose` owns `HathorResponsiveTheme` and selects one existing `ThemeDefinition` from a `Dp` width before delegating to the current `HathorProvider`. Minimum width variants are copied, sorted, and validated; the selected theme continues through the unchanged `ThemeEvaluator` and existing animation policy path.

**Tech Stack:** Kotlin 2.2.10, Jetpack Compose `Dp`, Compose runtime, JUnit 4, Compose UI tests, Kotlin coroutines and Flow, Gradle Kotlin DSL.

**Spec:** `docs/superpowers/specs/2026-12-19-responsive-theme-design.md`

## Global Constraints

- Responsive selection belongs in `hathor-compose`; `hathor-core`, `hathor-theme`, `hathor-engine`, and `hathor-format` remain unchanged.
- Variants represent complete `ThemeDefinition` values and use inclusive minimum widths in `Dp`.
- The highest matching threshold wins; the base theme is the fallback below the first threshold.
- The responsive model copies and sorts its input list and rejects empty lists, duplicate thresholds, negative values, unspecified values, and non-finite values.
- The provider receives current width from the caller and does not read `LocalConfiguration`, window size classes, or Android window state.
- Crossing a threshold uses the existing provider and evaluator lifecycle; registered animation policies continue to animate selected style targets.
- `.hathor` files gain no responsive declarations in this milestone.

## Review Focus

- Thresholds supplied out of order must be sorted before selection. Covered by `variants_are_sorted_and_highest_matching_wins` in Task 1.
- `Dp.Unspecified`, negative, `NaN`, and infinite thresholds or widths must fail deterministically. Covered by `invalid_variant_widths_are_rejected` and `invalid_resolve_widths_are_rejected` in Task 1.
- Width exactly equal to a threshold must select that variant, while width below the first threshold must return the base. Covered by `thresholds_are_inclusive_and_base_is_the_fallback` in Task 1.
- Mutating the caller's variant list after construction must not change the responsive model. Covered by `variant_input_is_copied` in Task 1.
- A responsive provider must switch themes across a threshold and keep the existing animation policy path. Covered by `responsive_provider_switches_and_animates_selected_theme` in Task 2.

---

### Task 1: Add the immutable responsive theme selector

**Files:**
- Create: `hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/HathorResponsiveTheme.kt`
- Create: `hathor-compose/src/test/kotlin/com/mohamed/dev/hathor/compose/HathorResponsiveThemeTest.kt`

**Interfaces:**
- Produces `data class HathorThemeVariant(val minWidth: Dp, val theme: ThemeDefinition)`.
- Produces `class HathorResponsiveTheme(base: ThemeDefinition, variants: List<HathorThemeVariant>)` with immutable public `base`, immutable sorted `variants`, and `fun resolve(width: Dp): ThemeDefinition`.
- Uses the existing `ThemeDefinition` type without adding fields or responsive behavior to `hathor-theme`.

- [ ] **Step 1: Write the failing selector tests**

  Add tests named `empty_variants_are_rejected`, `duplicate_min_widths_are_rejected`, `invalid_variant_widths_are_rejected`, `invalid_resolve_widths_are_rejected`, `variants_are_sorted_and_highest_matching_wins`, `thresholds_are_inclusive_and_base_is_the_fallback`, and `variant_input_is_copied`. Use `ThemeId` values for base, medium, and wide themes; use `600.dp` and `840.dp` thresholds. Assert `IllegalArgumentException` for empty, duplicate, negative, `Dp.Unspecified`, `Float.NaN`, and infinite widths. Assert base at `599.dp`, medium at `600.dp` and `839.dp`, and wide at `840.dp`; mutate the source list after construction and assert the model's variants remain unchanged.

- [ ] **Step 2: Run the focused selector tests and verify they fail**

  Run: `./gradlew.bat :hathor-compose:testDebugUnitTest --tests com.mohamed.dev.hathor.compose.HathorResponsiveThemeTest`

  Expected: compilation failure because `HathorThemeVariant` and `HathorResponsiveTheme` do not exist.

- [ ] **Step 3: Implement the selector**

  In `HathorResponsiveTheme.kt`, validate every threshold with specified, finite, non-negative `Dp` values; reject an empty list and duplicate `minWidth` values; copy and sort the list ascending; expose it through an unmodifiable list. Validate `resolve` width using the same rules, then return the last variant whose `minWidth <= width`, or `base` when no variant matches.

- [ ] **Step 4: Run the focused selector tests and verify they pass**

  Run: `./gradlew.bat :hathor-compose:testDebugUnitTest --tests com.mohamed.dev.hathor.compose.HathorResponsiveThemeTest`

  Expected: PASS.

- [ ] **Step 5: Commit**

  ```bash
  git add hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/HathorResponsiveTheme.kt hathor-compose/src/test/kotlin/com/mohamed/dev/hathor/compose/HathorResponsiveThemeTest.kt
  git commit -m "feat: add responsive theme selector"
  ```

### Task 2: Integrate responsive themes with `HathorProvider`

**Files:**
- Modify: `hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/HathorProvider.kt`
- Create: `app/src/androidTest/java/com/mohamed/dev/ui/hathor/HathorResponsiveThemeTest.kt`

**Interfaces:**
- Adds a responsive overload:
  `HathorProvider(responsiveTheme: HathorResponsiveTheme, width: Dp, variables: VariableStore, registry: HathorRegistry, animationConfig: HathorAnimationConfig = HathorAnimationConfig(), animations: HathorAnimationRegistry = HathorAnimationRegistry.empty(), content: @Composable () -> Unit)`.
- Resolves `responsiveTheme.resolve(width)` and delegates to the existing provider implementation, preserving old positional and animation-enabled calls.
- Keeps `HathorTheme.style(component)` unchanged and relies on the existing evaluator and policy registry for target resolution and animation.

- [ ] **Step 1: Write the failing responsive provider tests**

  Add `responsive_provider_uses_base_below_first_threshold`, `responsive_provider_switches_to_matching_variant`, `width_inside_same_variant_keeps_selected_style`, and `responsive_provider_switches_and_animates_selected_theme`. Use `HathorComponents.Button`, a registry containing that descriptor, base/medium/wide themes with distinct `ButtonProperties.Background` colors, and a `mutableStateOf(400.dp)` width. Assert the base at `400.dp`, the medium theme at `600.dp`, the wide theme at `840.dp`, and the medium style remains active at `700.dp`. For the animation case use `HathorAnimationConfig(durationMillis = 100, easing = LinearEasing)`, `hathorComponentAnimations()`, `mainClock.autoAdvance = false`, assert an intermediate background after crossing from `400.dp` to `600.dp`, and assert the exact variant color after advancing past 100 ms.

- [ ] **Step 2: Run the focused instrumentation compilation and verify it fails**

  Run: `./gradlew.bat :app:compileDebugAndroidTestKotlin`

  Expected: compilation failure because the responsive provider overload does not exist; Task 1's selector types are already available.

- [ ] **Step 3: Implement the responsive provider overload**

  Add the overload to `HathorProvider.kt`, resolve the selected theme during composition, and delegate with all animation arguments unchanged. Keep the existing compatibility overload and the three argument plus content call behavior intact. Do not add a second evaluator or a responsive branch inside `HathorTheme.style`.

- [ ] **Step 4: Run the focused responsive instrumentation tests and verify they pass**

  Run: `./gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.mohamed.dev.ui.hathor.HathorResponsiveThemeTest"`

  Expected: all four responsive provider tests pass on the configured Pixel API 36 emulator.

- [ ] **Step 5: Commit**

  ```bash
  git add hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/HathorProvider.kt app/src/androidTest/java/com/mohamed/dev/ui/hathor/HathorResponsiveThemeTest.kt
  git commit -m "feat: integrate responsive themes with provider"
  ```

### Task 3: Document and verify responsive theme variants

**Files:**
- Modify: `docs/architecture.md`

**Interfaces:**
- Documents caller-supplied width, complete theme variant selection, inclusive minimum thresholds, base fallback, validation, provider integration, and unchanged `.hathor` loading.

- [ ] **Step 1: Update architecture documentation**

  Add a Responsive themes section beside Theme animation. Describe the `HathorResponsiveTheme` boundary and minimum width selection; state that callers supply width and existing animation policies handle selected theme transitions. Remove responsive rules from the first slice limitation while retaining the small component set and provider subscription limitations.

- [ ] **Step 2: Run the complete JVM suite and debug assembly**

  Run: `./gradlew.bat test :app:assembleDebug`

  Expected: `BUILD SUCCESSFUL` with all JVM tests passing and packaging validation in the task graph.

- [ ] **Step 3: Run the complete connected suite**

  Run: `./gradlew.bat :app:connectedDebugAndroidTest`

  Expected: zero failures, including existing Compose, animation, responsive, and packaged `.hathor` tests.

- [ ] **Step 4: Check the final diff**

  Run: `git diff --check` and `git status --short`.

  Expected: no whitespace errors and only intentional source, test, documentation, and plan changes.

- [ ] **Step 5: Commit**

  ```bash
  git add docs/architecture.md
  git commit -m "docs: document responsive theme variants"
  ```
