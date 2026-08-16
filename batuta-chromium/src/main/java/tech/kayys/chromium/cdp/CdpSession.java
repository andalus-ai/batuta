package tech.kayys.batuta.chromium.cdp;

import tech.kayys.batuta.chromium.cdp.json.Json;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * A single Chrome DevTools Protocol connection, opened once against a
 * launched Chromium process's <em>browser-level</em> WebSocket endpoint
 * (the {@code ws://.../devtools/browser/<id>} URL Chromium prints to
 * stderr on startup -- see {@link ChromiumProcess}).
 *
 * <h2>Why one connection for everything</h2>
 * CDP supports "flattened" sessions: after {@code Target.attachToTarget},
 * every command and event for that target is multiplexed over the *same*
 * WebSocket by tagging it with a {@code sessionId}, rather than opening a
 * new connection per page. That's what this class implements -- one
 * {@link CdpSession} is shared by a {@code RuntimeEngine} and every
 * {@code ContextEngine}/{@code PageEngine} underneath it, each command
 * carrying the {@code sessionId} of whichever target it targets (or no
 * {@code sessionId} at all for browser-level commands like
 * {@code Target.createBrowserContext}).
 *
 * <h2>Why this doesn't need a worker thread</h2>
 * A native-binding design (one that called into compiled code via a
 * blocking FFI call) would need a dedicated platform thread per browser to
 * avoid pinning virtual-thread carriers for the duration of each blocking
 * native call. That concern doesn't apply here: {@link WebSocket#sendText}
 * is non-blocking, and responses arrive on the JDK HTTP client's own
 * internal thread pool and complete a {@link CompletableFuture}. A virtual
 * thread that calls {@code future.get()} parks (unmounts) rather than
 * pinning a carrier. Serialization of calls against a single target is
 * handled naturally: each command gets its own {@code id}, so concurrent
 * callers on different targets (different {@code sessionId}s) genuinely run
 * concurrently, while CDP itself serializes commands within one target.
 */
public final class CdpSession implements AutoCloseable {

    private final WebSocket webSocket;
    private final AtomicLong nextId = new AtomicLong(1);
    private final Map<Long, CompletableFuture<Map<String, Object>>> pending = new ConcurrentHashMap<>();
    private final Map<String, CopyOnWriteArrayList<Consumer<Map<String, Object>>>> eventListeners = new ConcurrentHashMap<>();
    private volatile boolean open = true;
    private volatile Throwable failure;

    private CdpSession(WebSocket webSocket) {
        this.webSocket = webSocket;
    }

    public static CdpSession connect(URI webSocketUrl, Duration connectTimeout) {
        CdpSession[] holder = new CdpSession[1];
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(connectTimeout)
                .build();
        CompletableFuture<WebSocket> connecting = client.newWebSocketBuilder()
                .connectTimeout(connectTimeout)
                .buildAsync(webSocketUrl, new Listener(holder));
        WebSocket socket;
        try {
            socket = connecting.get(connectTimeout.toMillis() + 1000, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            connecting.cancel(true);
            throw new CdpTransportException("timed out connecting to " + webSocketUrl, e);
        } catch (Exception e) {
            throw new CdpTransportException("failed to connect to " + webSocketUrl, e);
        }
        CdpSession session = new CdpSession(socket);
        holder[0] = session;
        return session;
    }

    /**
     * Sends a command and returns a future for its result. {@code sessionId}
     * may be {@code null} for a browser-level command.
     */
    public CompletableFuture<Map<String, Object>> send(String sessionId, String method, Map<String, Object> params) {
        if (!open) {
            CompletableFuture<Map<String, Object>> failed = new CompletableFuture<>();
            failed.completeExceptionally(new CdpTransportException("session is closed", failure));
            return failed;
        }
        long id = nextId.getAndIncrement();
        Map<String, Object> envelope = new java.util.LinkedHashMap<>();
        envelope.put("id", (double) id);
        envelope.put("method", method);
        envelope.put("params", params == null ? Map.of() : params);
        if (sessionId != null) {
            envelope.put("sessionId", sessionId);
        }
        CompletableFuture<Map<String, Object>> future = new CompletableFuture<>();
        pending.put(id, future);
        String payload = Json.write(envelope);
        webSocket.sendText(payload, true).whenComplete((ok, ex) -> {
            if (ex != null) {
                pending.remove(id);
                future.completeExceptionally(new CdpTransportException("failed to send " + method, ex));
            }
        });
        return future;
    }

    /** Convenience blocking form of {@link #send}, for the (common) synchronous SPI methods. */
    public Map<String, Object> sendAndWait(String sessionId, String method, Map<String, Object> params, Duration timeout) {
        CompletableFuture<Map<String, Object>> future = send(sessionId, method, params);
        try {
            return future.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            throw new CdpTimeoutException(method, timeout);
        } catch (java.util.concurrent.ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException re) {
                throw re;
            }
            throw new CdpTransportException(method + " failed", cause);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CdpTransportException(method + " interrupted", e);
        }
    }

    /**
     * Registers a listener for a specific event on a specific session (or
     * {@code null} sessionId for browser-level events). Returns a handle
     * to unregister it; callers that only need the *next* occurrence
     * should use {@link #waitForEvent} instead.
     */
    public AutoCloseable onEvent(String sessionId, String method, Consumer<Map<String, Object>> listener) {
        String key = eventKey(sessionId, method);
        CopyOnWriteArrayList<Consumer<Map<String, Object>>> listeners =
                eventListeners.computeIfAbsent(key, k -> new CopyOnWriteArrayList<>());
        listeners.add(listener);
        return () -> listeners.remove(listener);
    }

    /** Completes on the first matching event, or times out. */
    public CompletableFuture<Map<String, Object>> waitForEvent(String sessionId, String method) {
        CompletableFuture<Map<String, Object>> future = new CompletableFuture<>();
        AutoCloseable[] subscription = new AutoCloseable[1];
        subscription[0] = onEvent(sessionId, method, params -> {
            if (future.complete(params)) {
                try {
                    subscription[0].close();
                } catch (Exception ignored) {
                    // listener list removal can't itself fail meaningfully
                }
            }
        });
        return future;
    }

    public boolean isOpen() {
        return open;
    }

    @Override
    public void close() {
        if (!open) {
            return;
        }
        open = false;
        webSocket.sendClose(WebSocket.NORMAL_CLOSURE, "closing").exceptionally(e -> null);
        failAllPending(new CdpTransportException("session closed"));
    }

    private void failAllPending(Throwable cause) {
        pending.forEach((id, future) -> future.completeExceptionally(cause));
        pending.clear();
    }

    private static String eventKey(String sessionId, String method) {
        return (sessionId == null ? "" : sessionId) + '|' + method;
    }

    @SuppressWarnings("unchecked")
    private void dispatch(Map<String, Object> message) {
        Object idValue = message.get("id");
        if (idValue instanceof Double d) {
            CompletableFuture<Map<String, Object>> future = pending.remove((long) d.doubleValue());
            if (future == null) {
                return; // response to a call we've already given up on (e.g. timed out)
            }
            Object errorObj = message.get("error");
            if (errorObj instanceof Map<?, ?> error) {
                Object codeVal = error.get("code");
                int code = codeVal instanceof Double cd ? cd.intValue() : 0;
                String msg = String.valueOf(error.get("message"));
                future.completeExceptionally(new CdpException("(response)", code, msg));
            } else {
                Object result = message.get("result");
                future.complete(result instanceof Map ? (Map<String, Object>) result : Map.of());
            }
            return;
        }
        Object methodValue = message.get("method");
        if (methodValue instanceof String method) {
            String sessionId = message.get("sessionId") instanceof String s ? s : null;
            Object paramsObj = message.get("params");
            Map<String, Object> params = paramsObj instanceof Map ? (Map<String, Object>) paramsObj : Map.of();
            notify(eventKey(sessionId, method), params);
            notify(eventKey(null, method), params); // also allow browser-wide listeners regardless of sessionId
        }
    }

    private void notify(String key, Map<String, Object> params) {
        CopyOnWriteArrayList<Consumer<Map<String, Object>>> listeners = eventListeners.get(key);
        if (listeners == null) {
            return;
        }
        for (Consumer<Map<String, Object>> listener : listeners) {
            try {
                listener.accept(params);
            } catch (RuntimeException ignored) {
                // a misbehaving listener must not take down message dispatch for everyone else
            }
        }
    }

    private static final class Listener implements WebSocket.Listener {

        private final CdpSession[] holder;
        private final StringBuilder buffer = new StringBuilder();

        private Listener(CdpSession[] holder) {
            this.holder = holder;
        }

        @Override
        public java.util.concurrent.CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            buffer.append(data);
            webSocket.request(1);
            if (!last) {
                return null;
            }
            String text = buffer.toString();
            buffer.setLength(0);
            CdpSession session = holder[0];
            if (session == null) {
                return null;
            }
            try {
                Object parsed = Json.parse(text);
                if (parsed instanceof Map<?, ?> raw) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> message = (Map<String, Object>) raw;
                    session.dispatch(message);
                }
            } catch (RuntimeException e) {
                // a single malformed frame shouldn't take the whole session down; the
                // command that produced it will simply time out and surface that way
            }
            return null;
        }

        @Override
        public void onOpen(WebSocket webSocket) {
            webSocket.request(1);
        }

        @Override
        public java.util.concurrent.CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            CdpSession session = holder[0];
            if (session != null) {
                session.open = false;
                session.failAllPending(new CdpTransportException(
                        "DevTools WebSocket closed (" + statusCode + " " + reason + ")"));
            }
            return null;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            CdpSession session = holder[0];
            if (session != null) {
                session.open = false;
                session.failure = error;
                session.failAllPending(new CdpTransportException("DevTools WebSocket error", error));
            }
        }
    }
}
