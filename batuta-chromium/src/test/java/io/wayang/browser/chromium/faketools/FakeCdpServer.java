package tech.kayys.batuta.chromium.faketools;

import tech.kayys.batuta.chromium.cdp.json.Json;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * The <em>only</em> fake in this test suite -- it stands in for Chromium
 * itself, since there is no real browser binary in this sandbox.
 * Every other line of production code exercised by a test that uses this
 * -- {@code CdpSession}'s real WebSocket client, this module's hand-rolled
 * JSON codec, every engine class's real CDP call sequence -- runs for
 * real, against a real socket and a real (if hand-rolled) WebSocket
 * handshake and framing implementation.
 *
 * <p>Scripted responses cover exactly the CDP methods the engine classes
 * in this module call. Anything unrecognized gets a permissive {@code {}}
 * result so an incidental extra call doesn't break a test that isn't
 * about that call.
 */
public final class FakeCdpServer implements AutoCloseable {

    private static final String WS_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";
    private static final String WS_PATH = "/devtools/browser/fake";

    private final ServerSocket serverSocket;
    private final ExecutorService connectionExecutor = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "fake-cdp-server");
        t.setDaemon(true);
        return t;
    });
    private final ScheduledExecutorService scheduler = new ScheduledThreadPoolExecutor(1, r -> {
        Thread t = new Thread(r, "fake-cdp-server-scheduler");
        t.setDaemon(true);
        return t;
    });
    private volatile boolean running = true;
    private volatile String lastNavigatedUrl = "about:blank";
    private volatile String lastNavigatedTitle = "";

    public FakeCdpServer() throws IOException {
        this(0);
    }

    /** Binds the exact given port instead of an ephemeral one. */
    public FakeCdpServer(int port) throws IOException {
        this.serverSocket = new ServerSocket(port, 50, InetAddress.getByName("127.0.0.1"));
    }

    public int port() {
        return serverSocket.getLocalPort();
    }

    public void start() {
        Thread acceptThread = new Thread(this::acceptLoop, "fake-cdp-server-accept");
        acceptThread.setDaemon(true);
        acceptThread.start();
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket socket = serverSocket.accept();
                connectionExecutor.submit(() -> handle(socket));
            } catch (IOException e) {
                if (running) {
                    // server socket was closed out from under us during shutdown; nothing to log here
                }
                return;
            }
        }
    }

    @Override
    public void close() {
        running = false;
        try {
            serverSocket.close();
        } catch (IOException ignored) {
            // best-effort shutdown
        }
        connectionExecutor.shutdownNow();
        scheduler.shutdownNow();
    }

    // -- connection handling --------------------------------------------------

    private void handle(Socket socket) {
        try (socket) {
            InputStream in = socket.getInputStream();
            OutputStream out = socket.getOutputStream();
            HttpRequest request = HttpRequest.read(in);
            if (request == null) {
                return;
            }
            if ("/json/version".equals(request.path)) {
                writeJsonVersionResponse(out);
                return;
            }
            if (WS_PATH.equals(request.path) && isWebSocketUpgrade(request)) {
                performHandshake(request, out);
                wsLoop(in, out);
                return;
            }
            writeSimpleResponse(out, 404, "Not Found");
        } catch (IOException ignored) {
            // client disconnected; nothing further to do for this connection
        }
    }

    private void writeJsonVersionResponse(OutputStream out) throws IOException {
        String wsUrl = "ws://127.0.0.1:" + port() + WS_PATH;
        String body = Json.write(Map.of("webSocketDebuggerUrl", wsUrl, "Browser", "FakeCdp/1.0"));
        byte[] bodyBytes = body.getBytes(StandardCharsets.UTF_8);
        String headers = "HTTP/1.1 200 OK\r\n"
                + "Content-Type: application/json\r\n"
                + "Content-Length: " + bodyBytes.length + "\r\n"
                + "Connection: close\r\n\r\n";
        out.write(headers.getBytes(StandardCharsets.US_ASCII));
        out.write(bodyBytes);
        out.flush();
    }

    private void writeSimpleResponse(OutputStream out, int status, String reason) throws IOException {
        String response = "HTTP/1.1 " + status + " " + reason + "\r\nConnection: close\r\n\r\n";
        out.write(response.getBytes(StandardCharsets.US_ASCII));
        out.flush();
    }

    private static boolean isWebSocketUpgrade(HttpRequest request) {
        String upgrade = request.headers.get("upgrade");
        return upgrade != null && upgrade.equalsIgnoreCase("websocket");
    }

    private void performHandshake(HttpRequest request, OutputStream out) throws IOException {
        String key = request.headers.get("sec-websocket-key");
        String accept = computeAccept(key);
        String response = "HTTP/1.1 101 Switching Protocols\r\n"
                + "Upgrade: websocket\r\n"
                + "Connection: Upgrade\r\n"
                + "Sec-WebSocket-Accept: " + accept + "\r\n\r\n";
        out.write(response.getBytes(StandardCharsets.US_ASCII));
        out.flush();
    }

    private static String computeAccept(String key) {
        try {
            MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
            byte[] digest = sha1.digest((key + WS_GUID).getBytes(StandardCharsets.US_ASCII));
            return Base64.getEncoder().encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError("SHA-1 must be available", e);
        }
    }

    // -- WebSocket frame handling ----------------------------------------------

    private void wsLoop(InputStream in, OutputStream out) throws IOException {
        while (running) {
            WsFrame frame = WsFrame.read(in);
            if (frame == null || frame.opcode == 0x8) {
                return; // EOF or close frame
            }
            if (frame.opcode == 0x9) { // ping -> pong
                WsFrame.writeFrame(out, 0xA, frame.payload);
                continue;
            }
            if (frame.opcode != 0x1) {
                continue; // ignore anything else for this fake
            }
            String text = new String(frame.payload, StandardCharsets.UTF_8);
            onMessage(text, out);
        }
    }

    @SuppressWarnings("unchecked")
    private void onMessage(String text, OutputStream out) throws IOException {
        Object parsed = Json.parse(text);
        if (!(parsed instanceof Map<?, ?> raw)) {
            return;
        }
        Map<String, Object> message = (Map<String, Object>) raw;
        double id = message.get("id") instanceof Double d ? d : -1;
        String method = String.valueOf(message.get("method"));
        Object paramsObj = message.get("params");
        Map<String, Object> params = paramsObj instanceof Map ? (Map<String, Object>) paramsObj : Map.of();
        String sessionId = message.get("sessionId") instanceof String s ? s : null;

        if ("Test.neverResponds".equals(method)) {
            return; // deliberately silent, to exercise CdpTimeoutException
        }

        if ("Test.forceProtocolError".equals(method)) {
            // A genuine protocol-level {"error":...} response, for exercising
            // CdpException mapping directly (real CDP methods in this fake's
            // script never need this path -- Page.navigate failures surface via
            // errorText instead, handled below).
            sendErrorResult(out, id, sessionId, -32000, "forced protocol error for test purposes");
            return;
        }

        Map<String, Object> result = respond(method, params);
        if (result == FAIL_NAV) {
            // Mirrors real CDP: Page.navigate reports failures *in* its result via
            // errorText, not as a protocol-level {"error":...} response.
            sendResult(out, id, sessionId, Map.of("errorText", "net::ERR_NAME_NOT_RESOLVED"));
            return;
        }
        sendResult(out, id, sessionId, result);

        if ("Page.navigate".equals(method) && "https://example.com".equals(params.get("url"))) {
            lastNavigatedUrl = "https://example.com/";
            lastNavigatedTitle = "Example Domain";
            scheduler.schedule(() -> {
                try {
                    sendEvent(out, sessionId, "Page.loadEventFired", Map.of());
                } catch (IOException ignored) {
                    // connection likely closed already if this races shutdown
                }
            }, 30, TimeUnit.MILLISECONDS);
        }
        // https://block.example intentionally never fires Page.loadEventFired,
        // to exercise the client-side navigation timeout path.
    }

    private static final Map<String, Object> FAIL_NAV = Map.of("__fail_nav__", true);

    private Map<String, Object> respond(String method, Map<String, Object> params) {
        return switch (method) {
            case "Target.createBrowserContext" -> Map.of("browserContextId", "ctx-1");
            case "Target.createTarget" -> Map.of("targetId", "target-1");
            case "Target.attachToTarget" -> Map.of("sessionId", "session-1");
            case "Target.getTargetInfo" -> Map.of("targetInfo", Map.of(
                    "url", lastNavigatedUrl, "title", lastNavigatedTitle));
            case "Target.closeTarget", "Target.disposeBrowserContext" -> Map.of("success", true);
            case "Page.navigate" -> "https://broken.example".equals(params.get("url")) ? FAIL_NAV : Map.of("frameId", "frame-1");
            case "DOM.getDocument" -> Map.of("root", Map.of("nodeId", 7.0));
            case "DOM.getOuterHTML" -> Map.of("outerHTML", "<html><body>fake</body></html>");
            case "Runtime.evaluate" -> respondEvaluate(params);
            case "Storage.getCookies" -> Map.of("cookies", java.util.List.of(Map.of(
                    "name", "session", "value", "abc123", "domain", "example.com",
                    "path", "/", "httpOnly", true, "secure", true)));
            default -> Map.of();
        };
    }

    private Map<String, Object> respondEvaluate(Map<String, Object> params) {
        Object expression = params.get("expression");
        if ("throw new Error('boom')".equals(expression)) {
            return Map.of("exceptionDetails", Map.of("text", "Uncaught Error: boom"));
        }
        if ("1 + 1".equals(expression)) {
            return Map.of("result", Map.of("type", "number", "value", 2.0));
        }
        return Map.of("result", Map.of("type", "string", "value", "ok"));
    }

    private void sendResult(OutputStream out, double id, String sessionId, Map<String, Object> result) throws IOException {
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("id", id);
        envelope.put("result", result);
        if (sessionId != null) {
            envelope.put("sessionId", sessionId);
        }
        WsFrame.writeFrame(out, 0x1, Json.write(envelope).getBytes(StandardCharsets.UTF_8));
    }

    void sendEvent(OutputStream out, String sessionId, String method, Map<String, Object> params) throws IOException {
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("method", method);
        envelope.put("params", params);
        if (sessionId != null) {
            envelope.put("sessionId", sessionId);
        }
        WsFrame.writeFrame(out, 0x1, Json.write(envelope).getBytes(StandardCharsets.UTF_8));
    }

    private void sendErrorResult(OutputStream out, double id, String sessionId, int code, String message) throws IOException {
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("id", id);
        envelope.put("error", Map.of("code", (double) code, "message", message));
        if (sessionId != null) {
            envelope.put("sessionId", sessionId);
        }
        WsFrame.writeFrame(out, 0x1, Json.write(envelope).getBytes(StandardCharsets.UTF_8));
    }

    // -- tiny HTTP + WS framing helpers -----------------------------------------

    private static final class HttpRequest {
        final String method;
        final String path;
        final Map<String, String> headers;

        private HttpRequest(String method, String path, Map<String, String> headers) {
            this.method = method;
            this.path = path;
            this.headers = headers;
        }

        static HttpRequest read(InputStream in) throws IOException {
            String requestLine = readLine(in);
            if (requestLine == null || requestLine.isEmpty()) {
                return null;
            }
            String[] parts = requestLine.split(" ");
            if (parts.length < 2) {
                return null;
            }
            Map<String, String> headers = new LinkedHashMap<>();
            String line;
            while ((line = readLine(in)) != null && !line.isEmpty()) {
                int colon = line.indexOf(':');
                if (colon > 0) {
                    headers.put(line.substring(0, colon).trim().toLowerCase(java.util.Locale.ROOT),
                            line.substring(colon + 1).trim());
                }
            }
            return new HttpRequest(parts[0], parts[1], headers);
        }

        private static String readLine(InputStream in) throws IOException {
            StringBuilder sb = new StringBuilder();
            int b;
            boolean any = false;
            while ((b = in.read()) != -1) {
                any = true;
                if (b == '\r') {
                    continue;
                }
                if (b == '\n') {
                    return sb.toString();
                }
                sb.append((char) b);
            }
            return any ? sb.toString() : null;
        }
    }

    private static final class WsFrame {
        final int opcode;
        final byte[] payload;

        private WsFrame(int opcode, byte[] payload) {
            this.opcode = opcode;
            this.payload = payload;
        }

        static WsFrame read(InputStream in) throws IOException {
            int b1 = in.read();
            if (b1 == -1) {
                return null;
            }
            int opcode = b1 & 0x0F;
            int b2 = in.read();
            if (b2 == -1) {
                return null;
            }
            boolean masked = (b2 & 0x80) != 0;
            long len = b2 & 0x7F;
            if (len == 126) {
                len = (readUnsigned(in) << 8) | readUnsigned(in);
            } else if (len == 127) {
                len = 0;
                for (int i = 0; i < 8; i++) {
                    len = (len << 8) | readUnsigned(in);
                }
            }
            byte[] maskKey = new byte[4];
            if (masked) {
                readFully(in, maskKey);
            }
            byte[] payload = new byte[(int) len];
            readFully(in, payload);
            if (masked) {
                for (int i = 0; i < payload.length; i++) {
                    payload[i] ^= maskKey[i % 4];
                }
            }
            return new WsFrame(opcode, payload);
        }

        static void writeFrame(OutputStream out, int opcode, byte[] payload) throws IOException {
            out.write(0x80 | (opcode & 0x0F)); // FIN=1
            int len = payload.length;
            if (len < 126) {
                out.write(len); // no mask bit: server frames are unmasked
            } else if (len <= 0xFFFF) {
                out.write(126);
                out.write((len >>> 8) & 0xFF);
                out.write(len & 0xFF);
            } else {
                out.write(127);
                for (int shift = 56; shift >= 0; shift -= 8) {
                    out.write((int) ((long) len >>> shift) & 0xFF);
                }
            }
            out.write(payload);
            out.flush();
        }

        private static int readUnsigned(InputStream in) throws IOException {
            int b = in.read();
            if (b == -1) {
                throw new IOException("unexpected EOF reading WebSocket frame");
            }
            return b;
        }

        private static void readFully(InputStream in, byte[] buffer) throws IOException {
            int offset = 0;
            while (offset < buffer.length) {
                int n = in.read(buffer, offset, buffer.length - offset);
                if (n == -1) {
                    throw new IOException("unexpected EOF reading WebSocket frame payload");
                }
                offset += n;
            }
        }
    }
}
