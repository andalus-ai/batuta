package tech.kayys.batuta.mcp.transport;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import tech.kayys.batuta.mcp.handler.McpRequestHandler;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * MCP HTTP transport using the JDK's built-in {@link HttpServer} (zero extra deps).
 *
 * <h2>Endpoints</h2>
 * <ul>
 *   <li>{@code POST /mcp} — JSON-RPC 2.0 request/response (primary MCP endpoint)</li>
 *   <li>{@code GET /mcp/tools} — Convenience REST endpoint listing all tools as JSON</li>
 *   <li>{@code GET /health} — Returns 200 OK for liveness probes</li>
 * </ul>
 *
 * <h2>CORS</h2>
 * All responses include permissive CORS headers so browser-based agents
 * (e.g. a web UI) can call the server directly.
 */
public final class HttpTransport {

    private static final Logger LOG = Logger.getLogger(HttpTransport.class.getName());

    private final McpRequestHandler handler;
    private final ObjectMapper mapper;
    private final int port;

    public HttpTransport(McpRequestHandler handler, ObjectMapper mapper, int port) {
        this.handler = handler;
        this.mapper = mapper;
        this.port = port;
    }

    /**
     * Starts the HTTP server. Blocks the calling thread indefinitely.
     */
    public void start() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());

        // Primary MCP endpoint — POST /mcp
        server.createContext("/mcp", exchange -> {
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendCorsPreflightResponse(exchange);
                return;
            }
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, "text/plain", "Method Not Allowed");
                return;
            }
            try {
                String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                String response = handler.handle(body);
                String responseBody = response != null ? response : "{}";
                addCorsHeaders(exchange);
                sendResponse(exchange, 200, "application/json", responseBody);
            } catch (Exception e) {
                LOG.log(Level.WARNING, "Error handling MCP request", e);
                sendResponse(exchange, 500, "application/json",
                        "{\"jsonrpc\":\"2.0\",\"error\":{\"code\":-32603,\"message\":\"Internal error\"}}");
            }
        });

        // Convenience tools listing — GET /mcp/tools
        server.createContext("/mcp/tools", exchange -> {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, "text/plain", "Method Not Allowed");
                return;
            }
            String toolsJson = handler.handle("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}");
            addCorsHeaders(exchange);
            sendResponse(exchange, 200, "application/json", toolsJson != null ? toolsJson : "{}");
        });

        // Health check — GET /health
        server.createContext("/health", exchange -> {
            addCorsHeaders(exchange);
            sendResponse(exchange, 200, "application/json", "{\"status\":\"ok\",\"server\":\"batuta-mcp\"}");
        });

        server.start();
        LOG.info("[batuta-mcp] HTTP server listening on http://localhost:" + port + "/mcp");
        LOG.info("[batuta-mcp] Tools available at http://localhost:" + port + "/mcp/tools");

        // Block forever (server runs on virtual threads)
        Object lock = new Object();
        synchronized (lock) {
            try {
                lock.wait();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private static void sendResponse(HttpExchange exchange, int code, String contentType, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType + "; charset=utf-8");
        exchange.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static void sendCorsPreflightResponse(HttpExchange exchange) throws IOException {
        addCorsHeaders(exchange);
        exchange.sendResponseHeaders(204, -1);
    }

    private static void addCorsHeaders(HttpExchange exchange) {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, Authorization");
    }
}
