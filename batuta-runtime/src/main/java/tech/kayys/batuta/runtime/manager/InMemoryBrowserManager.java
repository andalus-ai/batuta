package tech.kayys.batuta.runtime.manager;

import tech.kayys.batuta.api.error.BrowserProviderException;
import tech.kayys.batuta.api.id.SessionId;
import tech.kayys.batuta.api.id.TenantId;
import tech.kayys.batuta.api.options.BrowserOptions;
import tech.kayys.batuta.api.runtime.BrowserFactory;
import tech.kayys.batuta.api.runtime.BrowserManager;
import tech.kayys.batuta.api.runtime.BrowserRuntime;
import tech.kayys.batuta.api.session.BrowserSession;
import tech.kayys.batuta.api.session.SessionState;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Default, in-memory {@link BrowserManager}. Composes a registry of
 * {@link BrowserFactory} instances (one per registered provider, keyed
 * by {@link BrowserFactory#providerName()}) with a simple session store;
 * it does not implement engine I/O, lifecycle transitions, or session
 * bookkeeping itself -- those already live in {@code DefaultBrowserRuntime}/
 * {@code DefaultBrowserSession} and {@code DefaultBrowserLifecycle}.
 *
 * <p><b>v1 pooling policy:</b> {@link #release} always closes the
 * session; there is no idle-session reuse yet. Persistent-session/profile
 * reuse (matching an incoming request against an already-open session
 * for the same tenant + profile) is a deliberate extension point for a
 * later iteration, not implemented here, so this class stays simple and
 * correct first.
 */
public final class InMemoryBrowserManager implements BrowserManager {

    private final Map<String, BrowserFactory> factoriesByProvider;
    private final Map<SessionId, BrowserSession> sessions = new ConcurrentHashMap<>();
    private final Map<TenantId, Set<SessionId>> sessionIdsByTenant = new ConcurrentHashMap<>();

    public InMemoryBrowserManager(List<BrowserFactory> factories) {
        Objects.requireNonNull(factories, "factories must not be null");
        Map<String, BrowserFactory> byProvider = new ConcurrentHashMap<>();
        for (BrowserFactory factory : factories) {
            byProvider.put(factory.providerName(), factory);
        }
        this.factoriesByProvider = Map.copyOf(byProvider);
    }

    @Override
    public BrowserSession acquire(TenantId tenantId, BrowserOptions options) {
        Objects.requireNonNull(tenantId, "tenantId must not be null");
        Objects.requireNonNull(options, "options must not be null");

        BrowserFactory factory = findFactorySupporting(options);
        BrowserRuntime runtime = factory.create(options);
        BrowserSession session = runtime.newSession(tenantId, options);

        sessions.put(session.id(), session);
        sessionIdsByTenant
                .computeIfAbsent(tenantId, unused -> ConcurrentHashMap.newKeySet())
                .add(session.id());
        return session;
    }

    @Override
    public Optional<BrowserSession> find(SessionId sessionId) {
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        return Optional.ofNullable(sessions.get(sessionId));
    }

    @Override
    public List<BrowserSession> listActive(TenantId tenantId) {
        Objects.requireNonNull(tenantId, "tenantId must not be null");
        Set<SessionId> ids = sessionIdsByTenant.getOrDefault(tenantId, Set.of());
        List<BrowserSession> active = new ArrayList<>();
        for (SessionId id : ids) {
            BrowserSession session = sessions.get(id);
            if (session != null && session.state() != SessionState.CLOSED) {
                active.add(session);
            }
        }
        return List.copyOf(active);
    }

    @Override
    public void release(SessionId sessionId) {
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        BrowserSession session = sessions.remove(sessionId);
        if (session == null) {
            return;
        }
        Set<SessionId> tenantSessions = sessionIdsByTenant.get(session.tenantId());
        if (tenantSessions != null) {
            tenantSessions.remove(sessionId);
        }
        session.close();
    }

    @Override
    public int evictExpired() {
        int evicted = 0;
        for (BrowserSession session : List.copyOf(sessions.values())) {
            if (session.isExpired()) {
                release(session.id());
                evicted++;
            }
        }
        return evicted;
    }

    private BrowserFactory findFactorySupporting(BrowserOptions options) {
        for (BrowserFactory factory : factoriesByProvider.values()) {
            if (factory.capabilities().supports(options.browserType())) {
                return factory;
            }
        }
        throw BrowserProviderException.capabilityMissing(
                "<no provider registered>", "browserType:" + options.browserType());
    }
}
