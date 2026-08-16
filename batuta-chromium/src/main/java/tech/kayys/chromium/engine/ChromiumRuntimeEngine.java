package tech.kayys.batuta.chromium.engine;

import tech.kayys.batuta.api.error.BrowserActionException;
import tech.kayys.batuta.api.error.BrowserSessionException;
import tech.kayys.batuta.api.options.BrowserOptions;
import tech.kayys.batuta.chromium.cdp.CdpException;
import tech.kayys.batuta.chromium.cdp.CdpSession;
import tech.kayys.batuta.chromium.cdp.CdpTimeoutException;
import tech.kayys.batuta.runtime.spi.RuntimeEngine;

import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Owns one launched Chromium process and the single {@link CdpSession}
 * connection to it. Every {@link ChromiumContextEngine} this creates
 * shares that one connection, multiplexed by CDP session id -- see {@link
 * CdpSession}'s class doc for why that doesn't need a dedicated worker
 * thread the way the FFM/native-binding design this replaced would have.
 */
public final class ChromiumRuntimeEngine implements RuntimeEngine {

    private final AutoCloseable chromiumProcess;
    private final CdpSession session;
    private final Duration defaultTimeout;
    private final Set<ChromiumContextEngine> contexts = ConcurrentHashMap.newKeySet();
    private final AtomicBoolean running = new AtomicBoolean(true);

    public ChromiumRuntimeEngine(AutoCloseable chromiumProcess, CdpSession session, Duration defaultTimeout) {
        this.chromiumProcess = chromiumProcess;
        this.session = session;
        this.defaultTimeout = defaultTimeout;
    }

    @Override
    public ChromiumContextEngine newContext(BrowserOptions options) {
        if (!running.get()) {
            throw BrowserSessionException.creationFailed("runtime has already been shut down", null);
        }
        Map<String, Object> response;
        try {
            response = session.sendAndWait(null, "Target.createBrowserContext", Map.of(), defaultTimeout);
        } catch (CdpTimeoutException e) {
            throw BrowserActionException.executionFailed(tech.kayys.batuta.api.action.ActionType.NAVIGATE,
                    "Target.createBrowserContext timed out", e);
        } catch (CdpException e) {
            throw BrowserSessionException.creationFailed("failed to create browser context: " + e.getMessage(), e);
        }
        Object browserContextId = response.get("browserContextId");
        if (!(browserContextId instanceof String contextId)) {
            throw BrowserSessionException.creationFailed("Target.createBrowserContext returned no browserContextId", null);
        }
        ChromiumContextEngine context = new ChromiumContextEngine(contextId, session, options, defaultTimeout);
        contexts.add(context);
        return context;
    }

    @Override
    public boolean isRunning() {
        return running.get() && session.isOpen();
    }

    @Override
    public void shutdown() {
        if (!running.compareAndSet(true, false)) {
            return;
        }
        for (ChromiumContextEngine context : contexts) {
            try {
                context.close();
            } catch (RuntimeException ignored) {
                // best-effort: keep tearing down the remaining contexts regardless
            }
        }
        contexts.clear();
        session.close();
        try {
            chromiumProcess.close();
        } catch (Exception ignored) {
            // process is being torn down either way; nothing further to report
        }
    }
}
