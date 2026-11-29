[![Publish](https://github.com/andalus-ai/batuta/actions/workflows/deploy-maven.yml/badge.svg)](https://github.com/andalus-ai/batuta/actions/workflows/deploy-maven.yml)
[![Latest Release](https://img.shields.io/github/v/tag/andalus-ai/batuta?sort=semver)](https://github.com/andalus-ai/batuta/releases/latest)

# Batuta — Java Automation Platform

Batuta is a modular Java automation platform for **browser and desktop automation**. It provides typed Java APIs, execution runtimes, replaceable providers and optional integrations such as the Model Context Protocol (MCP).

Batuta is an automation execution platform, not an autonomous agent orchestrator. It can be embedded in ordinary Java applications or used by agent frameworks such as Andalus.

> **Current implementation status:** browser automation is implemented through the existing Chromium/CDP modules. Desktop API contracts and provider-neutral runtime are implemented. The macOS module has separate Apple Events Automation and native Accessibility trust diagnostics; native application/window discovery and interaction remain in progress.

## Architecture

Batuta is organized around independently selectable automation capabilities:

| Capability / module | Responsibility | Status |
|---|---|---|
| `batuta-bom` | Maven dependency alignment for Batuta modules | Initial module |
| `batuta-api` | Existing browser contracts and DTOs | Implemented |
| `batuta-runtime` | Browser session/context/page lifecycle | Implemented |
| `batuta-chromium` | Chromium provider using the Chrome DevTools Protocol (CDP) | Implemented |
| `batuta-tools` | Typed browser actions and tool descriptors | Implemented |
| `batuta-mcp` | MCP server and embedded browser tool client | Implemented |
| `batuta-desktop-api` | Platform-neutral desktop sessions, applications, windows, accessibility controls, input and provider SPI | Implemented |
| `batuta-desktop-runtime` | Desktop provider registry and session lifecycle | Implemented |
| `batuta-desktop-testkit` | Reusable desktop provider contract tests and fixtures | In progress |
| `batuta-desktop-macos` | macOS permission diagnostics and native provider | Automation and Accessibility trust diagnostics implemented; native UI provider in progress |
| `batuta-desktop-windows` | Windows UI Automation provider | Planned |
| `batuta-desktop-linux` | Linux accessibility and interaction provider | Planned |

Browser and desktop APIs remain domain-specific. Only genuinely equivalent concepts—such as capability descriptors, execution metadata, cancellation and evidence references—may be shared. A browser page is not a desktop window, and the public API should preserve that distinction.

See [the automation platform architecture](docs/architecture/batuta-automation-platform.md) for module boundaries, security principles and the migration sequence.

## Dependency selection

Import the BOM to align Batuta module versions. The BOM does not install every capability; applications choose the modules they need.

**Maven:**

```xml
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>tech.kayys.batuta</groupId>
      <artifactId>batuta-bom</artifactId>
      <version>0.1.1</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>

<dependencies>
  <dependency>
    <groupId>tech.kayys.batuta</groupId>
    <artifactId>batuta-chromium</artifactId>
  </dependency>
</dependencies>
```

The desktop API is aligned through the BOM. macOS-specific code is isolated in `batuta-desktop-macos`; browser-only applications do not need that module or native desktop dependencies.

## Embedded Java API

The existing embedded API remains available. It allows applications to invoke browser operations directly without routing calls through an MCP transport.

```java
RuntimeEngine runtime = new ChromiumBrowserEngineFactory().launch(options);
ContextEngine context = runtime.newContext(options);
McpBrowserSession session = new McpBrowserSession(context.newPage());

session.navigate("https://example.com", Duration.ofSeconds(30));
session.click("a.more-info", Duration.ofSeconds(5));
String text = session.textContent("h1", Duration.ofSeconds(5));
```

## MCP server

Batuta can also expose browser tools to external agents over MCP.

Build from the repository root:

```bash
mvn clean package -pl batuta-mcp -am
```

The shaded server artifact is produced by the `batuta-mcp` module. See that module's documentation for transport configuration and runtime options.

## Automation principles

- Prefer semantic browser locators and native desktop accessibility APIs over coordinate-based interaction.
- Use screenshots and visual interaction as explicit capabilities and fallbacks.
- Discover provider capabilities instead of assuming universal feature support.
- Keep browser and desktop providers optional and independently installable.
- Apply permission scopes, isolation, timeouts, cancellation and auditable outcomes.
- Design for authorized automation, testing and user-directed workflows.

## Build

The repository is a Maven multi-module project:

```bash
mvn clean verify
```

The current compiler baseline is Java 21. Platform-specific desktop providers document their supported operating systems and runtime prerequisites independently.

## Desktop runtime

The provider-neutral `batuta-desktop-runtime` module coordinates desktop providers and owns sessions opened through the runtime. Providers can be registered explicitly or discovered with Java `ServiceLoader`.

```java
var runtime = new DesktopRuntime(DesktopProviderRegistry.load());
try (runtime) {
    try (var session = runtime.openSession("provider-id", DesktopSessionOptions.defaults())) {
        var capabilities = session.capabilities();
        // Inspect capabilities before invoking optional desktop operations.
    }
}
```

Provider IDs are explicit; the runtime does not guess which provider should be selected. The runtime closes all sessions it owns when it is closed. Platform-specific interaction remains in provider modules.

## macOS permission diagnostics

The macOS provider checks Apple Events Automation through System Events and Accessibility trust through the native `AXIsProcessTrusted` API. These are separate macOS privacy permissions. The Accessibility query does not display a consent prompt or modify TCC settings. Both checks are explicit operations and are never run during provider discovery or class loading.

## Desktop provider testing

Platform providers can reuse `batuta-desktop-testkit` in test scope. Extend `DesktopProviderContractTest` with the provider under test to validate provider metadata, session creation, capability declarations and optional-operation consistency. Use `FakeDesktopSession` for deterministic runtime and provider unit tests. Native integration tests remain platform-tagged and are not required on generic CI workers.
