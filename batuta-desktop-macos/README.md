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

## Planned implementation sequence

1. Permission and environment diagnostics, keeping Automation and Accessibility trust distinct.
2. Running application metadata discovery through `NSWorkspace`.
3. Window discovery through the Accessibility API, with explicit trust-state handling.
4. Accessibility tree traversal and semantic control operations.
5. Keyboard and pointer input.
6. Screenshot evidence as a policy-controlled fallback.

Native integration tests must run on macOS and remain separate from generic CI.
