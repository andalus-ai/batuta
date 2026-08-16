package tech.kayys.batuta.runtime.spi;

import tech.kayys.batuta.api.options.BrowserCapabilities;
import tech.kayys.batuta.api.options.BrowserOptions;

/**
 * The provider extension point: implement this once per browser engine
 * (e.g. a future {@code batuta-rustwright} module implements it
 * against a Rustwright sidecar process) and register an instance with
 * {@code EngineBackedBrowserFactory} to expose it as a full
 * {@link tech.kayys.batuta.api.runtime.BrowserFactory} without
 * reimplementing session/context/page bookkeeping.
 *
 * <p>
 * This is intentionally a much smaller surface than
 * {@code BrowserFactory}/{@code BrowserRuntime}: providers only supply
 * raw engine I/O
 * ({@link RuntimeEngine}/{@link ContextEngine}/{@link PageEngine});
 * everything generic (session state, tab indexing, navigation history,
 * lifecycle transitions) lives once in {@code batuta-runtime}.
 */
public interface BrowserEngineFactory {

    /**
     * @return the stable provider name, e.g. {@code "rustwright"},
     *         {@code "playwright"}.
     */
    String providerName();

    /** @return what this provider can do, independent of any specific launch. */
    BrowserCapabilities capabilities();

    /**
     * Launches a new browser process (or connects to a remote one) and
     * returns a raw engine handle to it.
     *
     * @throws tech.kayys.batuta.api.error.BrowserProviderException if the provider
     *                                                              cannot
     *                                                              launch/connect
     */
    RuntimeEngine launch(BrowserOptions options);
}
