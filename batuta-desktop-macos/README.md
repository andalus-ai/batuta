# Batuta macOS Desktop Provider

The macOS module is the platform-specific home for Apple Events and Accessibility
integration. It depends on the platform-neutral desktop API and does not add native
dependencies to API or runtime consumers.

## Current slice: Automation permission diagnostics

`MacOsAutomationPermissionProbe` performs an explicit, bounded Apple Events check
against System Events. It may trigger the standard macOS Automation consent prompt,
so it is never invoked during class loading, service discovery or provider registration.

**Important:** Apple Events Automation permission and macOS Accessibility trust are
separate TCC permissions. This probe checks only Automation permission; it does not
claim to verify Accessibility trust. The next native integration slice will add a
separate, accurate Accessibility trust check.

The result distinguishes granted, denied, unavailable and unknown. Raw process output
is not returned to callers or logged. The probe does not modify TCC permissions or
attempt to bypass operating-system consent.

## Planned implementation sequence

1. Permission and environment diagnostics, keeping Automation and Accessibility trust distinct.
2. Application and window discovery through Accessibility APIs.
3. Accessibility tree traversal and semantic control operations.
4. Keyboard and pointer input.
5. Screenshot evidence as a policy-controlled fallback.

Native integration tests must run on macOS and remain separate from generic CI.
