# Wayang Browser Agent :: Chromium Provider

`BrowserEngineFactory` implementation registered under the `"chromium-cdp"`
provider key. It launches Chromium directly and drives it over the Chrome
DevTools Protocol (CDP) via `java.net.http.WebSocket`. There is no subprocess
sidecar, no Python, no native/Rust binding, and no dependency on any
third-party browser-automation library. This module talks to Chromium.

## Package layout

| Package | Responsibility |
|---|---|
| `tech.kayys.batuta.chromium` | `ChromiumBrowserEngineFactory` (the SPI entry point) and `ChromiumProcess` (spawns Chromium, discovers its DevTools endpoint). |
| `tech.kayys.batuta.chromium.cdp` | `CdpSession`: one WebSocket connection per browser, multiplexing every page over it via CDP's flattened-session mode. Plus its exception types. |
| `tech.kayys.batuta.chromium.cdp.json` | Hand-rolled, dependency-free JSON codec for CDP wire messages. |
| `tech.kayys.batuta.chromium.engine` | `ChromiumRuntimeEngine` / `ChromiumContextEngine` / `ChromiumPageEngine`: the `batuta-runtime` SPI implementations, each mapping SPI calls onto real CDP domain calls. |

## Key design decisions

- **One WebSocket connection per browser, not per page.** CDP's flattened
  session mode lets every attached target multiplex over a single
  connection by tagging messages with a `sessionId`. `CdpSession` implements
  exactly that -- see its class Javadoc for why this doesn't need a
  dedicated worker thread: a `CompletableFuture.get()` on a WebSocket
  response parks a virtual thread rather than pinning a carrier, since
  `WebSocket#sendText` is non-blocking.
- **Chromium discovery avoids stderr-scraping.** Chromium prints
  `"DevTools listening on ws://..."` to stderr on startup, but that's a
  human-readable log line, not a stable contract. `ChromiumProcess` instead
  picks a free port up front, passes it explicitly via
  `--remote-debugging-port`, and polls the documented
  `http://127.0.0.1:<port>/json/version` HTTP endpoint until it responds,
  checking `Process.isAlive()` between polls so a crashed launch fails fast
  instead of waiting out the full startup timeout.
- **Real, isolated browser contexts.** `Target.createBrowserContext` gives
  genuine per-context isolation. Per-page settings that CDP has no
  "context-wide default" for (viewport, user agent, locale, timezone,
  geolocation) are re-applied by `ChromiumContextEngine` to every page as
  it's created, and `setGeolocation()` additionally re-applies immediately
  to already-open pages, matching the effective behavior callers expect from
  a context-level setting.
- **Native CDP calls over JavaScript evaluation, where one exists.**
  `content()` uses `DOM.getDocument`/`DOM.getOuterHTML`; `currentUrl()`/
  `currentTitle()` use `Target.getTargetInfo`. Neither depends on the page's
  own JavaScript execution context, unlike a `location.href`/`document.title`
  evaluation would.
- **The client declares timeouts, not Chromium.** CDP commands have no
  built-in timeout concept. `CdpSession.sendAndWait` races a response against
  a caller-supplied `Duration` itself; a `CdpTimeoutException` means *we* gave
  up, not that Chromium reported a failure -- the real response may still
  arrive later and is simply discarded.
- **Java owns handle lifecycle authoritatively.** Every engine method checks
  a local `closed` flag before issuing any CDP call, so a use-after-close bug
  fails immediately and locally (`BrowserSessionException`) instead of racing
  a real network call against an already-torn-down target.

## Honest capability gaps (vs. what capabilities() reports)

- `storageState()` returns cookies only. Full parity with Playwright-style
  storage state (bundling in per-origin `localStorage`) needs walking
  `DOMStorage.getDOMStorageItems` across every origin any page in the context
  has visited, which needs at least one open page per origin to query --
  not implemented in this pass.
- `supportsDownloads`, `supportsUploads`, `supportsVideo`, `supportsHar`,
  `supportsTracing`, and `supportsRemote` are all honestly `false`.
  `capabilities()` documents, call site by call site, exactly which CDP
  domain each would need (`Browser.setDownloadBehavior`,
  `Page.startScreencast`, `Tracing.*`, etc.) -- add the SPI method and the
  wiring together when one is needed, the same way every other capability
  here was added.
- `supportsGeolocation` and `supportsPermissions` are `true`: both are real,
  native CDP calls (`Emulation.setGeolocationOverride`, `Browser.grantPermissions`).

## Running the self-checks

There's no real Chromium binary in most sandboxed dev/CI environments this
was built and tested in, so these self-checks substitute a fake Chromium
process (`faketools.FakeChromiumMain`) speaking real CDP-shaped WebSocket
JSON. That's the *only* substitution -- `CdpSession`'s real WebSocket client,
the JSON codec, and every engine class's real CDP call sequence all run
unmodified.

```
# Real socket, real WebSocket handshake/framing, real CdpSession -- no subprocess:
java -cp <classes> tech.kayys.batuta.chromium.selfcheck.CdpSessionSelfCheck

# Real ChromiumProcess spawn, real port allocation, real /json/version polling,
# real CdpSession, real engine classes -- the fake stands in only for Chromium:
java -cp <classes> tech.kayys.batuta.chromium.selfcheck.FullStackSelfCheck
```

Both exit non-zero on failure. Run them against a real Chromium/Chrome binary
(point `TestBrowserOptions`/your own `BrowserOptions` at a real
`executablePath`) before trusting this in production -- the fake only proves
the Java-side plumbing is correct, not that real Chromium's CDP responses
match what the fake scripts.
