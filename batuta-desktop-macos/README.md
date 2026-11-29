# Batuta macOS Desktop Provider

The macOS provider is the platform-specific home for Apple Accessibility integration.
It depends on the platform-neutral desktop API and does not add native dependencies
to API or runtime consumers.

## Current slice: permission diagnostics

`MacOsAccessibilityPermissionProbe` performs an explicit, bounded check against
System Events. It is deliberately not invoked during class loading, service discovery,
or provider registration because macOS may display a consent prompt.

The result distinguishes granted, denied, unavailable and unknown. Raw process output
is not returned to callers or logged. The probe does not modify TCC permissions or
attempt to bypass operating-system consent.

## Planned implementation sequence

1. Permission and environment diagnostics.
2. Application and window discovery through Accessibility APIs.
3. Accessibility tree traversal and semantic control operations.
4. Keyboard and pointer input.
5. Screenshot evidence as a policy-controlled fallback.

Native integration tests must run on macOS and remain separate from generic CI.
