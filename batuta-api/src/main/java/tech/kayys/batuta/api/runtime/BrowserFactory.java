package tech.kayys.batuta.api.runtime;

import tech.kayys.batuta.api.options.BrowserCapabilities;
import tech.kayys.batuta.api.options.BrowserOptions;

/**
 * Creates a {@link BrowserRuntime} from a set of {@link BrowserOptions}.
 * Each browser provider (Playwright, Selenium, Chrome DevTools, a remote
 * provider such as Browserbase) registers exactly one {@code BrowserFactory}
 * implementation through Wayang's plugin system; {@code batuta-plugin}
 * is responsible for selecting the right factory for a given request
 * (explicit provider name, or the tenant/platform default).
 *
 * <p>
 * This module ({@code batuta-api}) defines only the contract;
 * the first concrete implementation is {@code batuta-playwright}.
 */
public interface BrowserFactory {

    /**
     * @return the stable provider name this factory produces runtimes for, e.g.
     *         {@code "playwright"}.
     */
    String providerName();

    /** @return what this provider can do, independent of any specific launch. */
    BrowserCapabilities capabilities();

    /**
     * Launches a new browser process (or connects to a remote one, per
     * {@code options.browserType() == REMOTE}) and returns a runtime
     * handle to it. The returned runtime is not yet associated with any
     * tenant or session; use {@link BrowserRuntime#newSession} for that.
     *
     * @throws tech.kayys.batuta.api.error.BrowserProviderException if the provider
     *                                                              cannot
     *                                                              launch/connect
     */
    BrowserRuntime create(BrowserOptions options);
}
