package tech.kayys.batuta.mcp.handler;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import tech.kayys.batuta.mcp.client.EmbeddedMcpClient;
import tech.kayys.batuta.tools.actions.ActionRegistry;
import tech.kayys.batuta.tools.mcp.McpToolDescriptor;
import tech.kayys.batuta.tools.mcp.McpToolDescriptorGenerator;

import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Transport-agnostic JSON-RPC 2.0 dispatcher that implements the
 * <a href="https://spec.modelcontextprotocol.io/specification/2024-11-05/">
 * MCP 2024-11-05 specification</a>.
 *
 * <h2>Implemented methods</h2>
 * <ul>
 *   <li>{@code initialize} — capability negotiation handshake</li>
 *   <li>{@code notifications/initialized} — client-ready notification (fire-and-forget)</li>
 *   <li>{@code ping} — liveness check</li>
 *   <li>{@code tools/list} — enumerate all browser tools with JSON Schema descriptors</li>
 *   <li>{@code tools/call} — execute a browser tool by name</li>
 *   <li>{@code prompts/list} — returns empty list (no prompts defined)</li>
 *   <li>{@code resources/list} — returns empty list (no resources defined)</li>
 * </ul>
 *
 * <h2>Error handling</h2>
 * <ul>
 *   <li>JSON-RPC protocol errors ({@code -32700} parse, {@code -32600} invalid request,
 *       {@code -32601} method not found, {@code -32602} invalid params)
 *       are returned as JSON-RPC {@code error} responses.</li>
 *   <li>Tool execution failures are returned as a JSON-RPC {@code result} with
 *       {@code isError: true} and a text content item — per MCP spec §6.3.</li>
 * </ul>
 *
 * <h2>Thread safety</h2>
 * <p>Instances are immutable after construction. The {@link EmbeddedMcpClient}
 * delegates to {@link tech.kayys.batuta.mcp.session.McpBrowserSession}, which is
 * <em>not</em> thread-safe (one session per browser tab). Callers must ensure
 * that concurrent requests are serialized at the transport layer.</p>
 */
public final class McpRequestHandler {

    private static final Logger LOG = Logger.getLogger(McpRequestHandler.class.getName());

    /** MCP specification version this server declares during initialize. */
    public static final String PROTOCOL_VERSION = "2024-11-05";

    private static final String SERVER_NAME    = "batuta";
    private static final String SERVER_VERSION = "1.0.0";

    private final EmbeddedMcpClient client;
    private final ObjectMapper      mapper;
    private final List<McpToolDescriptor> tools;

    /**
     * Constructs the handler.
     *
     * @param client the embedded tool executor (single source of truth for dispatch)
     * @param mapper a shared Jackson {@link ObjectMapper}
     */
    public McpRequestHandler(EmbeddedMcpClient client, ObjectMapper mapper) {
        this.client = client;
        this.mapper = mapper;
        this.tools  = McpToolDescriptorGenerator.generateAll(ActionRegistry.ALL);
    }

    // -- Public API -----------------------------------------------------------

    /**
     * Processes a raw JSON-RPC 2.0 request string and returns the serialised
     * response string (or {@code null} for fire-and-forget notifications).
     *
     * <p>Never throws — all errors are encoded as JSON-RPC error responses.
     *
     * @param requestJson the raw JSON-RPC 2.0 request body
     * @return serialised JSON-RPC 2.0 response, or {@code null} for notifications
     */
    public String handle(String requestJson) {
        JsonNode id = null;
        try {
            JsonNode req = mapper.readTree(requestJson);

            // JSON-RPC 2.0 §4: must have "jsonrpc":"2.0"
            if (!req.path("jsonrpc").asText("").equals("2.0")) {
                return errorResponse(null, -32600, "Invalid Request: missing jsonrpc:\"2.0\"");
            }

            String method = req.path("method").asText("");
            if (method.isBlank()) {
                return errorResponse(null, -32600, "Invalid Request: missing method");
            }

            id = req.get("id");
            JsonNode params = req.path("params");

            // Notifications (no id field): process but return null per JSON-RPC spec
            boolean isNotification = (id == null);

            String response = switch (method) {
                case "initialize"               -> handleInitialize(id, params);
                case "notifications/initialized"-> null;   // fire-and-forget ACK
                case "ping"                     -> handlePing(id);
                case "tools/list"               -> handleToolsList(id, params);
                case "tools/call"               -> handleToolCall(id, params);
                case "prompts/list"             -> handleEmptyList(id, "prompts");
                case "resources/list"           -> handleEmptyList(id, "resources");
                default -> {
                    if (isNotification) {
                        yield null; // Unknown notifications are silently ignored per spec
                    }
                    yield errorResponse(id, -32601, "Method not found: " + method);
                }
            };

            return response;

        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            LOG.log(Level.WARNING, "Failed to parse MCP request as JSON", e);
            return errorResponse(null, -32700, "Parse error: " + e.getOriginalMessage());
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Unexpected error processing MCP request", e);
            return errorResponse(id, -32603, "Internal error: " + e.getMessage());
        }
    }

    // -- MCP method handlers --------------------------------------------------

    /**
     * Handles {@code initialize}: declares the server's protocol version and
     * capability set to the connecting client.
     *
     * <p>Per MCP spec §4.1, the server must echo back a {@code protocolVersion}
     * that is ≤ the version requested by the client (or exactly what the server
     * supports if the client's version is unknown). We always return
     * {@value #PROTOCOL_VERSION}.
     */
    private String handleInitialize(JsonNode id, JsonNode params) {
        // Log client info for diagnostics
        JsonNode clientInfo = params.path("clientInfo");
        if (!clientInfo.isMissingNode()) {
            LOG.info("[batuta-mcp] Client connecting: " + clientInfo.path("name").asText("unknown")
                    + " v" + clientInfo.path("version").asText("?"));
        }

        ObjectNode result = mapper.createObjectNode();
        result.put("protocolVersion", PROTOCOL_VERSION);

        // Capabilities: advertise tools support, no prompts/resources
        ObjectNode capabilities = mapper.createObjectNode();
        ObjectNode toolsCap = mapper.createObjectNode();
        // listChanged: false — we don't send notifications/tools/list_changed
        toolsCap.put("listChanged", false);
        capabilities.set("tools", toolsCap);
        // Declare empty prompts and resources capabilities so clients don't need to probe
        capabilities.set("prompts",   mapper.createObjectNode().put("listChanged", false));
        capabilities.set("resources", mapper.createObjectNode().put("listChanged", false));
        result.set("capabilities", capabilities);

        ObjectNode serverInfo = mapper.createObjectNode();
        serverInfo.put("name",    SERVER_NAME);
        serverInfo.put("version", SERVER_VERSION);
        result.set("serverInfo", serverInfo);

        // Optional: include instructions for the agent
        result.put("instructions",
                "You are connected to the Batuta Browser Agent. " +
                "Use browser.tree to understand page structure (token-efficient), " +
                "then browser.click/browser.type/browser.goto to interact. " +
                "Use browser.screenshot to visually verify state when needed.");

        return successResponse(id, result);
    }

    /**
     * Handles {@code tools/list}: returns all tool descriptors with their JSON Schema.
     *
     * <p>Supports cursor-based pagination per MCP spec §6.1: if a {@code cursor}
     * parameter is provided, it is treated as a base-10 integer offset into the
     * tools list. The response includes a {@code nextCursor} if more items follow.
     */
    private String handleToolsList(JsonNode id, JsonNode params) {
        // Pagination: cursor is an opaque string encoding the start offset
        int offset    = 0;
        int pageSize  = 50; // configurable default
        String cursorStr = params.path("cursor").asText(null);
        if (cursorStr != null) {
            try { offset = Integer.parseInt(cursorStr); } catch (NumberFormatException ignored) {}
        }

        int end  = Math.min(offset + pageSize, tools.size());
        List<McpToolDescriptor> page = tools.subList(Math.min(offset, tools.size()), end);

        ArrayNode toolsArray = mapper.createArrayNode();
        for (McpToolDescriptor tool : page) {
            ObjectNode toolNode = mapper.createObjectNode();
            toolNode.put("name",        tool.name());
            toolNode.put("description", tool.description());
            try {
                toolNode.set("inputSchema", mapper.readTree(tool.inputSchemaJson()));
            } catch (Exception e) {
                // Fallback: empty schema — still valid per JSON Schema spec
                ObjectNode emptySchema = mapper.createObjectNode();
                emptySchema.put("type", "object");
                emptySchema.set("properties", mapper.createObjectNode());
                toolNode.set("inputSchema", emptySchema);
            }
            toolsArray.add(toolNode);
        }

        ObjectNode result = mapper.createObjectNode();
        result.set("tools", toolsArray);

        // Only emit nextCursor if there are more pages
        if (end < tools.size()) {
            result.put("nextCursor", String.valueOf(end));
        }

        return successResponse(id, result);
    }

    /**
     * Handles {@code tools/call}: executes a browser tool by name.
     *
     * <p>Per MCP spec §6.3:
     * <ul>
     *   <li>Successful results are returned as {@code result.content} array with
     *       {@code isError: false}.</li>
     *   <li>Tool-level errors (e.g. element not found, navigation failure) are
     *       returned as {@code result.content} with {@code isError: true} — they
     *       are <em>not</em> JSON-RPC {@code error} responses.</li>
     *   <li>Protocol errors (missing tool name, unknown tool) are JSON-RPC errors.</li>
     * </ul>
     */
    private String handleToolCall(JsonNode id, JsonNode params) {
        // -- Validate required fields -----------------------------------------
        String toolName = params.path("name").asText("");
        if (toolName.isBlank()) {
            return errorResponse(id, -32602, "Invalid params: missing required field 'name'");
        }
        JsonNode arguments = params.path("arguments");

        // -- Dispatch ---------------------------------------------------------
        try {
            Map<String, Object> argsMap = arguments.isNull() || arguments.isMissingNode()
                    ? Map.of()
                    : mapper.convertValue(arguments, new TypeReference<Map<String, Object>>() {});

            Object resultObj   = client.executeTool(toolName, argsMap);
            String resultText  = resultObj != null ? resultObj.toString() : "OK";

            return successResponse(id, buildToolResult(resultText, false));

        } catch (IllegalArgumentException e) {
            // Unknown tool name or missing required param — protocol-level error
            if (e.getMessage() != null && e.getMessage().startsWith("Unknown tool:")) {
                return errorResponse(id, -32602, "Unknown tool: " + toolName);
            }
            // Missing param counts as invalid params
            return errorResponse(id, -32602, "Invalid params: " + e.getMessage());
        } catch (UnsupportedOperationException e) {
            // Tool registered but not yet implemented
            return successResponse(id, buildToolResult(
                    toolName + " is not yet implemented: " + e.getMessage(), true));
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Tool call failed: " + toolName, e);
            // Tool execution error — returned as isError:true per MCP spec §6.3
            return successResponse(id, buildToolResult(
                    "Tool execution failed [" + toolName + "]: " + e.getMessage(), true));
        }
    }

    /** Handles {@code ping}: liveness check — returns empty result per spec. */
    private String handlePing(JsonNode id) {
        return successResponse(id, mapper.createObjectNode());
    }

    /**
     * Handles {@code prompts/list} and {@code resources/list}: returns empty
     * paginated lists. Declaring these capabilities in {@code initialize} but
     * returning empty lists is the correct way to say "supported but none defined".
     */
    private String handleEmptyList(JsonNode id, String key) {
        ObjectNode result = mapper.createObjectNode();
        result.set(key, mapper.createArrayNode());
        // No nextCursor — no more pages
        return successResponse(id, result);
    }

    // -- JSON-RPC response builders -------------------------------------------

    private ObjectNode buildToolResult(String text, boolean isError) {
        ObjectNode result     = mapper.createObjectNode();
        ArrayNode  content    = mapper.createArrayNode();
        ObjectNode textContent = mapper.createObjectNode();
        textContent.put("type", "text");
        textContent.put("text", text != null ? text : "");
        content.add(textContent);
        result.set("content", content);
        result.put("isError", isError);
        return result;
    }

    private String successResponse(JsonNode id, JsonNode result) {
        ObjectNode response = mapper.createObjectNode();
        response.put("jsonrpc", "2.0");
        if (id != null && !id.isNull()) response.set("id", id);
        response.set("result", result);
        return writeJson(response);
    }

    private String errorResponse(JsonNode id, int code, String message) {
        ObjectNode response = mapper.createObjectNode();
        response.put("jsonrpc", "2.0");
        if (id != null && !id.isNull()) response.set("id", id);
        ObjectNode error = mapper.createObjectNode();
        error.put("code",    code);
        error.put("message", message);
        response.set("error", error);
        return writeJson(response);
    }

    private String writeJson(ObjectNode node) {
        try {
            return mapper.writeValueAsString(node);
        } catch (Exception e) {
            return "{\"jsonrpc\":\"2.0\",\"error\":{\"code\":-32603,\"message\":\"Internal serialisation error\"}}";
        }
    }
}
