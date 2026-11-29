# Batuta macOS Desktop Provider

The macOS module is the platform-specific home for Apple Events and Accessibility
integration. It depends on the platform-neutral desktop API and keeps JNA isolated
inside this optional provider module.

## Permission diagnostics

Two independent macOS privacy permissions are reported separately:

- `MacOsAutomationPermissionProbe` checks Apple Events Automation access to System Events. It may trigger the standard macOS Automation consent prompt.
- `MacOsAccessibilityTrustProbe` calls the native `AXIsProcessTrusted` API to read the current process's Accessibility trust state. It does not display a prompt, grant permission or modify TCC settings.

Both probes are explicit operations and are never invoked during class loading,
service discovery or provider registration. The Accessibility trust probe returns
`GRANTED`, `DENIED`, `UNAVAILABLE` or `UNKNOWN`; a missing native framework is
not misreported as a user denial. Raw native or AppleScript output is not exposed.

## Running application discovery

`MacOsRunningApplicationCatalog` lists running application instances through
AppKit's `NSWorkspace` API and maps them to the provider-neutral
`ApplicationDescriptor`. Instance identifiers combine the bundle identifier
(or a process fallback) with the process identifier, so multiple instances are
not collapsed into one entry.

This metadata query does not inspect windows or accessibility elements and does
not require Accessibility trust or Apple Events Automation consent. Window and
control discovery will be a separate operation and must check Accessibility trust
before querying the Accessibility API. A non-macOS invocation fails explicitly
rather than returning an empty list.

JNA is a dependency of this macOS provider only. It does not leak into the platform-
neutral desktop API/runtime or browser-only applications.

## Window discovery

`MacOsWindowCatalog` uses the macOS Accessibility API to enumerate an
application's top-level windows. It checks the current process's Accessibility
trust state before making native AX calls and raises
`MacOsAccessibilityAccessException` with the observed permission status when
access is not granted. It never requests consent or attempts to automate the
privacy dialog.

Window descriptors expose title, focused/minimized state and a provider-scoped
snapshot identifier. Bounds remain absent until AX position/size conversion is
implemented and validated. Window identifiers are explicitly snapshot-scoped;
callers must not persist them as durable identities across application changes
or sessions.

## Accessibility control catalog foundation

`MacOsControlCatalog` defines the provider-facing boundary for mapping a bounded
accessibility-tree snapshot into the existing platform-neutral
`ControlDescriptor`. It preserves semantic roles, labels, values and basic
interaction state without exposing native handles. The catalog checks
Accessibility trust before querying its source.

Each read requires explicit `MacOsAccessibilityTreeLimits`; defaults are 32
levels and 2,000 nodes, with hard upper bounds. Duplicate/blank native identifiers
and sources that exceed the node budget are rejected. Parent references are only
linked when the parent has already appeared in the depth-first result.

The default source now walks `AXChildren` in provider order using an explicit
depth-first traversal. It maps common AppKit accessibility roles and reads
available title/description/help, value, enabled, hidden and focused attributes.
Missing optional attributes remain absent/defaulted; API-disabled errors remain
explicit. Native references are retained while queued and released when the read
finishes, including exceptional exits.

The walker tracks visited native element addresses to avoid cycles and enforces
both depth and node budgets during enumeration (not only after building the
result). The catalog returns provider-neutral descriptors; geometry and actions
are not part of this discovery slice. Native AX behavior still requires validation
on a macOS host, including applications with unusual accessibility hierarchies.

## Planned implementation sequence

1. Permission and environment diagnostics, keeping Automation and Accessibility trust distinct.
2. Running application metadata discovery through `NSWorkspace`.
3. Window discovery through the Accessibility API, with explicit trust-state handling.
4. Bounded semantic accessibility-tree traversal and control catalog mapping.
5. Semantic control actions, then keyboard and pointer fallbacks.
6. Screenshot evidence as a policy-controlled fallback.

Native integration tests must run on macOS and remain separate from generic CI.
