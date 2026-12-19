# Provider subscription sharing design

## Goal

Share one upstream evaluator subscription for repeated uses of the same
`HathorTheme.style(component)` inside one provider while preserving the current
typed style API, lifecycle collection, variable filtering, theme switching,
and per-consumer animation behavior.

## Scope

This milestone includes:

- a lazy cache for one shared style `StateFlow` per component descriptor
- provider-scoped cache lifetime with cache replacement when the evaluator or
  variable scope changes
- lifecycle-aware consumer collection through the existing
  `collectAsStateWithLifecycle` boundary
- isolation between nested providers
- tests proving repeated consumers receive the same selected style updates

This milestone excludes public API changes, eager subscriptions for unused
components, changes to `ThemeEvaluator.observe`, cross-provider sharing, and
animation state sharing between consumers.

## Boundary

Subscription sharing belongs in `hathor-compose` because it is a Compose
consumer concern. `ThemeEvaluator.observe` continues to provide a filtered
`Flow<S>` for one component. The provider cache turns that flow into one shared
`StateFlow<S>` and each style consumer collects the shared state with the
existing lifecycle-aware API.

```text
ThemeEvaluator.observe(component, variables)
                 |
                 v
   provider-scoped StateFlow cache
          /                 \
         v                   v
 consumer A collection   consumer B collection
         |                   |
         v                   v
  A's style and animation  B's style and animation
```

`hathor-core`, `hathor-engine`, `hathor-theme`, `hathor-format`, and
`hathor-variables` remain unchanged.

## Internal model

`hathor-compose` adds an internal `HathorStyleSubscriptionCache` with these
semantics:

```kotlin
internal class HathorStyleSubscriptionCache(
    evaluator: ThemeEvaluator,
    variables: VariableStore,
    parentScope: CoroutineScope
) {
    fun <S : Any> state(component: ComponentDescriptor<S>): StateFlow<S>
    fun close()
}
```

The cache uses component descriptor identity as its key. On the first request
for a component, it evaluates the current style for the initial value and
converts `evaluator.observe(component, variables)` with `stateIn` using a child
scope and `SharingStarted.WhileSubscribed()`. Later requests return the same
`StateFlow` instance. The cache does not create entries for components that are
never requested.

The child scope is cancelled by `close()`. The provider creates a cache with a
`rememberCoroutineScope()` parent and installs `DisposableEffect` cleanup. A
new evaluator or `VariableStore` creates a new cache; the previous cache is
closed. Animation configuration changes can reuse the existing cache when the
evaluator and variable scope are unchanged.

## Provider behavior

`HathorProvider` adds the cache to its internal `HathorContext`. `HathorTheme.style`
gets the shared state for the component and calls
`collectAsStateWithLifecycle` on that state. Existing `key` behavior continues
to reset a style subscription when the evaluator or variable scope changes.

Each consumer still applies its own registered `HathorStyleAnimator` to the
shared target. Repeated consumers therefore share evaluation and upstream
variable observation while retaining independent animation progress and
consumer lifecycle collection.

Nested providers create independent contexts and caches. A nested provider's
component request never reads the outer provider's cache.

## Failure behavior

- Unregistered components retain the existing `ThemeValidationException` from
  evaluator validation.
- Theme and variable scope changes retain the existing target reset behavior.
- Lifecycle stopped consumers stop collecting through
  `collectAsStateWithLifecycle`; `WhileSubscribed` stops the shared upstream
  flow when no active consumer remains.
- Cache scope cleanup cancels shared collectors when the provider context is
  disposed or replaced.

## Verification

JVM tests will verify:

1. repeated requests for one component return the same `StateFlow` instance;
2. different component descriptors receive separate state flows; and
3. closing a cache cancels its child scope.

Compose tests will verify:

1. two consumers of one component receive the initial shared style;
2. one variable update changes both consumers through the shared cache;
3. an unrelated variable update still leaves both consumers unchanged;
4. nested providers retain independent variable scopes; and
5. animation policies remain independent for repeated consumers while sharing
   the selected target flow.

The existing JVM, connected Compose, animation, responsive, and packaged
`.hathor` tests remain part of final verification.
