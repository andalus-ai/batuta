package tech.kayys.batuta.chromium.engine;

import tech.kayys.batuta.api.action.ActionType;
import tech.kayys.batuta.api.error.BrowserActionException;
import tech.kayys.batuta.api.error.BrowserNavigationException;
import tech.kayys.batuta.api.error.BrowserSessionException;
import tech.kayys.batuta.api.error.BrowserTimeoutException;
import tech.kayys.batuta.api.session.NavigationEntry;
import tech.kayys.batuta.chromium.cdp.CdpException;
import tech.kayys.batuta.chromium.cdp.CdpSession;
import tech.kayys.batuta.chromium.cdp.CdpTimeoutException;
import tech.kayys.batuta.runtime.spi.PageEngine;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Wraps one CDP target (a browser tab/page), attached as a flattened
 * session over the shared {@link CdpSession}.
 *
 * <p>Every SPI method here maps to real CDP domain calls rather than to
 * JavaScript evaluation where a native call exists -- e.g. {@link #content()}
 * uses {@code DOM.getDocument}/{@code DOM.getOuterHTML} and {@link
 * #currentUrl()}/{@link #currentTitle()} use {@code Target.getTargetInfo},
 * not {@code location.href}/{@code document.title} evaluated as script.
 * That mirrors how Puppeteer/Playwright's own CDP layers do it: it avoids
 * depending on page JavaScript execution (which a hostile or broken page
 * could interfere with) for basic introspection.
 */
public final class ChromiumPageEngine implements PageEngine {

    private final String targetId;
    private final String sessionId;
    private final CdpSession session;
    private final Duration defaultTimeout;
    private final AtomicBoolean closed = new AtomicBoolean(false);

    private final CopyOnWriteArrayList<ConsoleMessage> consoleMessages = new CopyOnWriteArrayList<>();
    private final CopyOnWriteArrayList<NetworkRequest> networkRequests = new CopyOnWriteArrayList<>();
    private final ConcurrentHashMap<String, NetworkRequest> pendingRequests = new ConcurrentHashMap<>();

    public ChromiumPageEngine(String targetId, String sessionId, CdpSession session, Duration defaultTimeout) {
        this.targetId = targetId;
        this.sessionId = sessionId;
        this.session = session;
        this.defaultTimeout = defaultTimeout;
        try {
            session.sendAndWait(sessionId, "Runtime.enable", Map.of(), defaultTimeout);
            session.sendAndWait(sessionId, "Network.enable", Map.of(), defaultTimeout);
        } catch (Exception ignored) {
            // Best effort enabling of diagnostic domains
        }
        session.onEvent(sessionId, "Runtime.consoleAPICalled", this::onConsoleAPICalled);
        session.onEvent(sessionId, "Runtime.exceptionThrown", this::onExceptionThrown);
        session.onEvent(sessionId, "Network.requestWillBeSent", this::onRequestWillBeSent);
        session.onEvent(sessionId, "Network.responseReceived", this::onResponseReceived);
    }

    String sessionId() {
        return sessionId;
    }

    @Override
    public String targetId() {
        return targetId;
    }

    @Override
    public NavigationEntry navigate(String url, Duration timeout) {
        requireOpen();
        consoleMessages.clear();
        networkRequests.clear();
        pendingRequests.clear();
        Duration effectiveTimeout = timeout != null ? timeout : defaultTimeout;
        // Register the load-completion waiter *before* sending Page.navigate:
        // navigation can complete before we'd otherwise start waiting,
        // especially for cached/local pages.
        CompletableFuture<Map<String, Object>> loadFired = session.waitForEvent(sessionId, "Page.loadEventFired");
        Instant start = Instant.now();
        Map<String, Object> response;
        try {
            response = session.sendAndWait(sessionId, "Page.navigate", Map.of("url", url), effectiveTimeout);
        } catch (CdpTimeoutException e) {
            throw BrowserTimeoutException.navigation(url, effectiveTimeout);
        } catch (CdpException e) {
            throw BrowserNavigationException.of(url, e.getMessage(), e);
        }
        Object errorText = response.get("errorText");
        if (errorText instanceof String errorMessage) {
            throw BrowserNavigationException.of(url, errorMessage, null);
        }
        Duration remaining = remaining(effectiveTimeout, start);
        try {
            loadFired.get(remaining.toMillis(), java.util.concurrent.TimeUnit.MILLISECONDS);
        } catch (java.util.concurrent.TimeoutException e) {
            throw BrowserTimeoutException.navigation(url, effectiveTimeout);
        } catch (Exception e) {
            throw BrowserNavigationException.of(url, e.getMessage(), e);
        }
        TargetInfo info = fetchTargetInfo();
        return new NavigationEntry(info.url, info.title, Instant.now());
    }

    @Override
    public String currentUrl() {
        requireOpen();
        return fetchTargetInfo().url;
    }

    @Override
    public String currentTitle() {
        requireOpen();
        return fetchTargetInfo().title;
    }

    @Override
    public String content() {
        requireOpen();
        try {
            Map<String, Object> document = session.sendAndWait(sessionId, "DOM.getDocument", Map.of("depth", -1.0), defaultTimeout);
            Object rootObj = document.get("root");
            if (!(rootObj instanceof Map<?, ?> root) || !(root.get("nodeId") instanceof Double nodeId)) {
                throw BrowserActionException.executionFailed(ActionType.NAVIGATE,
                        "DOM.getDocument did not return a root node", null);
            }
            Map<String, Object> outerHtml = session.sendAndWait(sessionId, "DOM.getOuterHTML",
                    Map.of("nodeId", nodeId), defaultTimeout);
            Object html = outerHtml.get("outerHTML");
            return html == null ? "" : html.toString();
        } catch (CdpTimeoutException e) {
            throw BrowserActionException.executionFailed(ActionType.NAVIGATE, "timed out reading page content", e);
        } catch (CdpException e) {
            throw BrowserActionException.executionFailed(ActionType.NAVIGATE, e.getMessage(), e);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T evaluate(String script, Class<T> resultType) {
        requireOpen();
        Map<String, Object> response;
        try {
            response = session.sendAndWait(sessionId, "Runtime.evaluate", Map.of(
                    "expression", script,
                    "returnByValue", true,
                    "awaitPromise", true), defaultTimeout);
        } catch (CdpTimeoutException e) {
            throw BrowserActionException.executionFailed(ActionType.EVALUATE_JAVASCRIPT,
                    "evaluation timed out after " + defaultTimeout, e);
        } catch (CdpException e) {
            throw BrowserActionException.executionFailed(ActionType.EVALUATE_JAVASCRIPT, e.getMessage(), e);
        }
        Object exceptionDetails = response.get("exceptionDetails");
        if (exceptionDetails instanceof Map<?, ?> details) {
            String message = describeException(details);
            throw BrowserActionException.executionFailed(ActionType.EVALUATE_JAVASCRIPT, message, null);
        }
        Object resultObj = response.get("result");
        Object value = resultObj instanceof Map<?, ?> result ? result.get("value") : null;
        return coerce(value, resultType);
    }

    @Override
    public boolean isClosed() {
        return closed.get();
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        try {
            session.sendAndWait(null, "Target.closeTarget", Map.of("targetId", targetId), defaultTimeout);
        } catch (RuntimeException e) {
            // best-effort: if the target/session is already gone there's nothing
            // further to clean up, and the caller only cares that this page is
            // no longer usable, which `closed` already guarantees below.
        }
    }

    @Override
    public void click(String selector, Duration timeout) {
        requireOpen();
        scrollIntoView(selector, timeout);
        double nodeId = resolveNodeId(selector, timeout);
        double[] center = getBoxCenter(nodeId, timeout);
        
        try {
            session.sendAndWait(sessionId, "Input.dispatchMouseEvent", Map.of(
                    "type", "mouseMoved",
                    "x", center[0],
                    "y", center[1]
            ), timeout);
            
            Thread.sleep(50);

            session.sendAndWait(sessionId, "Input.dispatchMouseEvent", Map.of(
                    "type", "mousePressed",
                    "x", center[0],
                    "y", center[1],
                    "button", "left",
                    "clickCount", 1
            ), timeout);
            
            Thread.sleep(50);

            session.sendAndWait(sessionId, "Input.dispatchMouseEvent", Map.of(
                    "type", "mouseReleased",
                    "x", center[0],
                    "y", center[1],
                    "button", "left",
                    "clickCount", 1
            ), timeout);
        } catch (CdpException e) {
            throw BrowserActionException.executionFailed(ActionType.CLICK, "failed to dispatch mouse events", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw BrowserActionException.executionFailed(ActionType.CLICK, "interrupted during click delay", e);
        }
    }

    @Override
    public void doubleClick(String selector, Duration timeout) {
        requireOpen();
        scrollIntoView(selector, timeout);
        double nodeId = resolveNodeId(selector, timeout);
        double[] center = getBoxCenter(nodeId, timeout);
        try {
            session.sendAndWait(sessionId, "Input.dispatchMouseEvent", Map.of(
                    "type", "mouseMoved", "x", center[0], "y", center[1]), timeout);
            Thread.sleep(50);
            for (int i = 0; i < 2; i++) {
                session.sendAndWait(sessionId, "Input.dispatchMouseEvent", Map.of(
                        "type", "mousePressed", "x", center[0], "y", center[1],
                        "button", "left", "clickCount", i + 1), timeout);
                Thread.sleep(30);
                session.sendAndWait(sessionId, "Input.dispatchMouseEvent", Map.of(
                        "type", "mouseReleased", "x", center[0], "y", center[1],
                        "button", "left", "clickCount", i + 1), timeout);
                Thread.sleep(50);
            }
        } catch (CdpException e) {
            throw BrowserActionException.executionFailed(ActionType.DOUBLE_CLICK, "failed to dispatch double-click", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw BrowserActionException.executionFailed(ActionType.DOUBLE_CLICK, "interrupted during double-click", e);
        }
    }

    @Override
    public void hover(String selector, Duration timeout) {
        requireOpen();
        scrollIntoView(selector, timeout);
        double nodeId = resolveNodeId(selector, timeout);
        double[] center = getBoxCenter(nodeId, timeout);
        try {
            session.sendAndWait(sessionId, "Input.dispatchMouseEvent", Map.of(
                    "type", "mouseMoved", "x", center[0], "y", center[1]), timeout);
        } catch (CdpException e) {
            throw BrowserActionException.executionFailed(ActionType.HOVER, "failed to dispatch hover", e);
        }
    }

    @Override
    public void fill(String selector, String text, Duration timeout) {
        requireOpen();
        scrollIntoView(selector, timeout);
        double nodeId = resolveNodeId(selector, timeout);
        try {
            session.sendAndWait(sessionId, "DOM.focus", Map.of("nodeId", nodeId), timeout);
            for (int i = 0; i < text.length(); i++) {
                session.sendAndWait(sessionId, "Input.dispatchKeyEvent", Map.of(
                        "type", "char",
                        "text", String.valueOf(text.charAt(i))
                ), timeout);
                Thread.sleep(50);
            }
        } catch (CdpException e) {
            throw BrowserActionException.executionFailed(ActionType.TYPE, "failed to fill input", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw BrowserActionException.executionFailed(ActionType.TYPE, "interrupted during fill typing", e);
        }
    }

    @Override
    public void selectOption(String selector, java.util.List<String> values, Duration timeout) {
        requireOpen();
        scrollIntoView(selector, timeout);
        double nodeId = resolveNodeId(selector, timeout);
        Map<String, Object> remoteObj;
        try {
            remoteObj = session.sendAndWait(sessionId, "DOM.resolveNode", Map.of("nodeId", nodeId), timeout);
        } catch (CdpException e) {
            throw BrowserActionException.executionFailed(ActionType.SELECT, "failed to resolve node", e);
        }
        String objectId = (String) ((Map<?, ?>) remoteObj.get("object")).get("objectId");
        String valuesJson = "[" + String.join(",", values.stream().map(v -> '"' + v + '"').toList()) + "]";
        try {
            session.sendAndWait(sessionId, "Runtime.callFunctionOn", Map.of(
                    "functionDeclaration", "function(vals) { this.value = vals[0]; this.dispatchEvent(new Event('input')); this.dispatchEvent(new Event('change')); }",
                    "objectId", objectId,
                    "arguments", java.util.List.of(Map.of("value", valuesJson)),
                    "returnByValue", true), timeout);
        } catch (CdpException e) {
            throw BrowserActionException.executionFailed(ActionType.SELECT, "failed to select option", e);
        }
    }

    @Override
    public void waitForSelector(String selector, Duration timeout) {
        requireOpen();
        // resolveNodeId already polls with a deadline
        resolveNodeId(selector, timeout);
    }

    @Override
    public void dragAndDrop(String sourceSelector, String targetSelector, Duration timeout) {
        requireOpen();
        scrollIntoView(sourceSelector, timeout);
        double srcId = resolveNodeId(sourceSelector, timeout);
        double dstId = resolveNodeId(targetSelector, timeout);
        double[] src = getBoxCenter(srcId, timeout);
        double[] dst = getBoxCenter(dstId, timeout);
        try {
            session.sendAndWait(sessionId, "Input.dispatchMouseEvent",
                    Map.of("type", "mouseMoved", "x", src[0], "y", src[1]), timeout);
            Thread.sleep(50);
            session.sendAndWait(sessionId, "Input.dispatchMouseEvent",
                    Map.of("type", "mousePressed", "x", src[0], "y", src[1], "button", "left", "clickCount", 1), timeout);
            Thread.sleep(100);
            // Move in steps for a more realistic drag
            int steps = 10;
            for (int i = 1; i <= steps; i++) {
                double ix = src[0] + (dst[0] - src[0]) * i / steps;
                double iy = src[1] + (dst[1] - src[1]) * i / steps;
                session.sendAndWait(sessionId, "Input.dispatchMouseEvent",
                        Map.of("type", "mouseMoved", "x", ix, "y", iy), timeout);
                Thread.sleep(20);
            }
            session.sendAndWait(sessionId, "Input.dispatchMouseEvent",
                    Map.of("type", "mouseReleased", "x", dst[0], "y", dst[1], "button", "left", "clickCount", 1), timeout);
        } catch (CdpException e) {
            throw BrowserActionException.executionFailed(ActionType.DRAG_DROP, "failed to drag and drop", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw BrowserActionException.executionFailed(ActionType.DRAG_DROP, "interrupted during drag", e);
        }
    }

    @Override
    public void pressKey(String selector, String key, Duration timeout) {
        requireOpen();
        if (selector != null && !selector.isBlank()) {
            double nodeId = resolveNodeId(selector, timeout);
            try { session.sendAndWait(sessionId, "DOM.focus", Map.of("nodeId", nodeId), timeout); }
            catch (CdpException e) { /* best-effort focus */ }
        }
        try {
            session.sendAndWait(sessionId, "Input.dispatchKeyEvent",
                    Map.of("type", "keyDown", "key", key, "code", key), timeout);
            Thread.sleep(30);
            session.sendAndWait(sessionId, "Input.dispatchKeyEvent",
                    Map.of("type", "keyUp", "key", key, "code", key), timeout);
        } catch (CdpException e) {
            throw BrowserActionException.executionFailed(ActionType.KEYBOARD, "failed to press key: " + key, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw BrowserActionException.executionFailed(ActionType.KEYBOARD, "interrupted during keypress", e);
        }
    }

    @Override
    public void scrollIntoView(String selector, Duration timeout) {
        requireOpen();
        double nodeId = resolveNodeId(selector, timeout);
        try {
            session.sendAndWait(sessionId, "DOM.scrollIntoViewIfNeeded", Map.of("nodeId", nodeId), timeout);
        } catch (CdpException e) {
            throw BrowserActionException.executionFailed(ActionType.EVALUATE_JAVASCRIPT, "failed to scroll node into view", e);
        }
    }

    @Override
    public void setInputFiles(String selector, java.util.List<java.nio.file.Path> filePaths, Duration timeout) {
        requireOpen();
        double nodeId = resolveNodeId(selector, timeout);
        List<String> paths = filePaths.stream().map(java.nio.file.Path::toAbsolutePath).map(java.nio.file.Path::toString).toList();
        try {
            session.sendAndWait(sessionId, "DOM.setFileInputFiles", Map.of("nodeId", nodeId, "files", paths), timeout);
        } catch (CdpException e) {
            throw BrowserActionException.executionFailed(ActionType.UPLOAD, "failed to set input files", e);
        }
    }

    @Override
    public byte[] screenshot(boolean fullPage) {
        requireOpen();
        Map<String, Object> params = new java.util.LinkedHashMap<>();
        params.put("format", "png");
        if (fullPage) {
            // Get page metrics to capture the full scrollable content
            try {
                Map<String, Object> metrics = session.sendAndWait(sessionId, "Page.getLayoutMetrics", Map.of(), defaultTimeout);
                Map<?, ?> contentSize = (Map<?, ?>) metrics.get("cssContentSize");
                if (contentSize != null) {
                    params.put("clip", Map.of(
                            "x", 0.0,
                            "y", 0.0,
                            "width", ((Number) contentSize.get("width")).doubleValue(),
                            "height", ((Number) contentSize.get("height")).doubleValue(),
                            "scale", 1.0));
                }
            } catch (CdpException ignored) { /* proceed without clip */ }
        }
        try {
            Map<String, Object> result = session.sendAndWait(sessionId, "Page.captureScreenshot", params, defaultTimeout);
            Object data = result.get("data");
            if (data instanceof String b64) {
                return java.util.Base64.getDecoder().decode(b64);
            }
            throw BrowserActionException.executionFailed(ActionType.SCREENSHOT, "no image data returned", null);
        } catch (CdpTimeoutException e) {
            throw BrowserActionException.executionFailed(ActionType.SCREENSHOT, "screenshot timed out", e);
        } catch (CdpException e) {
            throw BrowserActionException.executionFailed(ActionType.SCREENSHOT, e.getMessage(), e);
        }
    }

    @Override
    public byte[] pdf() {
        requireOpen();
        try {
            Map<String, Object> result = session.sendAndWait(sessionId, "Page.printToPDF", Map.of(
                    "printBackground", true,
                    "preferCSSPageSize", true), defaultTimeout);
            Object data = result.get("data");
            if (data instanceof String b64) {
                return java.util.Base64.getDecoder().decode(b64);
            }
            throw BrowserActionException.executionFailed(ActionType.PDF, "no PDF data returned", null);
        } catch (CdpTimeoutException e) {
            throw BrowserActionException.executionFailed(ActionType.PDF, "PDF generation timed out", e);
        } catch (CdpException e) {
            throw BrowserActionException.executionFailed(ActionType.PDF, e.getMessage(), e);
        }
    }

    @Override
    public String textContent(String selector, Duration timeout) {
        requireOpen();
        double nodeId = resolveNodeId(selector, timeout);
        Map<String, Object> remoteObj;
        try {
            remoteObj = session.sendAndWait(sessionId, "DOM.resolveNode", Map.of("nodeId", nodeId), timeout);
        } catch (CdpException e) {
            throw BrowserActionException.executionFailed(ActionType.EVALUATE_JAVASCRIPT, "failed to resolve node", e);
        }
        String objectId = (String) ((Map<?, ?>) remoteObj.get("object")).get("objectId");
        
        Map<String, Object> evalResult;
        try {
            evalResult = session.sendAndWait(sessionId, "Runtime.callFunctionOn", Map.of(
                    "functionDeclaration", "function() { return this.textContent; }",
                    "objectId", objectId,
                    "returnByValue", true
            ), timeout);
        } catch (CdpException e) {
            throw BrowserActionException.executionFailed(ActionType.EVALUATE_JAVASCRIPT, "failed to evaluate textContent", e);
        }
        
        Map<?, ?> result = (Map<?, ?>) evalResult.get("result");
        if (result != null && result.containsKey("value")) {
            return String.valueOf(result.get("value"));
        }
        return null;
    }

    @Override
    public String accessibilityTree(int maxDepth) {
        requireOpen();
        try {
            Map<String, Object> params = new java.util.LinkedHashMap<>();
            if (maxDepth >= 0) {
                params.put("depth", (double) maxDepth);
            }
            Map<String, Object> result = session.sendAndWait(sessionId, "Accessibility.getFullAXTree", params, defaultTimeout);
            Object nodesObj = result.get("nodes");
            if (!(nodesObj instanceof List<?> nodes)) {
                return "[]"; 
            }
            // Filter to only interactable / semantically meaningful nodes
            StringBuilder sb = new StringBuilder("[\n");
            boolean first = true;
            for (Object nodeObj : nodes) {
                if (!(nodeObj instanceof Map<?, ?> node)) continue;
                String role = safeStr(node.get("role"));
                String name = safeStr(accessibilityValue(node.get("name")));
                Object nodeIdObj = node.get("nodeId");
                // Skip purely structural / ignored nodes
                if (role.isBlank() || role.equals("none") || role.equals("generic") || role.equals("InlineTextBox")) continue;
                if (!first) sb.append(",\n");
                sb.append("  {\"id\":\"").append(nodeIdObj).append("\",\"role\":\"").append(role).append("\",\"name\":\"").append(name.replace("\"", "\\\"")).append("\"");
                Object backendId = node.get("backendDOMNodeId");
                if (backendId != null) sb.append(",\"domId\":").append(backendId);
                sb.append("}");
                first = false;
            }
            sb.append("\n]");
            return sb.toString();
        } catch (CdpTimeoutException e) {
            throw BrowserActionException.executionFailed(ActionType.ACCESSIBILITY_TREE, "timed out reading accessibility tree", e);
        } catch (CdpException e) {
            throw BrowserActionException.executionFailed(ActionType.ACCESSIBILITY_TREE, e.getMessage(), e);
        }
    }

    @Override
    public void setDownloadBehavior(String downloadDir) {
        requireOpen();
        try {
            session.sendAndWait(sessionId, "Browser.setDownloadBehavior", Map.of(
                    "behavior", "allow",
                    "downloadPath", downloadDir,
                    "eventsEnabled", true
            ), defaultTimeout);
        } catch (Exception e) {
            throw BrowserActionException.executionFailed(ActionType.DOWNLOAD, "Failed to set download behavior", e);
        }
    }

    @Override
    public List<ConsoleMessage> consoleMessages() {
        return List.copyOf(consoleMessages);
    }

    @Override
    public List<NetworkRequest> networkRequests() {
        return List.copyOf(networkRequests);
    }

    private void onConsoleAPICalled(Map<String, Object> params) {
        String type = String.valueOf(params.get("type"));
        String text = "";
        Object argsObj = params.get("args");
        if (argsObj instanceof List<?> args) {
            StringBuilder sb = new StringBuilder();
            for (Object argObj : args) {
                if (argObj instanceof Map<?, ?> arg && arg.containsKey("value")) {
                    sb.append(arg.get("value")).append(" ");
                }
            }
            text = sb.toString().trim();
        }
        String url = "";
        int line = -1;
        Object traceObj = params.get("stackTrace");
        if (traceObj instanceof Map<?, ?> trace) {
            Object callFramesObj = trace.get("callFrames");
            if (callFramesObj instanceof List<?> callFrames && !callFrames.isEmpty()) {
                Object topFrameObj = callFrames.get(0);
                if (topFrameObj instanceof Map<?, ?> topFrame) {
                    url = String.valueOf(topFrame.get("url"));
                    if (topFrame.get("lineNumber") instanceof Number n) {
                        line = n.intValue() + 1; // CDP is 0-indexed
                    }
                }
            }
        }
        consoleMessages.add(new ConsoleMessage(type, text.isEmpty() ? String.valueOf(params) : text, url, line));
    }

    private void onExceptionThrown(Map<String, Object> params) {
        Object detailsObj = params.get("exceptionDetails");
        if (detailsObj instanceof Map<?, ?> details) {
            String text = String.valueOf(details.get("text"));
            String url = String.valueOf(details.get("url"));
            int line = -1;
            if (details.get("lineNumber") instanceof Number n) {
                line = n.intValue() + 1;
            }
            Object exObj = details.get("exception");
            if (exObj instanceof Map<?, ?> ex && ex.containsKey("description")) {
                text += ": " + ex.get("description");
            }
            consoleMessages.add(new ConsoleMessage("error", text, url, line));
        }
    }

    private void onRequestWillBeSent(Map<String, Object> params) {
        String requestId = String.valueOf(params.get("requestId"));
        Object requestObj = params.get("request");
        if (requestObj instanceof Map<?, ?> request) {
            String url = String.valueOf(request.get("url"));
            if (url.startsWith("data:")) return; // ignore data URIs
            String method = String.valueOf(request.get("method"));
            String type = String.valueOf(params.get("type"));
            NetworkRequest req = new NetworkRequest(method, url, "pending", type);
            pendingRequests.put(requestId, req);
            networkRequests.add(req);
        }
    }

    private void onResponseReceived(Map<String, Object> params) {
        String requestId = String.valueOf(params.get("requestId"));
        Object responseObj = params.get("response");
        if (responseObj instanceof Map<?, ?> response) {
            String status = String.valueOf(response.get("status"));
            NetworkRequest req = pendingRequests.remove(requestId);
            if (req != null) {
                int index = networkRequests.indexOf(req);
                if (index >= 0) {
                    networkRequests.set(index, new NetworkRequest(req.method(), req.url(), status, req.type()));
                }
            }
        }
    }

    private static String safeStr(Object obj) {
        return obj == null ? "" : obj.toString();
    }

    @SuppressWarnings("unchecked")
    private static Object accessibilityValue(Object valueObj) {
        if (valueObj instanceof Map<?, ?> m) {
            return m.get("value");
        }
        return valueObj;
    }

    // -- internal helpers ----------------------------------------------------

    private double resolveNodeId(String selector, Duration timeout) {
        long deadline = System.currentTimeMillis() + timeout.toMillis();
        CdpException lastError = null;

        while (System.currentTimeMillis() < deadline) {
            try {
                Map<String, Object> doc = session.sendAndWait(sessionId, "DOM.getDocument", Map.of("depth", 0), timeout);
                double rootNodeId = ((Number) ((Map<?, ?>) doc.get("root")).get("nodeId")).doubleValue();
                
                Map<String, Object> node = session.sendAndWait(sessionId, "DOM.querySelector", Map.of("nodeId", rootNodeId, "selector", selector), timeout);
                Number nodeIdNum = (Number) node.get("nodeId");
                if (nodeIdNum != null && nodeIdNum.doubleValue() != 0) {
                    return nodeIdNum.doubleValue();
                }
            } catch (CdpException e) {
                lastError = e;
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw BrowserActionException.executionFailed(ActionType.EVALUATE_JAVASCRIPT, "interrupted waiting for selector: " + selector, e);
            }
        }
        throw BrowserActionException.executionFailed(ActionType.EVALUATE_JAVASCRIPT, "selector not found within timeout: " + selector, lastError);
    }

    private double[] getBoxCenter(double nodeId, Duration timeout) {
        Map<String, Object> boxModelObj;
        try {
            boxModelObj = session.sendAndWait(sessionId, "DOM.getBoxModel", Map.of("nodeId", nodeId), timeout);
        } catch (CdpException e) {
            throw BrowserActionException.executionFailed(ActionType.EVALUATE_JAVASCRIPT, "failed to get box model for node", e);
        }
        Map<?, ?> boxModel = (Map<?, ?>) boxModelObj.get("model");
        java.util.List<?> content = (java.util.List<?>) boxModel.get("content");
        double x = (((Number) content.get(0)).doubleValue() + ((Number) content.get(2)).doubleValue() + ((Number) content.get(4)).doubleValue() + ((Number) content.get(6)).doubleValue()) / 4.0;
        double y = (((Number) content.get(1)).doubleValue() + ((Number) content.get(3)).doubleValue() + ((Number) content.get(5)).doubleValue() + ((Number) content.get(7)).doubleValue()) / 4.0;
        return new double[]{x, y};
    }

    private void requireOpen() {
        if (closed.get()) {
            throw BrowserSessionException.pageClosed(new tech.kayys.batuta.api.id.PageId(targetId), null);
        }
    }

    private TargetInfo fetchTargetInfo() {
        Map<String, Object> response;
        try {
            response = session.sendAndWait(null, "Target.getTargetInfo", Map.of("targetId", targetId), defaultTimeout);
        } catch (CdpTimeoutException e) {
            throw BrowserActionException.executionFailed(ActionType.NAVIGATE, "timed out reading target info", e);
        } catch (CdpException e) {
            throw BrowserActionException.executionFailed(ActionType.NAVIGATE, e.getMessage(), e);
        }
        Object targetInfoObj = response.get("targetInfo");
        if (!(targetInfoObj instanceof Map<?, ?> targetInfo)) {
            throw BrowserActionException.executionFailed(ActionType.NAVIGATE,
                    "Target.getTargetInfo returned no targetInfo", null);
        }
        String url = String.valueOf(targetInfo.get("url"));
        Object titleObj = targetInfo.get("title");
        String title = titleObj == null ? "" : titleObj.toString();
        return new TargetInfo(url, title);
    }

    private static Duration remaining(Duration timeout, Instant start) {
        Duration elapsed = Duration.between(start, Instant.now());
        Duration left = timeout.minus(elapsed);
        return left.isNegative() || left.isZero() ? Duration.ofMillis(1) : left;
    }

    private static String describeException(Map<?, ?> exceptionDetails) {
        Object text = exceptionDetails.get("text");
        Object exceptionObj = exceptionDetails.get("exception");
        if (exceptionObj instanceof Map<?, ?> exception && exception.get("description") instanceof String desc) {
            return desc;
        }
        return text == null ? "JavaScript exception" : text.toString();
    }

    @SuppressWarnings("unchecked")
    private static <T> T coerce(Object value, Class<T> resultType) {
        if (value == null) {
            return null;
        }
        if (resultType.isInstance(value)) {
            return (T) value;
        }
        if (resultType == String.class) {
            return (T) String.valueOf(value);
        }
        if (value instanceof Double d) {
            if (resultType == Integer.class) {
                return (T) Integer.valueOf(d.intValue());
            }
            if (resultType == Long.class) {
                return (T) Long.valueOf(d.longValue());
            }
            if (resultType == Double.class) {
                return (T) d;
            }
        }
        if (resultType == Boolean.class && value instanceof Boolean b) {
            return (T) b;
        }
        throw new ClassCastException("cannot coerce evaluate() result of type " + value.getClass()
                + " to " + resultType);
    }

    private record TargetInfo(String url, String title) {
    }
}
