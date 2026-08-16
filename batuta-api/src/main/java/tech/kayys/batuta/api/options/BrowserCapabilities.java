package tech.kayys.batuta.api.options;

import java.util.Objects;
import java.util.Set;

/**
 * Describes what a given {@code BrowserRuntime} implementation (e.g. the
 * Playwright provider, a future Browserbase provider) can actually do.
 * The planner and executor consult this before scheduling an action so
 * that unsupported operations fail fast with a clear
 * {@code BrowserProviderException} instead of a confusing runtime error.
 *
 * @param providerName          stable identifier of the provider, e.g.
 *                              {@code "playwright"}
 * @param supportedTypes        browser engines this provider can launch
 * @param supportsHeadless      whether headless launch is supported
 * @param supportsHeaded        whether headed (visible UI) launch is supported
 * @param supportsRemote        whether connecting to a remote browser endpoint
 *                              is supported
 * @param supportsDownloads     whether file downloads can be
 *                              intercepted/tracked
 * @param supportsUploads       whether file uploads can be performed
 * @param supportsVideo         whether session video recording is supported
 * @param supportsHar           whether HAR (network) capture is supported
 * @param supportsTracing       whether provider-native execution tracing is
 *                              supported
 * @param supportsGeolocation   whether geolocation overrides are supported
 * @param supportsPermissions   whether browser permission grants (camera,
 *                              notifications, ...) are supported
 * @param maxConcurrentContexts maximum number of concurrent BrowserContexts a
 *                              single runtime instance can host, or -1 if
 *                              unbounded
 */
public record BrowserCapabilities(
        String providerName,
        Set<BrowserType> supportedTypes,
        boolean supportsHeadless,
        boolean supportsHeaded,
        boolean supportsRemote,
        boolean supportsDownloads,
        boolean supportsUploads,
        boolean supportsVideo,
        boolean supportsHar,
        boolean supportsTracing,
        boolean supportsGeolocation,
        boolean supportsPermissions,
        int maxConcurrentContexts) {

    public BrowserCapabilities {
        Objects.requireNonNull(providerName, "providerName must not be null");
        if (providerName.isBlank()) {
            throw new IllegalArgumentException("providerName must not be blank");
        }
        supportedTypes = supportedTypes == null || supportedTypes.isEmpty()
                ? Set.of()
                : Set.copyOf(supportedTypes);
        if (maxConcurrentContexts < -1) {
            throw new IllegalArgumentException("maxConcurrentContexts must be >= -1, was " + maxConcurrentContexts);
        }
    }

    /**
     * @return {@code true} if this provider can launch the given browser type
     */
    public boolean supports(BrowserType type) {
        return supportedTypes.contains(type);
    }
}
