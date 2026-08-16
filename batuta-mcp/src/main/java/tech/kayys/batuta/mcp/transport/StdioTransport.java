package tech.kayys.batuta.mcp.transport;

import com.fasterxml.jackson.databind.ObjectMapper;
import tech.kayys.batuta.mcp.handler.McpRequestHandler;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * MCP stdio transport.
 *
 * <p>Reads newline-delimited JSON-RPC 2.0 requests from {@code System.in}
 * and writes JSON responses to {@code System.out}, one per line.
 * This is the standard transport for MCP servers launched as subprocesses
 * by agent frameworks (Claude Desktop, Cursor, Gemini CLI, etc.).
 *
 * <p>{@link #start()} blocks the calling thread until stdin is closed
 * (i.e. the agent terminates or closes the connection).
 */
public final class StdioTransport {

    private static final Logger LOG = Logger.getLogger(StdioTransport.class.getName());

    private final McpRequestHandler handler;
    @SuppressWarnings("unused")
    private final ObjectMapper mapper; // reserved for future SSE framing needs

    public StdioTransport(McpRequestHandler handler, ObjectMapper mapper) {
        this.handler = handler;
        this.mapper = mapper;
    }

    /**
     * Runs the read-dispatch-write loop. Blocks until stdin is closed.
     */
    public void start() throws Exception {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        PrintWriter out = new PrintWriter(System.out, true, StandardCharsets.UTF_8);

        String line;
        while ((line = in.readLine()) != null) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;

            try {
                String response = handler.handle(trimmed);
                if (response != null) {
                    out.println(response);
                }
            } catch (Exception e) {
                LOG.log(Level.SEVERE, "Unhandled error processing request: " + trimmed, e);
            }
        }
        LOG.info("[batuta-mcp] stdin closed, shutting down");
    }
}
