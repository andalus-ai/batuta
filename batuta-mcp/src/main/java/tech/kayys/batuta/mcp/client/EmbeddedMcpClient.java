package tech.kayys.batuta.mcp.client;

import tech.kayys.batuta.mcp.session.McpBrowserSession;
import tech.kayys.batuta.runtime.spi.ContextEngine;

import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * An embedded, pure-Java MCP client that is the <strong>single source of truth</strong>
 * for browser tool dispatching.
 *
 * <p>Provides a dynamic, map-based {@link #executeTool(String, Map)} interface that
 * perfectly mirrors the MCP {@code tools/call} JSON-RPC schema, but without any JSON
 * serialisation overhead.
 *
 * <p>The {@link tech.kayys.batuta.mcp.handler.McpRequestHandler} delegates all tool
 * calls here, so whether a tool request arrives over stdio, HTTP, or is invoked directly
 * by an embedded Java application, it always travels the same execution path.
 *
 * <h2>Supported tools</h2>
 * <table border="1">
 * <tr><th>Tool name</th><th>Required args</th><th>Optional args</th><th>Returns</th></tr>
 * <tr><td>{@code browser.goto}</td><td>url</td><td>timeoutMs</td><td>final URL</td></tr>
 * <tr><td>{@code browser.click}</td><td>selector</td><td>timeoutMs</td><td>"clicked"</td></tr>
 * <tr><td>{@code browser.doubleClick}</td><td>selector</td><td>timeoutMs</td><td>"double-clicked"</td></tr>
 * <tr><td>{@code browser.type}</td><td>selector, text</td><td>timeoutMs</td><td>"filled"</td></tr>
 * <tr><td>{@code browser.hover}</td><td>selector</td><td>timeoutMs</td><td>"hovered"</td></tr>
 * <tr><td>{@code browser.scroll}</td><td>selector</td><td>timeoutMs</td><td>"scrolled into view"</td></tr>
 * <tr><td>{@code browser.wait}</td><td>selector</td><td>timeoutMs</td><td>"element visible"</td></tr>
 * <tr><td>{@code browser.pressKey}</td><td>key</td><td>selector, timeoutMs</td><td>"key pressed"</td></tr>
 * <tr><td>{@code browser.select}</td><td>selector, values</td><td>timeoutMs</td><td>"selected"</td></tr>
 * <tr><td>{@code browser.dragDrop}</td><td>source, target</td><td>timeoutMs</td><td>"dragged"</td></tr>
 * <tr><td>{@code browser.extract}</td><td>selector</td><td>timeoutMs</td><td>text content</td></tr>
 * <tr><td>{@code browser.evaluate}</td><td>expression</td><td></td><td>JS result string</td></tr>
 * <tr><td>{@code browser.content}</td><td></td><td></td><td>full page HTML</td></tr>
 * <tr><td>{@code browser.currentUrl}</td><td></td><td></td><td>current URL</td></tr>
 * <tr><td>{@code browser.title}</td><td></td><td></td><td>document title</td></tr>
 * <tr><td>{@code browser.screenshot}</td><td></td><td>fullPage (bool)</td><td>base64 PNG data URL</td></tr>
 * <tr><td>{@code browser.pdf}</td><td></td><td></td><td>base64 PDF data URL</td></tr>
 * <tr><td>{@code browser.tree}</td><td></td><td>maxDepth (int, default -1)</td><td>JSON accessibility tree</td></tr>
 * <tr><td>{@code browser.setDownload}</td><td>dir</td><td></td><td>"configured"</td></tr>
 * <tr><td>{@code browser.activeTab}</td><td></td><td></td><td>active tab targetId</td></tr>
 * <tr><td>{@code browser.tabs}</td><td></td><td></td><td>JSON array of tabs</td></tr>
 * <tr><td>{@code browser.newTab}</td><td></td><td>url</td><td>new tab targetId</td></tr>
 * <tr><td>{@code browser.switchTab}</td><td>targetId</td><td></td><td>"switched"</td></tr>
 * <tr><td>{@code browser.closeTab}</td><td>targetId</td><td></td><td>"closed"</td></tr>
 * </table>
 *
 * <p><strong>Example:</strong>
 * <pre>{@code
 * EmbeddedMcpClient client = new EmbeddedMcpClient(session);
 * client.executeTool("browser.goto", Map.of("url", "https://example.com"));
 * client.executeTool("browser.click", Map.of("selector", "button.submit"));
 * String tree = (String) client.executeTool("browser.tree", Map.of());
 * }</pre>
 */
public final class EmbeddedMcpClient {

    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(30);

    private final McpBrowserSession session;

    /**
     * Constructs the client backed by the given browser session.
     *
     * @param session the strongly-typed session wrapping the live browser page
     */
    public EmbeddedMcpClient(McpBrowserSession session) {
        this.session = session;
    }

    /**
     * Executes an MCP tool programmatically.
     *
     * <p>The tool name and argument keys are identical to those defined in the
     * JSON-RPC {@code tools/list} schema, so any agent logic that works over
     * HTTP/stdio will work identically when calling this method directly in Java.
     *
     * @param toolName the MCP tool name (e.g., {@code "browser.goto"})
     * @param args     the parameters for the tool; use {@code Map.of()} for no arguments
     * @return the result of the execution — typically a {@link String}, or
     *         {@code byte[]} for screenshot/PDF tools
     * @throws IllegalArgumentException  if a required argument is missing or the tool is unknown
     * @throws UnsupportedOperationException if the tool is not implemented by the current engine
     */
    public Object executeTool(String toolName, Map<String, Object> args) {
        Duration timeout = getTimeout(args);

        return switch (toolName) {

            // -- Navigation ---------------------------------------------------
            case "browser.goto" -> session.navigate(requireString(args, "url"), timeout);
            case "browser.currentUrl" -> session.currentUrl();
            case "browser.title" -> session.currentTitle();
            case "browser.content" -> session.content();

            // -- Element Interaction ------------------------------------------
            case "browser.click" -> {
                session.click(requireString(args, "selector"), timeout);
                yield "clicked";
            }
            case "browser.doubleClick" -> {
                session.doubleClick(requireString(args, "selector"), timeout);
                yield "double-clicked";
            }
            case "browser.type" -> {
                session.fill(requireString(args, "selector"), requireString(args, "text"), timeout);
                yield "filled";
            }
            case "browser.hover" -> {
                session.hover(requireString(args, "selector"), timeout);
                yield "hovered";
            }
            case "browser.scroll" -> {
                session.scrollIntoView(requireString(args, "selector"), timeout);
                yield "scrolled into view";
            }
            case "browser.wait" -> {
                session.waitForSelector(requireString(args, "selector"), timeout);
                yield "element visible";
            }
            case "browser.pressKey" -> {
                String selector = optionalString(args, "selector");
                session.pressKey(selector, requireString(args, "key"), timeout);
                yield "key pressed";
            }
            case "browser.select" -> {
                Object rawValues = args.get("values");
                List<String> values = rawValues instanceof List<?> list
                        ? list.stream().map(Object::toString).toList()
                        : List.of(requireString(args, "values"));
                session.selectOption(requireString(args, "selector"), values, timeout);
                yield "selected";
            }
            case "browser.dragDrop" -> {
                session.dragAndDrop(
                        requireString(args, "source"),
                        requireString(args, "target"), timeout);
                yield "dragged";
            }

            // -- Extraction ---------------------------------------------------
            case "browser.extract" -> session.textContent(requireString(args, "selector"), timeout);
            case "browser.evaluate" -> session.evaluate(requireString(args, "expression"));

            // -- Accessibility Tree -------------------------------------------
            case "browser.tree" -> {
                int depth = optionalInt(args, "maxDepth", -1);
                yield session.accessibilityTree(depth);
            }

            // -- Media --------------------------------------------------------
            case "browser.screenshot" -> {
                boolean fullPage = optionalBool(args, "fullPage", true);
                byte[] bytes = session.screenshot(fullPage);
                yield "data:image/png;base64," + Base64.getEncoder().encodeToString(bytes);
            }
            case "browser.pdf" -> {
                byte[] bytes = session.pdf();
                yield "data:application/pdf;base64," + Base64.getEncoder().encodeToString(bytes);
            }

            // -- Download / Upload --------------------------------------------
            case "browser.setDownload" -> {
                session.setDownloadBehavior(requireString(args, "dir"));
                yield "configured";
            }
            case "browser.upload" -> {
                Object rawPaths = args.get("paths");
                List<java.nio.file.Path> paths;
                if (rawPaths instanceof List<?> list) {
                    paths = list.stream().map(Object::toString).map(java.nio.file.Path::of).toList();
                } else {
                    paths = List.of(java.nio.file.Path.of(requireString(args, "paths")));
                }
                session.setInputFiles(requireString(args, "selector"), paths, timeout);
                yield "files set";
            }

            // -- Diagnostics --------------------------------------------------
            case "browser.console" -> {
                List<tech.kayys.batuta.runtime.spi.PageEngine.ConsoleMessage> msgs = session.consoleMessages();
                StringBuilder sb = new StringBuilder("[");
                for (int i = 0; i < msgs.size(); i++) {
                    tech.kayys.batuta.runtime.spi.PageEngine.ConsoleMessage m = msgs.get(i);
                    if (i > 0) sb.append(",");
                    sb.append("{\"type\":\"").append(m.type())
                      .append("\",\"text\":\"").append(m.text().replace("\"", "\\\"").replace("\n", "\\n"))
                      .append("\",\"url\":\"").append(m.url())
                      .append("\",\"line\":").append(m.line()).append("}");
                }
                sb.append("]");
                yield sb.toString();
            }
            case "browser.network" -> {
                List<tech.kayys.batuta.runtime.spi.PageEngine.NetworkRequest> reqs = session.networkRequests();
                StringBuilder sb = new StringBuilder("[");
                for (int i = 0; i < reqs.size(); i++) {
                    tech.kayys.batuta.runtime.spi.PageEngine.NetworkRequest r = reqs.get(i);
                    if (i > 0) sb.append(",");
                    sb.append("{\"method\":\"").append(r.method())
                      .append("\",\"url\":\"").append(r.url().replace("\"", "\\\""))
                      .append("\",\"status\":\"").append(r.status())
                      .append("\",\"type\":\"").append(r.type()).append("}");
                }
                sb.append("]");
                yield sb.toString();
            }

            // -- Tab Management -----------------------------------------------
            case "browser.activeTab" -> session.activeTabId();
            case "browser.tabs" -> {
                List<ContextEngine.TabInfo> tabs = session.listTabs();
                StringBuilder sb = new StringBuilder("[");
                boolean first = true;
                for (ContextEngine.TabInfo t : tabs) {
                    if (!first) sb.append(",");
                    sb.append("{\"targetId\":\"").append(t.targetId())
                      .append("\",\"url\":\"").append(t.url().replace("\"", "\\\""))
                      .append("\",\"title\":\"").append(t.title().replace("\"", "\\\""))
                      .append("\"}");
                    first = false;
                }
                sb.append("]");
                yield sb.toString();
            }
            case "browser.newTab" -> {
                String url = optionalString(args, "url");
                yield session.newTab(url == null ? "about:blank" : url);
            }
            case "browser.switchTab" -> {
                session.switchTab(requireString(args, "targetId"));
                yield "switched";
            }
            case "browser.closeTab" -> {
                session.closeTab(requireString(args, "targetId"));
                yield "closed";
            }

            default -> throw new IllegalArgumentException("Unknown tool: " + toolName);
        };
    }

    // -- Param helpers --------------------------------------------------------

    private static String requireString(Map<String, Object> args, String field) {
        Object val = args.get(field);
        if (val == null || val.toString().isBlank()) {
            throw new IllegalArgumentException("Missing required parameter: " + field);
        }
        return val.toString();
    }

    private static String optionalString(Map<String, Object> args, String field) {
        Object val = args.get(field);
        return val == null ? null : val.toString();
    }

    private static boolean optionalBool(Map<String, Object> args, String field, boolean defaultVal) {
        Object val = args.get(field);
        if (val instanceof Boolean b) return b;
        if (val instanceof String s) return Boolean.parseBoolean(s);
        return defaultVal;
    }

    private static int optionalInt(Map<String, Object> args, String field, int defaultVal) {
        Object val = args.get(field);
        if (val instanceof Number n) return n.intValue();
        if (val instanceof String s) {
            try { return Integer.parseInt(s); } catch (NumberFormatException ignored) {}
        }
        return defaultVal;
    }

    private static Duration getTimeout(Map<String, Object> args) {
        Object timeoutMs = args.get("timeoutMs");
        if (timeoutMs instanceof Number n && n.longValue() > 0) {
            return Duration.ofMillis(n.longValue());
        }
        if (timeoutMs instanceof String s) {
            try {
                long parsed = Long.parseLong(s);
                if (parsed > 0) return Duration.ofMillis(parsed);
            } catch (NumberFormatException ignored) {}
        }
        return DEFAULT_TIMEOUT;
    }
}
