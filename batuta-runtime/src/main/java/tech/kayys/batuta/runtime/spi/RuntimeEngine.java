package tech.kayys.batuta.runtime.spi;

import tech.kayys.batuta.api.options.BrowserOptions;

/**
 * A provider-supplied handle to a single launched or connected browser
 * process. Wrapped by {@code DefaultBrowserRuntime} to implement
 * {@link tech.kayys.batuta.api.runtime.BrowserRuntime}, which adds
 * tenant-scoped {@code BrowserSession} creation on top.
 */
public interface RuntimeEngine {

    /**
     * Creates a new isolated browsing context on this running browser.
     *
     * @throws tech.kayys.batuta.api.error.BrowserSessionException if context creation fails
     */
    ContextEngine newContext(BrowserOptions options);

    /** @return {@code true} if the underlying browser process/connection is still alive. */
    boolean isRunning();

    /** Shuts down the underlying browser process/connection. Idempotent. */
    void shutdown();
}
