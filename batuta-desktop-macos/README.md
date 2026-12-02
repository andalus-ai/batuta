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
not require Accessibility trust or Apple Events Automation consent. Before using
a previously discovered process identifier for window/control work, the session
re-queries `NSWorkspace` and verifies the same PID still maps to the expected
bundle identity and, when available, executable path. Missing, ambiguous or
changed instances fail closed; a recycled PID is never accepted on PID equality
alone. Window and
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

Window descriptors expose title, focused/minimized state, bounds when available,
and a provider-scoped identifier. The provider reads the application-supplied
`AXIdentifier` attribute when present and unique within the current window list;
missing or duplicate values fall back to a list-position identifier. Therefore
identifiers remain snapshot-scoped and are not durable native identities. They
must never authorize pointer dispatch by themselves or be persisted across
application changes/sessions. The session adapter now resolves an existing
window descriptor against a fresh AX window list before reading its controls or
performing a semantic control action. The internal `MacOsResolvedWindow` value
keeps the fresh list index and its `MacOsWindowSnapshot` together, including
current bounds, minimized state and focus state. Future coordinate-input code
must consume this single fresh result; it must not combine a newly resolved index
with geometry cached in the original `WindowDescriptor`. It accepts only a unique, nonblank
application-supplied AXIdentifier for this resolution; windows that only have a
positional fallback remain discoverable but fail closed for subsequent operations.
This prevents a reordered window list from silently redirecting an old window
handle to a different window. It does not turn AXIdentifier into a durable native
handle. A future input adapter must retain and revalidate the actual Accessibility
window reference, failing closed when that reference is stale or unavailable.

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
result). The catalog returns provider-neutral descriptors; geometry remains absent until
AX position/size conversion is validated. Native AX behavior still requires
validation on a macOS host, including applications with unusual accessibility
hierarchies.

For session-backed reads, the window is resolved from a fresh `AXWindows`
enumeration by its unique application-provided `AXIdentifier`. The window-list
index is retained only to scope provider-neutral control descriptor IDs; it is
not used to select the native AXUIElement. Missing or duplicate identifiers fail
closed before tree traversal. The same identity is passed through initial
control-handle validation and every subsequent tree re-read, avoiding a
time-of-check/time-of-use gap where a reordered list could redirect a read to a
different window. The legacy index-only source method remains for compatibility
with isolated provider tests and callers that do not have a stable window
identity; the macOS session path uses the identity-bound overload.

## Semantic control actions

`MacOsControlCatalog.control(pid, windowIndex, descriptor)` creates a handle that
implements the existing provider-neutral `DesktopControl` contract: `focus`,
`invoke` (`AXPress`) and textual `setValue` (`AXValue`). The handle accepts only
control identifiers produced for the same process/window snapshot. It checks
Accessibility trust again before each action and refuses disabled controls.

The session re-resolves the parent window's unique AXIdentifier against the
latest window list before each tree read and each semantic action. The bounded
tree walker also captures each element's application-provided AXIdentifier when
available. A semantic control handle can be created only when its target has a
nonblank AXIdentifier that is unique within the current window tree; controls
without one, or with a duplicated value, remain discoverable but are not actionable.

Before dispatch, the catalog reads a fresh bounded tree and checks the original
child path, semantic role/name and unique AXIdentifier. The session passes the
window's unique app-provided AXIdentifier into the semantic handle. At the native
action boundary, the adapter enumerates a fresh AXWindows array and resolves that
exact window identifier, rejecting missing or duplicate matches; the previous
window-list index is never used to authorize the target. It then resolves the
child path within that window and reads AXIdentifier from the exact child
AXUIElement immediately before performing focus, press or value assignment. It
refuses missing or changed identifiers. This remains safe if the application
reorders its window list between the catalog check and native dispatch. It also
lets applications expose distinct controls with the same role and accessible
name without relying on those labels as unique identity. Native AX handles are
never retained by public control objects.

AXIdentifier remains an application-provided identifier, not a guaranteed durable
native handle. Applications may change or reuse it, and the Accessibility API
does not provide an atomic compare-and-act operation. The provider therefore
revalidates it at the action boundary and fails closed on missing, changed or
ambiguous values. Unsupported AX operations surface as provider errors; there is
no implicit keyboard or pointer fallback. Native behavior still requires live
macOS validation. Generic CI includes injected CoreFoundation/Accessibility API fakes for both tree reads and action dispatch. Tree tests cover window-list reordering and fail-closed behavior for missing or duplicate window identifiers; action tests cover successful resolution, changed or missing control AXIdentifier rejection, and invalid-path rejection before native dispatch. These tests verify adapter control flow and resource boundaries; they do not replace live macOS validation.

## Planned implementation sequence

1. Permission and environment diagnostics, keeping Automation and Accessibility trust distinct.
2. Running application metadata discovery through `NSWorkspace`.
3. Window discovery through the Accessibility API, with explicit trust-state handling.
4. Bounded semantic accessibility-tree traversal and control catalog mapping.
5. Semantic focus, invoke and text-value actions through `DesktopControl`.
6. Keyboard and pointer input as separately advertised fallback capabilities, only when the native dispatch mechanism can enforce the requested target scope. The macOS provider does not advertise either capability yet; a process-targeted event alone is not proof of a specific top-level window target.
7. Screenshot evidence as a policy-controlled fallback.

Native integration tests must run on macOS and remain separate from generic CI.


## Provider and desktop-session integration

`MacOsDesktopProvider` registers as provider ID `macos` and exposes the
existing `DesktopProvider` / `DesktopSession` contracts. Sessions connect
running-application discovery to per-application windows, bounded accessibility
trees and semantic `DesktopControl` handles. The declared capabilities are
limited to application discovery, window discovery, accessibility trees,
semantic control actions and textual control values. Keyboard, pointer,
screenshots, clipboard, launch and activation are not advertised or silently
emulated.

Opening a session requires a non-empty `DesktopSessionOptions.allowedApplicationIds`
allowlist. Entries may be an exact running-instance ID (for example
`com.example.editor:412`) or a bundle identifier (for example
`com.example.editor`) to allow matching instances. Process-fallback identities
must be listed exactly; the generic value `process` never grants access to all
fallback processes. An empty allowlist denies access rather than exposing every
running application.

Window/control operations continue to perform their own Accessibility trust
checks. This session adapter does not imply that Automation permission is
granted, and it does not add launch, activation, screenshot or input behavior.
Native session behavior still requires live macOS host validation.

## Window geometry

Window discovery reads the Accessibility `AXPosition` and `AXSize` values and
maps valid `AXValue` CGPoint/CGSize pairs into provider-neutral
`ScreenRectangle` logical desktop coordinates. Position and size must both be
available and finite, and all values must fit the API's integer coordinate range.
Negative screen origins are preserved for displays arranged left of or above the
primary display. Invalid, unsupported or missing values leave bounds absent.

These bounds are discovery metadata, not an authorization grant. Any future
coordinate input must re-resolve the selected window and validate the requested
point against current bounds immediately before dispatch. Native AX geometry and
coordinate-space behavior still require live validation on macOS, including
multi-display and mixed-DPI configurations.
