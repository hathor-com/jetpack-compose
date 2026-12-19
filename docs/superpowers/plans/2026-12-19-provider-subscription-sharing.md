# Provider Subscription Sharing Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Share one lazy upstream style subscription for repeated consumers of the same component inside a provider while preserving lifecycle collection, evaluator filtering, nested provider isolation, and per-consumer animation state.

**Architecture:** `hathor-compose` owns an internal `HathorStyleSubscriptionCache`. The cache uses component descriptor identity and turns each first requested `ThemeEvaluator.observe` flow into a provider-scoped `StateFlow` with `stateIn` and `SharingStarted.WhileSubscribed()`. `HathorTheme.style` continues to collect with `collectAsStateWithLifecycle`; only the upstream evaluator subscription is shared.

**Tech Stack:** Kotlin 2.2.10, Jetpack Compose runtime, AndroidX lifecycle Compose, Kotlin coroutines `StateFlow` and `stateIn`, JUnit 4, Compose UI tests, Gradle Kotlin DSL.

**Spec:** `docs/superpowers/specs/2026-12-19-provider-subscription-sharing-design.md`

## Global Constraints

- The cache is internal to `hathor-compose`; public provider and style APIs do not change.
- Cache entries are lazy and keyed by `ComponentDescriptor` identity.
- One requested component has one shared `StateFlow`; unused components create no cache entry.
- `ThemeEvaluator.observe` and its dependency filtering remain unchanged.
- A new evaluator or `VariableStore` creates a new cache and closes the previous cache.
- `collectAsStateWithLifecycle` remains at each consumer, and `SharingStarted.WhileSubscribed()` stops upstream collection when no active consumer remains.
- Nested providers own independent contexts and caches.
- Animation state remains per consumer; the shared cache contains target styles only.
- `hathor-core`, `hathor-engine`, `hathor-theme`, `hathor-format`, and `hathor-variables` remain unchanged.

## Review Focus

- Repeated requests for the same descriptor must return one `StateFlow`, covered by `repeated_requests_return_same_state_flow` in Task 1.
- Different descriptors must not share a style state, covered by `different_components_get_distinct_state_flows` in Task 1.
- Cache disposal must cancel its child coroutine scope, covered by `close_cancels_child_scope` in Task 1.
- Two repeated Compose consumers must create one upstream `VariableStore` subscription, covered by `repeated_consumers_share_one_upstream_subscription` in Task 2.
- Theme or variable scope replacement must not retain stale style state, covered by `provider_scope_replacement_uses_the_new_style` in Task 2.

---

### Task 1: Add the lazy style subscription cache

**Files:**
- Modify: `hathor-compose/build.gradle.kts`
- Create: `hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/HathorStyleSubscriptionCache.kt`
- Create: `hathor-compose/src/test/kotlin/com/mohamed/dev/hathor/compose/HathorStyleSubscriptionCacheTest.kt`

**Interfaces:**
- Adds internal `HathorStyleSubscriptionCache(evaluator: ThemeEvaluator, variables: VariableStore, parentScope: CoroutineScope)`.
- Produces `internal fun <S : Any> state(component: ComponentDescriptor<S>): StateFlow<S>`.
- Produces `internal fun close()`.
- Uses one child coroutine scope, an identity keyed component map, `stateIn`, and `SharingStarted.WhileSubscribed()`.

- [ ] **Step 1: Add the coroutine dependency and write the failing cache tests**

  Add `implementation(libs.kotlinx.coroutines.core)` to `hathor-compose` so the production cache has explicit access to `CoroutineScope`, `StateFlow`, `SharingStarted`, and `stateIn`. Add tests named `repeated_requests_return_same_state_flow`, `different_components_get_distinct_state_flows`, and `close_cancels_child_scope`. Build a small registered test registry with two descriptors and a valid `ThemeEvaluator`; assert same descriptor requests return the same `StateFlow`, different descriptors return different flows, and a parent `Job` has no active child after `close()`.

- [ ] **Step 2: Run the focused cache tests and verify they fail**

  Run: `./gradlew.bat :hathor-compose:testDebugUnitTest --tests com.mohamed.dev.hathor.compose.HathorStyleSubscriptionCacheTest`

  Expected: compilation failure because `HathorStyleSubscriptionCache` does not exist.

- [ ] **Step 3: Implement the cache**

  In `HathorStyleSubscriptionCache.kt`, create a child `SupervisorJob` attached to `parentScope` and a `CoroutineScope` using the parent context. Store `StateFlow<*>` values in an `IdentityHashMap<ComponentDescriptor<*>, StateFlow<*>>`. On the first request, compute `evaluator.style(component, variables.snapshot)` as the initial value and call `evaluator.observe(component, variables).stateIn(scope, SharingStarted.WhileSubscribed(), initial)`. Return the cached flow on later requests, cast only at the typed method boundary, and make `close()` cancel the child scope.

- [ ] **Step 4: Run the focused cache tests and verify they pass**

  Run: `./gradlew.bat :hathor-compose:testDebugUnitTest --tests com.mohamed.dev.hathor.compose.HathorStyleSubscriptionCacheTest`

  Expected: all three cache tests pass.

- [ ] **Step 5: Commit**

  ```bash
  git add hathor-compose/build.gradle.kts hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/HathorStyleSubscriptionCache.kt hathor-compose/src/test/kotlin/com/mohamed/dev/hathor/compose/HathorStyleSubscriptionCacheTest.kt
  git commit -m "feat: add shared style subscription cache"
  ```

### Task 2: Integrate the cache into the provider

**Files:**
- Modify: `hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/HathorProvider.kt`
- Create: `app/src/androidTest/java/com/mohamed/dev/ui/hathor/HathorSubscriptionSharingTest.kt`

**Interfaces:**
- Extends the private `HathorContext` with a `HathorStyleSubscriptionCache`.
- Keeps every existing `HathorProvider` overload and `HathorTheme.style` signature unchanged.
- Uses `rememberCoroutineScope()` and `DisposableEffect` to create and close a cache remembered by evaluator and variable scope.

- [ ] **Step 1: Write the failing upstream sharing test and provider behavior tests**

  Add `repeated_consumers_share_one_upstream_subscription`, `shared_style_updates_both_consumers`, `unrelated_variable_update_does_not_recompose_repeated_consumers`, `provider_scope_replacement_uses_the_new_style`, and `repeated_consumers_keep_animation_transitions`. Render two composables that both call `HathorTheme.style(HathorComponents.Button)` under one provider. Cast the test store's `updates` to `MutableStateFlow<*>` and wait until its `subscriptionCount.value` is `1`; the current implementation creates two upstream subscriptions and must fail this assertion. Then assert one relevant variable update changes both markers, an unrelated variable leaves both markers unchanged, replacing the provider's `VariableStore` shows the new style, and two animated consumers both move through an intermediate color before reaching the target.

- [ ] **Step 2: Run the focused instrumentation compilation and verify the sharing assertion fails**

  Run: `./gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.mohamed.dev.ui.hathor.HathorSubscriptionSharingTest"`

  Expected: the test compiles and the upstream subscription assertion fails because the existing provider creates one lifecycle collection per style consumer.

- [ ] **Step 3: Integrate the cache into `HathorProvider.kt`**

  Create a provider `rememberCoroutineScope()`, remember `HathorStyleSubscriptionCache` with `evaluator` and `variables` keys, and close it from `DisposableEffect` when that cache is replaced or disposed. Include the cache in `HathorContext`. In `HathorTheme.style`, obtain the component's cached `StateFlow` inside the existing evaluator, variable, and component key, then call `collectAsStateWithLifecycle()` on that state. Keep animator lookup and `animate(target, animationConfig)` outside the shared target cache so each consumer retains independent animation state.

- [ ] **Step 4: Run the focused responsive and subscription instrumentation tests and verify they pass**

  Run: `./gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.mohamed.dev.ui.hathor.HathorSubscriptionSharingTest"` and `./gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.mohamed.dev.ui.hathor.HathorResponsiveThemeTest"`

  Expected: all subscription sharing tests pass with one upstream subscription, and all four existing responsive tests remain green.

- [ ] **Step 5: Commit**

  ```bash
  git add hathor-compose/src/main/java/com/mohamed/dev/hathor/compose/HathorProvider.kt app/src/androidTest/java/com/mohamed/dev/ui/hathor/HathorSubscriptionSharingTest.kt
  git commit -m "feat: share provider style subscriptions"
  ```

### Task 3: Document and verify provider subscription sharing

**Files:**
- Modify: `docs/architecture.md`

**Interfaces:**
- Documents lazy provider-scoped sharing, lifecycle-aware collection, cache replacement, nested provider isolation, and per-consumer animation state.

- [ ] **Step 1: Update architecture documentation**

  Add a Provider subscription sharing section beside the responsive theme section. Describe the internal `StateFlow` cache, lazy component entries, `WhileSubscribed` lifecycle behavior, cache replacement when evaluator or variable scope changes, nested provider isolation, and unchanged public APIs. Remove the provider subscription sharing item from First slice limitations while retaining the small component set limitation.

- [ ] **Step 2: Run the complete JVM suite and debug assembly**

  Run: `./gradlew.bat test :app:assembleDebug`

  Expected: `BUILD SUCCESSFUL` with all JVM tests passing and theme validation and packaging tasks complete.

- [ ] **Step 3: Run the complete connected suite**

  Run: `./gradlew.bat :app:connectedDebugAndroidTest`

  Expected: zero failures across existing Compose, animation, responsive, subscription sharing, and packaged `.hathor` tests.

- [ ] **Step 4: Check the final diff**

  Run: `git diff --check` and `git status --short`.

  Expected: no whitespace errors and only intentional cache, provider, test, documentation, and plan changes.

- [ ] **Step 5: Commit**

  ```bash
  git add docs/architecture.md
  git commit -m "docs: document provider subscription sharing"
  ```
