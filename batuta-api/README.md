# batuta-api

Pure contract module for the Wayang Browser Agent subsystem: interfaces, DTOs
(records), enums, and the exception hierarchy. **Zero third-party
dependencies, zero implementation classes.** Every downstream module
(`runtime`, `playwright`, `tools`, `executor`, `planner`, `memory`,
`observation`, `artifact`, `recorder`, `plugin`) depends only on the
abstractions defined here.

## Verified

- Compiles cleanly with `javac --release 21` (68 main sources, 0 errors, 0
  warnings after adding `serialVersionUID`). The parent POM targets Java 25
  per the platform spec; `maven.compiler.release` is temporarily pinned to
  21 so this can be verified in environments without a JDK 25 toolchain yet
  — bump `java.version`/`maven.compiler.release` together when available.
  Nothing in this module uses a Java-25-only feature; it only relies on
  records, sealed types, and pattern-matching `switch`, all stable since
  Java 21.
- 6 JUnit 5 / AssertJ test classes (`RetryPolicyTest`, `ActionResultTest`,
  `BrowserExceptionTest`, `SessionIdTest`, `ObservationTest`,
  `BrowserOptionsTest`) covering the non-trivial logic: retry backoff math,
  `ActionResult` success/failure invariants, the sealed exception hierarchy's
  exhaustive-switch guarantee, id validation, and `BrowserOptions` builder
  defaults/validation. These require `mvn test` (JUnit/AssertJ from Maven
  Central) to actually run — this sandbox has no route to Maven Central, so
  they're syntax-reviewed but not JVM-executed here.

## Package map

| Package | Responsibility |
|---|---|
| `id` | Strongly-typed identifiers (`SessionId`, `TenantId`, `ContextId`, `PageId`, `TabId`, `ProfileId`, `ActionId`, `ObservationId`, `ArtifactId`, `DownloadId`, `UploadId`) so a `TenantId` can never be passed where a `SessionId` is expected. |
| `options` | `BrowserType`, `LaunchMode`, `ViewportSize`, `ProxyConfig`, `BrowserOptions` (builder), `BrowserCapabilities`. |
| `session` | The runtime abstraction: `BrowserSession` (aggregate root), `BrowserContext`, `BrowserPage`, `BrowserTab`, `BrowserProfile`, plus `SessionState`, `NavigationEntry`, `CookieData`, `DownloadInfo`/`DownloadState`, `UploadInfo`. Knows nothing about AI. |
| `runtime` | `BrowserFactory` (provider → runtime), `BrowserRuntime` (one launched/connected process), `BrowserManager` (tenant-aware session pool), `BrowserLifecycle` (state-machine transitions). |
| `action` | `BrowserAction<R>` and its supporting types: `ActionType`, `ActionContext`, `ActionResult<R>`, `ActionMetadata`, `ActionParameter`/`ParameterType`, `RetryPolicy`. |
| `observation` | `Observation<T>`, `ObservationType`, `ObservationProvider<T>`. |
| `artifact` | `ArtifactRef`, `ArtifactType` — storage-agnostic pointers into Wayang Artifact Storage. |
| `memory` | `SessionMemoryHandle` — deliberately a thin placeholder; the full memory contract belongs to `batuta-memory`. |
| `event` | `BrowserAgentEvent` (sealed) and its 10 payload records, published to the existing Wayang Event Bus. |
| `error` | `BrowserException` (sealed) and its 7 concrete subtypes, `BrowserErrorCode`, `BrowserErrorDetail`. |

## Key design decisions

- **`BrowserException` is `sealed`**, permitting exactly `BrowserSessionException`,
  `BrowserActionException`, `BrowserNavigationException`,
  `SelectorNotFoundException`, `BrowserTimeoutException`,
  `BrowserSecurityException`, `BrowserProviderException`. Callers can
  pattern-match over it exhaustively (see `BrowserExceptionTest`); adding a
  new failure category is a deliberate compile-time-visible change.
- **Audit logging and metrics are not methods on `BrowserAction`.** They're
  cross-cutting concerns the executor applies as a decorator around every
  action, keeping each action focused on one browser operation (SRP).
- **`BrowserOptions` uses a builder** despite being a record, because it has
  many optional fields (proxy, profile, locale, timezone, ...); the builder
  is a plain instantiable inner class, not a static utility class.
- **`memory` package is intentionally thin.** `BrowserSession.memory()`
  returns an opaque `SessionMemoryHandle` rather than a rich memory API, so
  this module's public contract doesn't need to change once
  `batuta-memory` (visited URLs, known elements, auth state,
  planner notes, observation history, short/long-term tiers) is designed.
- **No provider-specific types leak in.** Nothing here mentions Playwright,
  CDP, or Selenium — that's the whole point of this being the `-api` module.

## Build

```bash
cd batuta-parent
mvn -pl batuta-api -am install
```

## Next module in the dependency-ordered sequence

`batuta-runtime` — concrete, provider-agnostic implementations of
the session/context/page lifecycle plumbing (session store, expiration
sweep, `BrowserLifecycle` state machine) that `batuta-playwright`
will then plug a real Playwright-backed `BrowserFactory` into.
