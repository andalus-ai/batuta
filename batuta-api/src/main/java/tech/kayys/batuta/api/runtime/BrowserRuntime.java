package tech.kayys.batuta.api.runtime;

import tech.kayys.batuta.api.id.TenantId;
import tech.kayys.batuta.api.options.BrowserCapabilities;
import tech.kayys.batuta.api.options.BrowserOptions;
import tech.kayys.batuta.api.session.BrowserSession;

/**
 * A single launched or connected browser process, produced by a
 * {@link BrowserFactory}. This is the lowest-level runtime handle: it
 * knows nothing about tenants beyond enforcing isolation when creating
 * sessions, and nothing about AI planning. One runtime instance may
 * host multiple {@link BrowserSession}s (each with its own context) up
 * to {@link BrowserCapabilities#maxConcurrentContexts()}.
 */
public interface BrowserRuntime {

    /**
     * @return the provider name that produced this runtime, e.g.
     *         {@code "playwright"}.
     */
    String providerName();

    /** @return the capabilities of this runtime's provider. */
    BrowserCapabilities capabilities();

    /**
     * Creates a new, isolated {@link BrowserSession} (with its own
     * {@code BrowserContext}) on this runtime, scoped to the given
     * tenant.
     *
     * @throws tech.kayys.batuta.api.error.BrowserSessionException  if session
     *                                                              creation fails
     * @throws tech.kayys.batuta.api.error.BrowserProviderException if
     *                                                              {@link #capabilities()}
     *                                                              does not support
     *                                                              {@code options}
     */
    BrowserSession newSession(TenantId tenantId, BrowserOptions options);

    /**
     * @return {@code true} if the underlying browser process/connection is still
     *         alive.
     */
    boolean isRunning();

    /**
     * Shuts down the underlying browser process (or disconnects, for a
     * remote provider), closing every session still open on it.
     * Idempotent.
     */
    void shutdown();
}
