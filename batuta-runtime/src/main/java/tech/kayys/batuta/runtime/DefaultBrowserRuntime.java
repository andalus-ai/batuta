package tech.kayys.batuta.runtime;

import tech.kayys.batuta.api.error.BrowserProviderException;
import tech.kayys.batuta.api.error.BrowserSessionException;
import tech.kayys.batuta.api.id.ContextId;
import tech.kayys.batuta.api.id.SessionId;
import tech.kayys.batuta.api.id.TenantId;
import tech.kayys.batuta.api.memory.SessionMemoryHandle;
import tech.kayys.batuta.api.options.BrowserCapabilities;
import tech.kayys.batuta.api.options.BrowserOptions;
import tech.kayys.batuta.api.runtime.BrowserLifecycle;
import tech.kayys.batuta.api.runtime.BrowserRuntime;
import tech.kayys.batuta.api.session.BrowserSession;
import tech.kayys.batuta.api.session.BrowserTab;
import tech.kayys.batuta.runtime.session.DefaultBrowserContext;
import tech.kayys.batuta.runtime.session.DefaultBrowserSession;
import tech.kayys.batuta.runtime.spi.ContextEngine;
import tech.kayys.batuta.runtime.spi.RuntimeEngine;

import java.time.Clock;
import java.util.Objects;

/**
 * Default, provider-agnostic implementation of {@link BrowserRuntime}.
 * Wraps a provider-supplied {@link RuntimeEngine} and turns
 * {@link #newSession} into the full session/context/initial-tab
 * bookkeeping described on {@link BrowserSession}, delegating raw
 * browser I/O to the engine at every step.
 */
public final class DefaultBrowserRuntime implements BrowserRuntime {

    private final String providerName;
    private final BrowserCapabilities capabilities;
    private final RuntimeEngine engine;
    private final BrowserLifecycle lifecycle;
    private final Clock clock;
    private final SessionExpirationPolicy expirationPolicy;

    public DefaultBrowserRuntime(
            String providerName,
            BrowserCapabilities capabilities,
            RuntimeEngine engine,
            BrowserLifecycle lifecycle,
            Clock clock,
            SessionExpirationPolicy expirationPolicy
    ) {
        this.providerName = Objects.requireNonNull(providerName, "providerName must not be null");
        this.capabilities = Objects.requireNonNull(capabilities, "capabilities must not be null");
        this.engine = Objects.requireNonNull(engine, "engine must not be null");
        this.lifecycle = Objects.requireNonNull(lifecycle, "lifecycle must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.expirationPolicy = Objects.requireNonNull(expirationPolicy, "expirationPolicy must not be null");
    }

    @Override
    public String providerName() {
        return providerName;
    }

    @Override
    public BrowserCapabilities capabilities() {
        return capabilities;
    }

    @Override
    public BrowserSession newSession(TenantId tenantId, BrowserOptions options) {
        Objects.requireNonNull(tenantId, "tenantId must not be null");
        Objects.requireNonNull(options, "options must not be null");

        if (!capabilities.supports(options.browserType())) {
            throw BrowserProviderException.capabilityMissing(providerName, "browserType:" + options.browserType());
        }

        SessionId sessionId = SessionId.newId();
        ContextEngine contextEngine = null;
        try {
            contextEngine = engine.newContext(options);
            DefaultBrowserContext context =
                    new DefaultBrowserContext(ContextId.newId(), sessionId, contextEngine, options.viewport());

            // establish the session's initial, active tab up front so that
            // BrowserSession.currentPage() never has to handle "no tabs yet"
            BrowserTab initialTab = context.newTab();
            if (initialTab == null) {
                throw new IllegalStateException("provider returned a null initial tab");
            }

            SessionMemoryHandle memory = new SessionMemoryHandle("mem-" + sessionId.value());
            DefaultBrowserSession session = new DefaultBrowserSession(
                    sessionId, tenantId, options.browserType(), context, memory,
                    lifecycle, clock, expirationPolicy);

            lifecycle.activate(sessionId);
            return session;
        } catch (RuntimeException e) {
            if (contextEngine != null) {
                try {
                    contextEngine.close();
                } catch (RuntimeException cleanupFailure) {
                    e.addSuppressed(cleanupFailure);
                }
            }
            throw BrowserSessionException.creationFailed(e.getMessage(), e);
        }
    }

    @Override
    public boolean isRunning() {
        return engine.isRunning();
    }

    @Override
    public void shutdown() {
        engine.shutdown();
    }
}
