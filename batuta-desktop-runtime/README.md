# Batuta Desktop Runtime

Provider-neutral runtime coordination for desktop automation.

## Responsibilities

- Register platform providers explicitly or discover them through Java `ServiceLoader`.
- Resolve a provider by its stable ID; never guess when more than one provider is installed.
- Open desktop sessions using the desktop API's immutable session options.
- Own sessions opened through the runtime and close them when the runtime closes.
- Enforce idempotent session close and reject access after close.
- Verify that session capabilities are a subset of the provider's declared capabilities.

## Non-responsibilities

- Native accessibility, input injection, screenshots or clipboard implementation.
- OS detection and platform-specific policy.
- Agent planning, approvals or workflow orchestration (owned by Andalus).
- Browser pages, tabs, DOM or browser session lifecycle.

## Usage

```java
DesktopProviderRegistry registry = DesktopProviderRegistry.load();
try (DesktopRuntime runtime = new DesktopRuntime(registry)) {
    try (DesktopSession session =
                 runtime.openSession("macos-accessibility", DesktopSessionOptions.defaults())) {
        if (session.capabilities().supports(DesktopFeature.ACCESSIBILITY_TREE)) {
            // Use the semantic desktop API.
        }
    }
}
```

The module depends only on `batuta-desktop-api` and has no native OS dependencies.
