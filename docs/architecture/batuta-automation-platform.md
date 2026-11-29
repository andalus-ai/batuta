# Batuta Automation Platform Architecture

## Status

Accepted direction; implementation is incremental. The existing browser API and embedded Java/MCP entry points remain supported during the transition.

## Product boundary

Batuta is a Java automation execution platform. It provides reusable automation APIs, execution runtimes, provider implementations and integrations. It is not an autonomous agent orchestrator.

- Browser automation and desktop automation are first-class, independently selectable capabilities.
- Andalus owns agent planning, model selection, memory, policy decisions, workflow orchestration and multi-agent coordination.
- Batuta owns the deterministic execution of authorized browser and desktop operations.
- AQLI owns model inference and serving; Aljabr owns model implementations and ML primitives.

## Module strategy

The current Maven modules remain intact in the first migration stage:

| Existing module | Current responsibility | Migration direction |
|---|---|---|
| `batuta-api` | Browser contracts | Preserve as the existing browser API; do not force desktop types into it |
| `batuta-runtime` | Browser session/runtime lifecycle | Preserve as browser runtime |
| `batuta-chromium` | Chromium CDP provider | Preserve as browser provider |
| `batuta-tools` | Browser actions and tool descriptors | Keep browser-specific |
| `batuta-mcp` | MCP server and embedded browser client | Evolve into capability-aware integration without coupling core APIs to MCP |
| `batuta-bom` | Maven dependency alignment | Consumer-facing BOM |

New desktop modules are introduced independently:

- `batuta-desktop-api`: platform-neutral desktop provider, session, application, window, control, input, observation and evidence contracts. It has no native OS dependencies.
- `batuta-desktop-runtime`: provider registry, explicit provider selection, session lifecycle ownership and capability consistency checks. It has no OS-specific dependencies.
- `batuta-desktop-testkit`: reusable provider contract tests and deterministic fixtures; test-only.
- `batuta-desktop-macos`: macOS-specific provider and diagnostics. It currently checks Apple Events Automation and native Accessibility trust separately; native UI discovery and interaction are not yet implemented.
- `batuta-desktop-windows`: Windows UI Automation provider (planned).
- `batuta-desktop-linux`: Linux accessibility/input provider (planned).
- `batuta-desktop-tools`: typed desktop operations and tool descriptors (planned).

A small `batuta-automation-api` may be introduced only for concepts proven to have the same semantics across browser and desktop. Candidate concepts include capability descriptors, execution metadata, cancellation/deadlines and evidence references. Browser pages and desktop windows remain separate domain concepts.

## API design rules

1. Do not create a universal action interface that erases browser/desktop semantics.
2. Keep browser and desktop session models domain-specific.
3. Share contracts only when lifecycle, meaning and guarantees are genuinely equivalent.
4. Keep provider-specific dependencies out of public API modules.
5. Discover capabilities at runtime; never assume every provider supports every operation.
6. Keep MCP and Andalus adapters outside the execution core.
7. Preserve existing public Java APIs while introducing new modules; use adapters and deprecation before any breaking rename.
8. Keep each module cohesive and avoid god classes, god registries and platform-specific conditionals in common code.

## Provider and capability model

Desktop providers advertise support such as accessibility-tree inspection, semantic control invocation, screenshots, keyboard input, pointer input, clipboard access and window management. Callers must be able to inspect those capabilities before invoking operations.

Desktop interaction prioritizes native accessibility APIs and semantic controls. Screenshot and coordinate-based interaction are fallbacks, not the primary abstraction. Browser interaction continues to use browser-native concepts such as pages, tabs, DOM and accessibility snapshots.

The macOS module must keep Apple Events Automation permission separate from the distinct Accessibility trust permission. The Automation probe uses an explicit System Events Apple Events request; the Accessibility probe reads `AXIsProcessTrusted` from ApplicationServices and does not request consent. Neither permission state may be inferred from the other. Permission probes are explicit operations and must not run during service discovery or class loading.

## Dependency selection

The BOM aligns versions; it does not install capabilities. Applications add only the modules they use:

- Browser-only: `batuta-bom` + `batuta-chromium` (and the existing API/runtime transitives).
- Desktop-only: `batuta-bom` + `batuta-desktop-api` + one platform provider.
- Combined: browser modules plus the desired desktop modules.
- MCP is optional and must not be a mandatory dependency of embedded Java applications.

JNA is scoped to `batuta-desktop-macos` for native framework access. It is not a dependency of shared APIs, runtime modules or browser-only selections.

## Security baseline

- Explicit application/domain allowlists and permission-scoped sessions.
- Isolated browser profiles and desktop execution sessions.
- Credential and secret isolation; never expose secrets in observations or logs.
- Approval gates for consequential operations such as sending, purchasing, deleting or submitting.
- Timeouts, cancellation, resource limits and auditable action outcomes.
- Evidence collection must be policy-controlled because screenshots and page contents may contain sensitive data.

## Migration sequence

1. Publish and document the Maven BOM without changing existing module APIs.
2. Correct repository documentation and establish architecture/compatibility tests.
3. Complete API contract tests and consumer examples for `batuta-desktop-api`.
4. Implement provider-neutral `batuta-desktop-runtime` and its lifecycle/registry contract tests.
5. Provide reusable `batuta-desktop-testkit` contract tests and deterministic fixtures for all providers.
6. Implement the macOS provider first, with platform-independent tests and provider fakes.
7. Add Windows and Linux providers independently.
8. Generalize MCP tool registration across capabilities while retaining existing browser tool names.
9. Add the Andalus integration adapter; keep orchestration out of Batuta.
10. Consider module/package renames only in a planned compatibility release.

## Non-goals

- Building an LLM planner or autonomous agent inside Batuta.
- Making desktop automation depend on a browser.
- Making browser automation depend on desktop APIs.
- Requiring a specific vision, OCR or function-calling model.
- Treating anti-detection or evasion as a product objective; automation is intended for authorized workflows, testing and user-directed tasks.
