package tech.kayys.batuta.chromium;

import tech.kayys.batuta.api.error.BrowserProviderException;
import tech.kayys.batuta.api.options.BrowserCapabilities;
import tech.kayys.batuta.api.options.BrowserOptions;
import tech.kayys.batuta.api.options.BrowserType;
import tech.kayys.batuta.chromium.cdp.CdpSession;
import tech.kayys.batuta.chromium.cdp.CdpTransportException;
import tech.kayys.batuta.chromium.engine.ChromiumRuntimeEngine;
import tech.kayys.batuta.runtime.spi.BrowserEngineFactory;
import tech.kayys.batuta.runtime.spi.RuntimeEngine;

import java.time.Duration;
import java.util.Set;

/**
 * {@link BrowserEngineFactory} that launches Chromium directly and speaks
 * the Chrome DevTools Protocol to it over a WebSocket -- no subprocess
 * sidecar, no Python, no native/Rust binding, and no dependency on any
 * third-party browser-automation library. This module talks to Chromium
 * itself.
 */
public final class ChromiumBrowserEngineFactory implements BrowserEngineFactory {

    private static final String PROVIDER_NAME = "chromium-cdp";
    private static final Duration DEFAULT_STARTUP_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration DEFAULT_CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration DEFAULT_NAVIGATION_TIMEOUT = Duration.ofSeconds(30);

    @Override
    public String providerName() {
        return PROVIDER_NAME;
    }

    @Override
    public BrowserCapabilities capabilities() {
        return new BrowserCapabilities(
                PROVIDER_NAME,
                Set.of(BrowserType.CHROMIUM),
                true,   // supportsHeadless -- we control the launch flags directly
                true,   // supportsHeaded
                false,  // supportsRemote -- no connect-to-existing-endpoint path yet; nothing in
                        // BrowserOptions currently carries a target ws:// URL to connect to
                false,  // supportsDownloads -- Browser.setDownloadBehavior not wired up (no SPI
                        // method needs it yet; add when one does, same as everything else here)
                false,  // supportsUploads -- unchanged from before
                false,  // supportsVideo -- Page.startScreencast not wired up
                false,  // supportsHar -- unchanged from before
                false,  // supportsTracing -- Tracing domain not wired up
                true,   // supportsGeolocation -- real: Emulation.setGeolocationOverride
                true,   // supportsPermissions -- real: Browser.grantPermissions
                16);
    }

    @Override
    public RuntimeEngine launch(BrowserOptions options) {
        ChromiumProcess process;
        try {
            process = ChromiumProcess.launch(options, DEFAULT_STARTUP_TIMEOUT);
        } catch (BrowserProviderException e) {
            throw e;
        } catch (RuntimeException e) {
            throw BrowserProviderException.unavailable(PROVIDER_NAME, e);
        }
        CdpSession session;
        try {
            session = CdpSession.connect(process.webSocketUrl(), DEFAULT_CONNECT_TIMEOUT);
        } catch (CdpTransportException e) {
            process.close();
            throw BrowserProviderException.unavailable(PROVIDER_NAME, e);
        }
        Duration navigationTimeout = options.navigationTimeout() != null
                ? options.navigationTimeout()
                : DEFAULT_NAVIGATION_TIMEOUT;
        return new ChromiumRuntimeEngine(process, session, navigationTimeout);
    }
}
