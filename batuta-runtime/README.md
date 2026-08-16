# batuta-runtime

Provider-agnostic implementations of the `batuta-api` session
layer. This module knows how to manage a browser session's *state* —
tabs, activity/expiration, lifecycle transitions, tenant pooling — but
knows nothing about how to actually drive a browser. That's delegated
to a small SPI a provider module implements.

## Verified

- Compiles cleanly with `javac --release 21` against `batuta-api`
  (14 main sources, 0 errors, 0 warnings).
- 8 JUnit 5 / AssertJ test classes (`DefaultBrowserLifecycleTest`,
  `DefaultBrowserContextTest`, `DefaultBrowserSessionTest`,
  `EngineBackedBrowserFactoryTest`, `InMemoryBrowserManagerTest`, plus 3
  hand-written in-memory fakes of the SPI — no Mockito needed for the
  logic that matters) covering: the lifecycle's legal-transition table
  and idempotent-close behavior, tab activation/reindexing on close,
  idle- and max-lifetime expiration math with a controllable clock, the
  `noActivePage` edge case, end-to-end session creation through
  `EngineBackedBrowserFactory`, and manager pooling/eviction. Same caveat
  as `batuta-api`: these need `mvn test` to actually run, since
  this sandbox has no route to Maven Central.

## Why a `spi` package instead of implementing `BrowserFactory` directly

`BrowserPage.navigate()`/`content()`/`evaluate()` require real browser
I/O — something only a concrete engine (Playwright, a Rustwright
sidecar, ...) can do. So this module can't implement the *full*
`api.session` interfaces standalone. Instead it defines a much smaller
Port, `tech.kayys.batuta.runtime.spi`:

| SPI type | Mirrors | Provider supplies |
|---|---|---|
| `PageEngine` | `BrowserPage` | navigate, content, evaluate, close — raw I/O only |
| `ContextEngine` | `BrowserContext` | cookies, storage state, permissions, new pages |
| `RuntimeEngine` | `BrowserRuntime` | new contexts, is-running, shutdown |
| `BrowserEngineFactory` | `BrowserFactory` | provider name, capabilities, launch |

A provider module (the next one up, once the Rustwright sidecar
protocol is settled) implements just these four interfaces. This module
then wraps any `BrowserEngineFactory` in `EngineBackedBrowserFactory`
and gets a **complete, spec-compliant `BrowserFactory`** for free —
tab indexing, navigation history, session expiration, the lifecycle
state machine, and tenant pooling are all written once, here, and never
reimplemented per provider.

## Package map

| Package | Responsibility |
|---|---|
| `spi` | The provider extension point: `BrowserEngineFactory`, `RuntimeEngine`, `ContextEngine`, `PageEngine`. |
| `session` | `DefaultBrowserSession` (aggregate root), `DefaultBrowserContext` (tab indexing + single-active-tab enforcement), `DefaultBrowserPage` (navigation-history bookkeeping), `DefaultBrowserTab`. |
| `lifecycle` | `DefaultBrowserLifecycle` — the state machine from the `BrowserSession` javadoc, enforced with an explicit legal-transition table; `LifecycleListener` for bridging transitions to the Wayang Event Bus later without this module depending on it. |
| `manager` | `InMemoryBrowserManager` — a tenant-aware session pool composed from a registry of `BrowserFactory` instances. |
| *(root)* | `DefaultBrowserRuntime`, `EngineBackedBrowserFactory`, `SessionExpirationPolicy`. |

## Key design decisions

- **Tab activation/removal is synchronized on `DefaultBrowserContext`.**
  Opening, activating, and closing a tab are each multi-step (deactivate
  siblings + mutate the list + reindex), so they need to appear atomic
  to concurrent callers. `DefaultBrowserTab` holds a package-private
  back-reference to its owning context to make this possible without a
  God-object — the context still doesn't know about engines or sessions,
  and the tab still doesn't know about indexing rules.
- **`BrowserLifecycle` enforces an explicit transition table**, not ad
  hoc `if` checks, so the legal state graph is one place to read and one
  place to change. An unseen session id reports `INITIALIZING` by
  convention (matching a session that exists but hasn't finished
  activating yet) rather than throwing.
- **`InMemoryBrowserManager`'s v1 release policy always closes.** Idle
  pooling/profile reuse is called out explicitly as a future extension
  point rather than half-implemented now — the manager stays correct
  and simple first.
- **`EngineBackedBrowserFactory` composes, never extends**, its
  `BrowserEngineFactory` and `BrowserLifecycle` collaborators (all
  constructor-injected), matching the platform's
  composition-over-inheritance / no-singleton-managers rules.
- **Small addition upstream in `batuta-api`**: added
  `BrowserErrorCode.NO_ACTIVE_PAGE` and
  `BrowserSessionException.noActivePage(SessionId)` so
  `DefaultBrowserSession.currentPage()` has a structured exception to
  throw instead of a raw `IllegalStateException`, in the (should-never-
  happen-in-practice) case a session's context has zero tabs.

## Build

```bash
cd batuta-parent
mvn -pl batuta-runtime -am install
```

## Next module in the dependency-ordered sequence

A browser-engine provider module implementing `BrowserEngineFactory`.
Given the switch to Rustwright: since it ships only Python/Node bindings
(no JVM binding), this will need a small sidecar process (Python, using
`rustwright.sync_api`) that the provider module talks to over local IPC
— worth confirming the wire protocol (JSON-RPC over a Unix domain
socket is the current recommendation) before writing it, since that
choice shapes the whole module.
