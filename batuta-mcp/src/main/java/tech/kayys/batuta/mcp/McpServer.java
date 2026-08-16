package tech.kayys.batuta.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import tech.kayys.batuta.api.options.BrowserOptions;
import tech.kayys.batuta.api.options.BrowserType;
import tech.kayys.batuta.api.options.LaunchMode;
import tech.kayys.batuta.chromium.ChromiumBrowserEngineFactory;
import tech.kayys.batuta.mcp.client.EmbeddedMcpClient;
import tech.kayys.batuta.mcp.handler.McpRequestHandler;
import tech.kayys.batuta.mcp.session.McpBrowserSession;
import tech.kayys.batuta.mcp.transport.HttpTransport;
import tech.kayys.batuta.mcp.transport.StdioTransport;
import tech.kayys.batuta.runtime.spi.ContextEngine;
import tech.kayys.batuta.runtime.spi.PageEngine;
import tech.kayys.batuta.runtime.spi.RuntimeEngine;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Entry point for the Batuta MCP Server.
 *
 * <p>Launches a Chrome browser instance and exposes all Batuta browser tools
 * as MCP (Model Context Protocol) tools that any AI coding agent can call.
 *
 * <h2>Usage</h2>
 * <pre>
 *   # stdio transport (default) — for Claude Desktop, Cursor, etc.
 *   java -jar batuta-mcp-server.jar
 *
 *   # HTTP+SSE transport — for browser-based or remote agents
 *   java -jar batuta-mcp-server.jar --transport http --port 8765
 *
 *   # Headed mode (visible browser window)
 *   java -jar batuta-mcp-server.jar --headed
 * </pre>
 *
 * <h2>Claude Desktop configuration</h2>
 * <pre>
 * {
 *   "mcpServers": {
 *     "batuta": {
 *       "command": "java",
 *       "args": ["-jar", "/path/to/batuta-mcp-server.jar"]
 *     }
 *   }
 * }
 * </pre>
 */
public final class McpServer {

    private static final Logger LOG = Logger.getLogger(McpServer.class.getName());

    public static void main(String[] args) throws Exception {
        List<String> argList = Arrays.asList(args);

        // -- Parse args -------------------------------------------------------
        String transport = "stdio";
        int port = 8765;
        boolean headed = false;
        String executablePath = null;

        for (int i = 0; i < argList.size(); i++) {
            switch (argList.get(i)) {
                case "--transport" -> {
                    if (i + 1 < argList.size()) transport = argList.get(++i);
                }
                case "--port" -> {
                    if (i + 1 < argList.size()) port = Integer.parseInt(argList.get(++i));
                }
                case "--executable" -> {
                    if (i + 1 < argList.size()) executablePath = argList.get(++i);
                }
                case "--headed" -> headed = true;
            }
        }

        // -- Launch browser ---------------------------------------------------
        BrowserOptions.Builder builder = BrowserOptions.builder(BrowserType.CHROMIUM)
                .launchMode(headed ? LaunchMode.HEADED : LaunchMode.HEADLESS)
                .navigationTimeout(Duration.ofSeconds(30));
        
        if (executablePath != null) {
            builder.executablePath(executablePath);
        } else if (System.getProperty("os.name").toLowerCase().contains("mac")) {
            // Fallback for macOS where Google Chrome is installed instead of Chromium
            builder.executablePath("/Applications/Google Chrome.app/Contents/MacOS/Google Chrome");
        }

        BrowserOptions options = builder.build();

        LOG.info("[batuta-mcp] Starting browser (" + (headed ? "headed" : "headless") + ")...");
        RuntimeEngine runtime = new ChromiumBrowserEngineFactory().launch(options);
        ContextEngine context = runtime.newContext(options);
        PageEngine page = context.newPage();

        McpBrowserSession browserSession = new McpBrowserSession(context, page);
        EmbeddedMcpClient embeddedClient = new EmbeddedMcpClient(browserSession);
        ObjectMapper mapper = new ObjectMapper();
        McpRequestHandler handler = new McpRequestHandler(embeddedClient, mapper);

        // -- Shutdown hook ----------------------------------------------------
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            LOG.info("[batuta-mcp] Shutting down...");
            try { page.close(); } catch (Exception ignored) {}
            try { context.close(); } catch (Exception ignored) {}
            try { runtime.shutdown(); } catch (Exception ignored) {}
        }));

        // -- Start transport --------------------------------------------------
        if ("http".equalsIgnoreCase(transport)) {
            LOG.info("[batuta-mcp] Starting HTTP transport on port " + port);
            new HttpTransport(handler, mapper, port).start();
        } else {
            LOG.info("[batuta-mcp] Starting stdio transport");
            new StdioTransport(handler, mapper).start(); // blocks until stdin closes
        }
    }

    private McpServer() {}
}
