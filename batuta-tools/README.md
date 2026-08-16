# batuta-tools

The 22 concrete `BrowserAction` implementations — `NavigateAction`,
`ClickAction`, ..., `StorageAction` — one per `ActionType`, plus MCP tool
descriptor/JSON-Schema generation from each action's `ActionMetadata`.

Depends only on `batuta-api`. These actions execute against the
`BrowserSession`/`BrowserPage`/`BrowserContext`/`BrowserTab` interfaces and
know nothing about Playwright, Rustwright, or any other concrete provider —
that's the whole payoff of the `runtime`/provider split from the earlier
modules.

## Verified

Compiles clean (`javac`, 29 main sources, 0 errors/warnings) and — unlike
the `api`/`runtime` modules, which could only be compile-checked here for
lack of JUnit/Maven-Central access — this module's tests were **written to
run without JUnit at all**, so they could be genuinely executed in this
sandbox rather than only reviewed:

```
46 passed, 0 failed
```

covering every one of the 22 actions (success paths, validation failures,
and the two honest not-yet-implemented stubs) plus the MCP descriptor
generator, run against interface-level fakes (`tech.kayys.batuta.tools.fakes`)
implementing `BrowserPage`/`BrowserContext`/`BrowserTab`/`BrowserSession`
directly — no real browser, no mocking framework, no provider module needed.

Reproduce:
```bash
javac -d /tmp/classes -cp "../batuta-api/target/classes:target/classes" \
  $(find src/test/java -name '*.java')
java -cp "../batuta-api/target/classes:target/classes:/tmp/classes" \
  tech.kayys.batuta.tools.selfcheck.ToolsSelfCheck
```

## Two honest gaps, not silently papered over

- **`MouseAction`** (raw `(x, y)` coordinate control) and **`DownloadAction`**
  (capturing a triggered file download) both compile, both have full
  `ActionMetadata` and MCP descriptors, and both **always throw
  `BrowserActionException.notSupported`** when executed. Neither
  `BrowserPage` nor any current provider has coordinate-level mouse control
  or `expect_download`-style event capture wired up yet (see
  `batuta-rustwright`'s PROTOCOL.md, "Not yet implemented"). Rather
  than fake these with a lower-fidelity workaround (e.g. `MouseAction`
  silently degrading to a selector-based click, which isn't even the same
  operation), they fail loudly and specifically so a planner or executor
  calling them gets a clear, structured "not supported" rather than
  surprising behavior.
- Fixing either is mostly provider-side work now: add the RPC method to
  `batuta-rustwright`'s sidecar protocol, then swap the ~5-line
  `execute()` body here for a real call.

## Package map

| Package | Responsibility |
|---|---|
| `actions` | The 22 `BrowserAction` implementations, plus `ActionRegistry` listing all their `ActionMetadata` together. |
| `mcp` | `McpToolDescriptorGenerator` (builds `McpToolDescriptor`s — name, description, JSON Schema — from `ActionMetadata`) and a small write-only `JsonWriter` helper. |

## Key design decisions

- **Every action's `execute()` assumes attempt 1.** Retry looping across
  attempts, catching thrown `BrowserException`s to build a *failed*
  `ActionResult`, and audit logging/metrics/event publishing are all
  cross-cutting concerns that belong to `BrowserExecutor` (per
  `BrowserAction`'s own javadoc in the `api` module), which doesn't exist
  yet — it's the next module in the sequence. An action here either
  returns a successful `ActionResult` or throws; it never catches its own
  exceptions to build a failed result.
- **Actions don't mutate session-level history.** `UploadAction` returns
  `List<UploadInfo>`, `ScreenshotAction`/`PdfAction` return raw bytes —
  none of them call anything to populate `BrowserSession.uploads()`/
  `.artifacts()`. Persisting those side effects (and turning screenshot/PDF
  bytes into a stored `ArtifactRef`) is the executor's job, consistent with
  the original design brief's executor responsibilities ("Persist
  artifacts. Update memory.").
- **`ExtractTableAction` goes through `evaluate()`, not a dedicated engine
  method.** Table extraction is a DOM-structure query, not an
  actionability-sensitive interaction like click/fill — there's no
  trusted-input fidelity lost by using JavaScript here, unlike synthetic
  click events (which is exactly what Rustwright's design avoids for
  `ClickAction` etc., and why those *do* have dedicated engine methods).
- **`CookieAction` is one class with three named factories** (`get()`/
  `add()`/`clear()`) instead of three separate action classes, since all
  three share the same target (the context's cookie jar) and the same
  result shape (the jar's contents afterward). Splitting them would mean
  three near-empty wrapper classes around one `BrowserContext` call each.
- **`batuta-tools` has its own tiny `JsonWriter`**, duplicating a
  handful of escaping lines that also exist in `batuta-rustwright`'s
  `Json` codec, rather than depending on that module. `tools` is
  provider-agnostic by design; depending on a specific provider module to
  save ~30 lines would be the wrong trade. Documented in `JsonWriter`'s
  javadoc as the signal to extract a shared micro-module if a third
  consumer ever needs the same lines.

## Build

```bash
cd batuta-parent
mvn -pl batuta-tools -am install
```

## Next module in the dependency-ordered sequence

`batuta-executor`: `BrowserExecutor`, which receives an execution
request, acquires a session via `BrowserManager`, runs a sequence of these
actions with real retry/timeout enforcement (`RetryPolicy`, already defined
in `api`), catches thrown `BrowserException`s to build failed `ActionResult`s,
persists artifacts/downloads/uploads into the session, publishes the
`BrowserAgentEvent`s already defined in `api.event`, and returns the overall
result. That's also where `batuta-executor`'s tests will finally be
able to exercise `RetryPolicy.backoffFor()` against a real failing-then-
succeeding action.
