package tech.kayys.batuta.api.runtime;

import tech.kayys.batuta.api.id.SessionId;
import tech.kayys.batuta.api.id.TenantId;
import tech.kayys.batuta.api.options.BrowserOptions;
import tech.kayys.batuta.api.session.BrowserSession;

import java.util.List;
import java.util.Optional;

/**
 * Tenant-aware pool of {@link BrowserSession}s spanning one or more
 * {@link BrowserRuntime} instances. This is the entry point
 * {@code BrowserExecutor} uses; it never talks to a {@code BrowserFactory}
 * or {@code BrowserRuntime} directly. The manager is responsible for:
 * <ul>
 * <li>reusing a persistent session/profile when one already exists for a
 * request, instead of always launching new</li>
 * <li>enforcing per-tenant concurrency limits</li>
 * <li>evicting expired or idle sessions</li>
 * <li>routing to the right {@link BrowserFactory} via the plugin system</li>
 * </ul>
 *
 * <p>
 * Implementations must not be singleton God-objects: a
 * {@code BrowserManager} composes a {@code BrowserFactory} registry, a
 * {@code BrowserLifecycle}, and a session store — it does not implement
 * all of that logic itself.
 */
public interface BrowserManager {

    /**
     * Acquires a session for the given tenant: reuses an existing,
     * reusable session matching {@code options} if the implementation's
     * pooling policy allows it, otherwise creates a new one via the
     * appropriate {@link BrowserFactory}.
     *
     * @throws tech.kayys.batuta.api.error.BrowserSessionException if acquisition
     *                                                             fails
     */
    BrowserSession acquire(TenantId tenantId, BrowserOptions options);

    /**
     * @return the session with the given id, if it exists and belongs to an active
     *         runtime.
     */
    Optional<BrowserSession> find(SessionId sessionId);

    /** @return all currently active sessions for the given tenant. */
    List<BrowserSession> listActive(TenantId tenantId);

    /**
     * Releases a session back to the manager. Depending on pooling
     * policy this either returns the session to an idle pool for reuse
     * or closes it outright.
     */
    void release(SessionId sessionId);

    /**
     * Evicts every session that is expired or has been idle past its
     * configured threshold, closing each one.
     *
     * @return the number of sessions evicted
     */
    int evictExpired();
}
