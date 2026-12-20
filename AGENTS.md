# Batuta — Agent and Contributor Instructions

## Product boundary

Batuta is a Java automation execution platform for browser and desktop environments. It provides typed APIs, execution runtimes, provider implementations, evidence and optional integrations. It is not an autonomous agent planner or orchestration framework.

- Browser and desktop automation are first-class, independently selectable capabilities.
- Andalus owns agent planning, model routing, memory, workflow orchestration and agent-level policy decisions.
- Batuta owns execution of authorized automation operations.
- AQLI owns inference and model serving; Aljabr owns model implementations and ML primitives.

## Architecture principles

1. **Separation of concerns:** keep public contracts, runtime coordination, provider implementations, tools, transports and integrations in separate modules.
2. **Capability-based design:** providers advertise supported operations and constraints. Never assume all providers support every operation.
3. **SDK-first:** public Java APIs are first-class. MCP, HTTP and other transports are adapters, not prerequisites for embedded use.
4. **Single source of truth:** keep module and dependency versions in the Maven parent/BOM model; avoid duplicated registries, schemas or configuration.
5. **Domain integrity:** browser pages/tabs/DOM and desktop applications/windows/controls are different domain concepts. Do not force them into one universal action or session model.
6. **Reusable components:** extract shared code only when semantics and lifecycle guarantees are genuinely equivalent.
7. **SOLID proportionally:** use interfaces and abstractions where they create replaceability or clarify ownership; avoid abstraction for its own sake.
8. **No god classes or god files:** split by cohesive responsibility. Keep registries, managers, facades and providers small and composable.
9. **Provider isolation:** native OS, browser-engine and transport dependencies must not leak into API modules.
10. **Compatibility:** preserve existing public browser APIs unless a deliberate compatibility plan and migration path are documented.

## Module placement

- `batuta-api`: existing browser contracts. Keep browser-specific types here.
- `batuta-runtime`: browser lifecycle and provider-neutral browser runtime.
- `batuta-chromium`: Chromium/CDP implementation.
- `batuta-tools`: browser-specific actions and tool descriptors.
- `batuta-mcp`: MCP transport/server and MCP-facing adapters.
- `batuta-desktop-api`: platform-neutral desktop contracts and provider SPI.
- `batuta-desktop-runtime`: desktop provider registry, session lifecycle and runtime ownership. Keep it platform-neutral and do not place native interaction code here.
- `batuta-desktop-testkit`: reusable provider contract tests and test fixtures. JUnit is a testkit dependency, never an API/runtime dependency.
- `batuta-desktop-macos`, `batuta-desktop-windows`, `batuta-desktop-linux`: OS-specific providers.
- `batuta-bom`: consumer-facing Maven dependency alignment.
- `batuta-andalus` (if introduced): integration adapter only; no orchestration logic in Batuta core.

Do not add desktop types to `batuta-api` or browser-specific types to `batuta-desktop-api`.

## API and implementation rules

- API modules contain contracts, immutable value types, identifiers, enums and documented exceptions; no native provider implementation.
- Keep API modules free of provider-specific and unnecessary third-party dependencies.
- Prefer immutable records for value objects and small interfaces for lifecycle/behavior.
- Validate nullability, blank identifiers, ranges and invalid state at public boundaries.
- Use typed identifiers rather than passing arbitrary strings across API boundaries.
- Use explicit options objects for operations with multiple optional settings.
- Model cancellation, deadlines and failures consistently; do not swallow provider errors.
- Do not block common runtime threads with unbounded native or network operations.
- Resource ownership and close semantics must be explicit and testable.
- Keep screenshots, clipboard contents, page contents and credentials out of logs by default.

## Desktop interaction strategy

1. Prefer native accessibility trees and semantic control actions.
2. Use keyboard and pointer input through explicit provider capabilities.
3. Use screenshots and coordinate-based visual interaction as supported fallbacks.
4. Verify action postconditions where the provider can do so.
5. Treat platform differences as provider capabilities, not scattered OS checks in shared code.
6. Never imply that a provider supports an operation unless its capability descriptor says so.

## Security requirements

- Use permission-scoped sessions and configurable application/domain allowlists.
- Isolate browser profiles and desktop execution sessions.
- Keep credentials and secrets out of observations, tool arguments and logs.
- Require policy/approval gates for consequential actions (for example sending, purchasing, deleting or submitting).
- Support deadlines, cancellation and resource limits.
- Make action outcomes auditable; evidence capture must be policy-controlled because it can contain sensitive data.
- Build for authorized automation, testing and user-directed workflows; anti-detection/evasion is not a product objective.

## Testing and quality

- Add unit tests for value-object invariants, capability discovery, lifecycle transitions and error mapping.
- Add provider contract tests that can run against fakes without requiring a particular OS.
- Keep native integration tests isolated and explicitly tagged by platform.
- Test browser-only and desktop-only dependency selections independently.
- Verify Maven reactor builds and BOM consumer resolution in CI.
- Do not claim tests passed unless they were actually executed and the result was observed.
- Update module READMEs and architecture docs when public APIs, dependencies or capabilities change.

## Change workflow

Before adding a module or abstraction:
1. Inspect existing contracts and reuse them only when semantics match.
2. Identify the owning module and dependency direction.
3. Keep the change narrow and cohesive.
4. Add tests and update documentation with the implementation.
5. Check public API compatibility and optional dependency behavior.

Avoid speculative framework layers, duplicate abstractions, giant facade classes, platform conditionals in common modules and unrelated refactors.

## Desktop runtime implementation rules

- Register providers explicitly or through Java `ServiceLoader`; reject duplicate provider IDs deterministically.
- Keep provider selection explicit. Do not silently choose a platform provider when multiple providers are present.
- The runtime owns sessions it opens and closes outstanding sessions when the runtime closes.
- Session wrappers must make close idempotent and reject operations after closure.
- A session must not advertise features that its provider did not declare.
- Keep provider discovery separate from provider construction where construction requires platform permissions or native resources.

## macOS provider rules

- Keep Apple Events Automation permission distinct from Accessibility trust; neither probe may infer the other permission.
- Run permission checks only when explicitly requested, never during class loading or ServiceLoader discovery.
- Apple Events probing may prompt through the normal macOS consent flow; the `AXIsProcessTrusted` query must remain non-prompting and must not request or grant consent.
- Report granted, denied, unavailable and unknown states distinctly; do not infer denial from arbitrary native/process failures.
- Bound subprocesses with timeouts and terminate them on timeout/interruption. Keep synchronous native trust queries off shared event-loop threads and document their non-prompting behavior.
- Never expose raw AppleScript/native error output by default; translate it into stable, non-sensitive diagnostics.
- Do not modify TCC databases, automate permission dialogs, or bypass macOS consent.
- Keep JNA and any native dependencies confined to the macOS provider module.
- Revalidate the running application instance against fresh `NSWorkspace` metadata before window/control operations; PID equality alone is insufficient because process identifiers can be reused. Verify bundle identity and the discovered executable path when available, and fail closed on missing, ambiguous or changed instances.
- Revalidate a semantic control against a fresh accessibility tree before every action; require a nonblank, unique app-provided `AXIdentifier` for actionable controls and validate it again on the exact native element immediately before dispatch. Reject missing, changed or duplicated identifiers and stale paths.
- At the native semantic-action boundary, resolve the parent window from a fresh `AXWindows` enumeration by its unique app-provided window `AXIdentifier`; never authorize the target window by its old list index. Reject missing or duplicate window identifiers before resolving the control path.
- Resolve accessibility-tree reads by the same unique window `AXIdentifier` from a fresh `AXWindows` enumeration. Do not resolve an index and then perform a separate native read against that index; the index is only a snapshot label for provider-neutral control IDs.
- Treat `AXIdentifier` as application-provided, not a durable native handle or atomic compare-and-act guarantee. Role/name are supporting fingerprints only; never authorize pointer/keyboard dispatch from them.
- Treat CoreFoundation/Accessibility ownership explicitly: values returned by `AXUIElementCreateApplication` and successful `AXUIElementCopyAttributeValue` calls are owned and must be released exactly once; values obtained from `CFArrayGetValueAtIndex` are borrowed and must be retained before they outlive the array.
- Release owned native references in `finally` blocks on success, early return and exceptions, including temporary CFString attribute keys and copied attribute values. If an AX copy call reports failure but unexpectedly populates its out-parameter, release that value before propagating or mapping the error.
- Keep native pointers private to the provider boundary; never store them in public descriptors, snapshots, sessions or logs. Test ownership with injected CoreFoundation/Accessibility fakes that track retain/release behavior and throw at decoding, traversal and dispatch boundaries; such tests do not replace live macOS validation.
- Bound Objective-C workspace discovery with an `NSAutoreleasePool`; drain an initialized pool exactly once on success and failure. Preserve the primary discovery failure and attach pool-drain failures as suppressed exceptions; report a drain failure when discovery otherwise succeeds. Keep the Objective-C runtime injectable so lifecycle tests run with fakes on non-macOS CI.
- If Objective-C autorelease-pool allocation or initialization returns null, fail before querying `NSWorkspace`; do not attempt to drain a null or uninitialized pool.
- Keep native macOS integration tests separate from generic CI and run them only on macOS.
- Advertise only capabilities that are actually implemented and permission-available for the active session.

## Desktop provider testkit rules

- Provider contract suites must run against fake providers on generic CI workers; native tests belong in separately tagged platform-specific test suites.
- Contract tests validate public guarantees only: stable metadata, session lifecycle, capability containment, observation shape and consistency of optional operations.
- Do not assert undocumented provider internals or require identical UI behavior across operating systems.
- Test fixtures must be deterministic, minimal and explicitly scoped; do not turn the testkit into a fake operating system.
- The testkit is a test dependency. Never make production API or runtime modules depend on it.


## Window-scoped pointer input

- Prefer semantic accessibility actions over coordinate input.
- Pointer operations must be scoped to a selected `DesktopWindow`; do not use the session-global `PointerInput` as a substitute for target scoping.
- Use `WindowPoint` logical coordinates relative to the selected window. Do not mix screen coordinates and window-local coordinates.
- A provider implementing `WindowPointerInput` must re-resolve the window, verify application allowlisting, obtain fresh bounds, reject minimized/stale windows, and validate the point immediately before dispatch.
- Keep the resolved window index/identity and geometry/state in one immutable fresh-snapshot result; never combine an index from one AX enumeration with bounds cached from an earlier enumeration.
- A process-targeted native event is not, by itself, proof that input is scoped to one top-level window. Do not advertise window-scoped pointer input until the provider can enforce that target scope.
- Never clamp or redirect out-of-bounds coordinates. Missing or invalid bounds mean pointer dispatch is unavailable.
- Keep keyboard delivery separate: it requires its own confirmed-focus and target policy.
- Do not advertise pointer capability until the provider enforces these checks and has platform-specific permission diagnostics.
