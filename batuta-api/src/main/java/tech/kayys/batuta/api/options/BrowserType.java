package tech.kayys.batuta.api.options;

/**
 * Browser engines a {@code BrowserRuntime} implementation may support.
 * A given provider (e.g. the Playwright provider) is not required to
 * support every value; unsupported combinations are rejected via
 * {@link BrowserCapabilities}.
 */
public enum BrowserType {
    CHROMIUM,
    FIREFOX,
    WEBKIT,
    /**
     * A browser instance managed by a remote endpoint (e.g. CDP over WebSocket,
     * Browserbase, Steel.dev).
     */
    REMOTE
}
