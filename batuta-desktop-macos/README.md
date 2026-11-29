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

JNA is a dependency of this macOS provider only. It does not leak into the platform-
neutral desktop API/runtime or browser-only applications.

## Planned implementation sequence

1. Permission and environment diagnostics, keeping Automation and Accessibility trust distinct.
2. Application and window discovery through Accessibility APIs.
3. Accessibility tree traversal and semantic control operations.
4. Keyboard and pointer input.
5. Screenshot evidence as a policy-controlled fallback.

Native integration tests must run on macOS and remain separate from generic CI.
