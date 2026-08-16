[![Publish to Maven Central](https://github.com/bhangun/batuta/actions/workflows/deploy-maven.yml/badge.svg)](https://github.com/bhangun/batuta/actions/workflows/deploy-maven.yml)  
[![Latest Release](https://img.shields.io/github/v/tag/bhangun/batuta?sort=semver)](https://github.com/bhangun/batuta/releases/latest)

# Batuta - Wayang Browser Agent

Batuta is a **Browser Automation Platform** that enables programmatic control over web browsers for AI coding agents. It provides a robust, latency-free framework for automating browser interactions, managing browser sessions, and exposing these capabilities via the standard Model Context Protocol (MCP) or directly as an Embedded Java API.

## Architecture

Batuta is split into highly modular, decoupled Maven components:

| Module | Responsibility |
|---|---|
| `batuta-api` | Pure contract module. Interfaces, DTOs (records), enums, and exception hierarchy. Zero third-party dependencies, zero implementation classes. |
| `batuta-runtime` | Provider-agnostic implementations of the session/context/page lifecycle plumbing (session store, expiration sweep, state machines). |
| `batuta-chromium` | The Chromium Provider. Connects to local Chrome/Chromium via Chrome DevTools Protocol (CDP) WebSocket, bypassing high-level wrappers like Puppeteer/Playwright for maximum stealth and lowest latency. |
| `batuta-tools` | The Java `BrowserAction` implementations (`NavigateAction`, `ClickAction`, etc.) and MCP Schema generators. |
| `batuta-mcp` | The MCP Server and Embedded Java API. Exposes all browser tools to agents over JSON-RPC 2.0 (`stdio` / `HTTP`) or in-memory map dispatch. |

## Quick Start

### 1. Embedded Java API (Lowest Latency)
If you are building a Java application and want to embed Batuta directly, use `batuta-mcp`. This bypasses all JSON-RPC serialization overhead.

**Strongly-typed Java API:**
```java
RuntimeEngine runtime = new ChromiumBrowserEngineFactory().launch(options);
ContextEngine context = runtime.newContext(options);
McpBrowserSession session = new McpBrowserSession(context.newPage());

// Compile-time safe, native Java method calls
session.navigate("https://example.com", Duration.ofSeconds(30));
session.click("a.more-info", Duration.ofSeconds(5));
String text = session.textContent("h1", Duration.ofSeconds(5));
```

**Dynamic Map API (Ideal for AI agent tool routing):**
```java
EmbeddedMcpClient client = new EmbeddedMcpClient(session);

// 1:1 mapping with MCP JSON-RPC schemas, but avoiding JSON serialization
client.executeTool("browser.goto", Map.of("url", "https://example.com"));
client.executeTool("browser.click", Map.of("selector", "a.more-info"));
```

### 2. Standalone MCP Server
You can launch Batuta as an external MCP server so any agent (Claude Desktop, Cursor, Gemini) can use it to browse the web.

**Build the Fat JAR:**
```bash
cd Modules/Batuta
mvn clean package -pl batuta-mcp -am
```

**Configure Claude Desktop (`claude_desktop_config.json`):**
```json
{
  "mcpServers": {
    "batuta": {
      "command": "java",
      "args": ["-jar", "/absolute/path/to/wayang-platform/Modules/Batuta/batuta-mcp/target/batuta-mcp-server.jar"]
    }
  }
}
```

**Run via HTTP/REST (For remote agents or debugging):**
```bash
java -jar batuta-mcp/target/batuta-mcp-server.jar --transport http --port 8765 --headed
```
Tools will be exposed at `POST http://localhost:8765/mcp`.

## Anti-Bot Stealth Features
Batuta was built from the ground up to prevent bot-detection algorithms from blocking your agent's work.
1. **No `navigator.webdriver`**: Injects emulation scripts on new document creation to mask bot signatures.
2. **Human Delays**: Native support for micro-delays (e.g. 50ms pauses during typing and clicking) to mimic human peripherals.
3. **Scroll into View**: Elements are seamlessly brought into the viewport using `DOM.scrollIntoViewIfNeeded` before interactions occur.
4. **Polling Readiness**: Interactions automatically wait for the DOM to render and for the target element to become interactable.

## Build

```bash
cd batuta-parent
mvn clean install
```
