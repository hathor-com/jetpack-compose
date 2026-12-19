# Theme Animation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add opt-in, typed Compose animations for Hathor style changes while preserving immediate default behavior and deterministic theme evaluation.

**Architecture:** Animation lives in `hathor-compose` at the boundary between the typed target style emitted by `ThemeEvaluator` and the style consumed by Compose. A private registry maps stable component identities to typed `HathorStyleAnimator<S>` policies; `hathor-components` supplies policies for its supported color fields. Theme loading, expressions, registries, and evaluator outputs remain unchanged.

**Tech Stack:** Kotlin 2.2.10, Jetpack Compose animation core, Compose runtime, Compose UI tests, JUnit 4, Gradle Kotlin DSL.

**Spec:** `docs/superpowers/specs/2026-12-19-theme-animation-design.md`

## Global Constraints

- Animation belongs in `hathor-compose`; `hathor-format`, `hathor-core`, `hathor-theme`, and `hathor-engine` remain time independent.
- Existing `HathorProvider` call sites keep immediate behavior through default animation configuration and an empty animation registry.
- `HathorStyleAnimator<S>` remains typed at registration and invocation boundaries; no reflection or executable serialized animation callbacks are introduced.
- A missing policy returns the target style immediately; duplicate policy registration fails deterministically.
- The evaluator's dependency filtering remains the source of target updates; unrelated variable changes start no animation.
- Unsupported fields in built-in style policies receive the new target immediately within the style object.
- `.hathor` files do not declare animation specifications in this milestone.

## Review Focus

- Provider theme replacement must retain animation state and show an intermediate value before reaching the new target. Covered by `theme_switch_animates_between_typed_targets` in Task 2.
- A variable that contributes to a component style must animate its target change, while an unrelated variable must not emit or animate. Covered by `variable_update_animates_dependency_target` and `unrelated_variable_does_not_start_animation` in Task 2.
- A new target during an active transition must retarget from the current animated value. Covered by `retargeting_active_animation_uses_current_value_as_start` in Task 2.
- Disabled animation and absent policies must preserve immediate target resolution. Covered by `disabled_animation_and_missing_policy_return_new_target` in Task 2.
- Duplicate registrations and negative durations must fail before rendering. Covered by `duplicate_component_policy_is_rejected` and `negative_duration_is_rejected` in Task 1.

---

### Task 1: Add typed animation configuration and policy registry

**Files:**
- Modify: `gradle/libs.versions.toml`
- Modify: `hathor-compose/build.gradle.kts`
- Create: `hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/HathorAnimation.kt`
- Create: `hathor-compose/src/test/kotlin/com/mohamed/dev/hathor/compose/HathorAnimationRegistryTest.kt`

**Interfaces:**
- Produces `HathorAnimationConfig(enabled: Boolean = true, durationMillis: Int = 300, easing: Easing = FastOutSlowInEasing)` with `require(durationMillis >= 0)` and `fun <T> spec(): FiniteAnimationSpec<T>`.
- Produces `fun interface HathorStyleAnimator<S : Any> { @Composable fun animate(target: S, config: HathorAnimationConfig): S }`.
- Produces `HathorAnimationRegistry.Builder.register(component: ComponentDescriptor<S>, animator: HathorStyleAnimator<S>): Builder`, `build()`, and `HathorAnimationRegistry.empty()`.
- Keeps policy lookup internal to `hathor-compose` through a typed `animatorFor(component)` operation; the registry stores policies by stable `ComponentId`.

- [ ] **Step 1: Write the failing registry tests**

  Add `negative_duration_is_rejected`, `duplicate_component_policy_is_rejected`, and `missing_policy_returns_null`. Use a small `ComponentDescriptor<TestStyle>` fixture and assert the exact `IllegalArgumentException` cases plus null lookup for an unregistered descriptor.

- [ ] **Step 2: Run the focused registry tests and verify they fail**

  Run: `./gradlew.bat :hathor-compose:test --tests "com.mohamed.dev.hathor.compose.HathorAnimationRegistryTest"`

  Expected: compilation failure because `HathorAnimationConfig` and `HathorAnimationRegistry` do not exist.

- [ ] **Step 3: Implement the animation API and registry**

  Add the explicit `androidx.compose.animation:animation-core` version-catalog alias and expose it from `hathor-compose` because the public configuration API uses Compose animation types. Implement immutable registry storage, typed registration, duplicate ID rejection, duration validation, and `spec<T>()` using `tween(durationMillis, easing)`.

- [ ] **Step 4: Run the focused registry tests and verify they pass**

  Run: `./gradlew.bat :hathor-compose:test --tests "com.mohamed.dev.hathor.compose.HathorAnimationRegistryTest"`

  Expected: PASS.

- [ ] **Step 5: Commit**

  ```bash
  git add gradle/libs.versions.toml hathor-compose/build.gradle.kts hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/HathorAnimation.kt hathor-compose/src/test/kotlin/com/mohamed/dev/hathor/compose/HathorAnimationRegistryTest.kt
  git commit -m "feat: add typed Hathor animation registry"
  ```

### Task 2: Animate provider target styles and preserve transition state

**Files:**
- Modify: `hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/HathorProvider.kt`
- Create: `app/src/androidTest/java/com/mohamed/dev/ui/hathor/HathorAnimationTest.kt`

**Interfaces:**
- Extends `HathorProvider` with `animationConfig: HathorAnimationConfig = HathorAnimationConfig()` and `animations: HathorAnimationRegistry = HathorAnimationRegistry.empty()` after `registry`, before `content`.
- Keeps `HathorTheme.style(component)` as the typed read API; it returns the evaluator target directly when animation is disabled or no policy exists.
- Uses the Task 1 `HathorStyleAnimator<S>` to animate the collected target style without changing `ThemeEvaluator` or `VariableStore`.

- [ ] **Step 1: Write the failing Compose integration tests**

  Add a typed `TestStyle(color: Color, snapValue: Int)` descriptor and a policy using `animateColorAsState(target.color, animationSpec = config.spec(), ...)`. Add tests named `theme_switch_animates_between_typed_targets`, `variable_update_animates_dependency_target`, `unrelated_variable_does_not_start_animation`, `retargeting_active_animation_uses_current_value_as_start`, and `disabled_animation_and_missing_policy_return_new_target`. Use `mainClock.autoAdvance = false`, a 100 ms config, and assert the old value, an intermediate value after 50 ms, and the exact target after 100 ms.

- [ ] **Step 2: Run the focused instrumentation compilation and verify it fails**

  Run: `./gradlew.bat :app:compileDebugAndroidTestKotlin`

  Expected: compilation failure because the provider does not accept animation configuration and the new test APIs do not exist.

- [ ] **Step 3: Integrate animation into `HathorProvider.kt`**

  Store animation configuration and registry in `HathorContext`. Keep the evaluator subscription keyed by evaluator and component, remove the provider-context `key` that disposes state during theme replacement, collect the typed target style, and delegate to the matching typed policy only when enabled. Preserve the default-style path outside a provider and all existing lifecycle-aware collection behavior.

- [ ] **Step 4: Run the focused Compose tests and verify they pass**

  Run: `./gradlew.bat :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.mohamed.dev.ui.hathor.HathorAnimationTest`

  Expected: all five animation tests pass with the controllable clock.

- [ ] **Step 5: Commit**

  ```bash
  git add hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/HathorProvider.kt app/src/androidTest/java/com/mohamed/dev/ui/hathor/HathorAnimationTest.kt
  git commit -m "feat: animate provider style updates"
  ```

### Task 3: Add built-in component animation policies

**Files:**
- Create: `hathor-components/src/main/java/com/mohamed/dev/hathor/components/HathorComponentAnimations.kt`
- Modify: `app/src/main/java/com/mohamed/dev/ui/hathor/MainActivity.kt`
- Modify: `app/src/androidTest/java/com/mohamed/dev/ui/hathor/HathorAnimationTest.kt`

**Interfaces:**
- Produces `fun hathorComponentAnimations(): HathorAnimationRegistry` for the current component set.
- Registers typed policies for `ButtonStyle`, `CardStyle`, `TextStyle`, and `TextFieldStyle`.
- Animates color fields with `animateColorAsState` and `config.spec<Color>()`; shape, padding, text style, arrangement, alignment, and integer fields use the target immediately.
- App startup opts into the built-in registry with a `HathorAnimationConfig(durationMillis = 300)` while previews and existing callers remain valid.

- [ ] **Step 1: Write the failing built-in policy test**

  Add `built_in_button_policy_animates_supported_colors_and_snaps_other_fields`. Register the built-in policies in the test provider, switch a button theme from the cool accent to the warm accent, assert an intermediate background color at 150 ms, and assert the final color and new shape at 300 ms.

- [ ] **Step 2: Run the focused instrumentation test and verify it fails**

  Run: `./gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.mohamed.dev.ui.hathor.HathorAnimationTest#built_in_button_policy_animates_supported_colors_and_snaps_other_fields"`

  Expected: compilation failure because `hathorComponentAnimations()` does not exist.

- [ ] **Step 3: Implement the built-in policies**

  Create one registry factory and private policy objects in `HathorComponentAnimations.kt`. Use `copy(...)` to replace only supported color fields with animated values, leaving every unsupported field equal to the current target. Pass the registry and config from `MainActivity` when installing the packaged theme.

- [ ] **Step 4: Run the focused test and verify it passes**

  Run: `./gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.mohamed.dev.ui.hathor.HathorAnimationTest#built_in_button_policy_animates_supported_colors_and_snaps_other_fields"`

  Expected: PASS.

- [ ] **Step 5: Commit**

  ```bash
  git add hathor-components/src/main/java/com/mohamed/dev/hathor/components/HathorComponentAnimations.kt app/src/main/java/com/mohamed/dev/ui/hathor/MainActivity.kt app/src/androidTest/java/com/mohamed/dev/ui/hathor/HathorAnimationTest.kt
  git commit -m "feat: add built-in component animation policies"
  ```

### Task 4: Document and verify the animation milestone

**Files:**
- Modify: `docs/architecture.md`

**Interfaces:**
- Documents the Compose-only animation boundary, opt-in provider configuration, typed policy registry, supported built-in fields, immediate fallback for unsupported fields, and retargeting behavior.

- [ ] **Step 1: Update the architecture documentation**

  Add a Theme animation section and remove the statement that animation is wholly a future milestone. Keep responsive rules as a separate limitation and state that `.hathor` files do not declare animation specs.

- [ ] **Step 2: Run the complete JVM suite and debug assembly**

  Run: `./gradlew.bat test :app:assembleDebug`

  Expected: `BUILD SUCCESSFUL` with all JVM tests passing and `verifyHathorPackagingDebug` in the graph.

- [ ] **Step 3: Run the complete connected suite**

  Run: `./gradlew.bat :app:connectedDebugAndroidTest`

  Expected: zero failures, including the existing Compose and packaged `.hathor` tests plus `HathorAnimationTest`.

- [ ] **Step 4: Check the final diff**

  Run: `git diff --check` and `git status --short`.

  Expected: no whitespace errors and only intentional source, test, documentation, and plan changes.

- [ ] **Step 5: Commit**

  ```bash
  git add docs/architecture.md
  git commit -m "docs: document Hathor theme animation"
  ```
