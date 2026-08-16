package tech.kayys.batuta.chromium.engine;

import tech.kayys.batuta.api.error.BrowserActionException;
import tech.kayys.batuta.api.error.BrowserSessionException;
import tech.kayys.batuta.api.options.BrowserOptions;
import tech.kayys.batuta.api.options.ViewportSize;
import tech.kayys.batuta.api.session.CookieData;
import tech.kayys.batuta.chromium.cdp.CdpException;
import tech.kayys.batuta.chromium.cdp.CdpSession;
import tech.kayys.batuta.chromium.cdp.CdpTimeoutException;
import tech.kayys.batuta.chromium.cdp.json.Json;
import tech.kayys.batuta.runtime.spi.ContextEngine;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Wraps a real, isolated CDP browser context ({@code Target.createBrowserContext}).
 *
 * <p>Every context is genuinely isolated at the Chromium level, and cookies,
 * permissions, and geolocation are all real, native CDP calls ({@code
 * Storage.*Cookies}, {@code Browser.grantPermissions}, {@code
 * Emulation.setGeolocationOverride}) -- CDP has always exposed all of this
 * directly.
 *
 * <h2>Per-page vs per-context CDP calls</h2>
 * A subtlety worth documenting: viewport, user agent, locale, timezone, and
 * geolocation are CDP {@code Emulation.*}/{@code Network.*} calls that apply
 * to one *attached target session*, not to a browser context as a whole --
 * there's no "set the default viewport for this context" command. So this
 * class remembers the {@link BrowserOptions} it was created with and
 * (re-)applies them to every page as it's created in {@link #newPage()},
 * and {@link #setGeolocation} additionally re-applies immediately to every
 * currently-open page, matching the effective behavior callers expect from
 * a context-level setting.
 */
public final class ChromiumContextEngine implements ContextEngine {

    private final String browserContextId;
    private final CdpSession session;
    private final BrowserOptions options;
    private final Duration defaultTimeout;
    private final Set<ChromiumPageEngine> pages = ConcurrentHashMap.newKeySet();
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private volatile double geolocationLatitude = Double.NaN;
    private volatile double geolocationLongitude = Double.NaN;

    public ChromiumContextEngine(String browserContextId, CdpSession session, BrowserOptions options, Duration defaultTimeout) {
        this.browserContextId = browserContextId;
        this.session = session;
        this.options = options;
        this.defaultTimeout = defaultTimeout;
    }

    @Override
    public ChromiumPageEngine newPage() {
        requireOpen();
        String targetId = createTarget();
        String pageSessionId = attach(targetId);
        try {
            call(pageSessionId, "Page.enable", Map.of());
            applyEmulation(pageSessionId);
        } catch (RuntimeException e) {
            // don't leak a half-configured target if setup failed partway through
            try {
                call(null, "Target.closeTarget", Map.of("targetId", targetId));
            } catch (RuntimeException ignored) {
                // best-effort cleanup after an already-failing setup
            }
            throw e;
        }
        ChromiumPageEngine page = new ChromiumPageEngine(targetId, pageSessionId, session, defaultTimeout);
        pages.add(page);
        return page;
    }

    @Override
    public List<CookieData> cookies() {
        requireOpen();
        Map<String, Object> response = call(null, "Storage.getCookies", Map.of("browserContextId", browserContextId));
        Object cookiesObj = response.get("cookies");
        List<CookieData> result = new ArrayList<>();
        if (cookiesObj instanceof List<?> list) {
            for (Object entry : list) {
                if (entry instanceof Map<?, ?> cookie) {
                    result.add(toCookieData(cookie));
                }
            }
        }
        return result;
    }

    @Override
    public void addCookies(List<CookieData> cookies) {
        requireOpen();
        List<Map<String, Object>> wire = new ArrayList<>();
        for (CookieData cookie : cookies) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("name", cookie.name());
            entry.put("value", cookie.value());
            entry.put("domain", cookie.domain());
            entry.put("path", cookie.path());
            entry.put("httpOnly", cookie.httpOnly());
            entry.put("secure", cookie.secure());
            if (cookie.sameSite() != null) {
                entry.put("sameSite", cookie.sameSite());
            }
            cookie.expires().ifPresent(instant -> entry.put("expires", (double) instant.getEpochSecond()));
            wire.add(entry);
        }
        call(null, "Storage.setCookies", Map.of("cookies", wire, "browserContextId", browserContextId));
    }

    @Override
    public void clearCookies() {
        requireOpen();
        call(null, "Storage.clearCookies", Map.of("browserContextId", browserContextId));
    }

    /**
     * Cookies only. Real per-origin localStorage/sessionStorage capture
     * (what Playwright's own {@code storageState()} bundles in alongside
     * cookies) isn't implemented in this pass -- it requires walking
     * {@code DOMStorage.getDOMStorageItems} across every origin any page in
     * this context has visited, which needs at least one open page per
     * origin to query. Documented here rather than silently omitted.
     */
    @Override
    public String storageState() {
        requireOpen();
        List<CookieData> cookieList = cookies();
        List<Object> wireCookies = new ArrayList<>();
        for (CookieData cookie : cookieList) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("name", cookie.name());
            entry.put("value", cookie.value());
            entry.put("domain", cookie.domain());
            entry.put("path", cookie.path());
            wireCookies.add(entry);
        }
        return Json.write(Map.of("cookies", wireCookies, "origins", List.of()));
    }

    @Override
    public void grantPermissions(List<String> permissions) {
        requireOpen();
        call(null, "Browser.grantPermissions", Map.of(
                "permissions", permissions,
                "browserContextId", browserContextId));
    }

    @Override
    public void setGeolocation(double latitude, double longitude) {
        requireOpen();
        this.geolocationLatitude = latitude;
        this.geolocationLongitude = longitude;
        for (ChromiumPageEngine page : pages) {
            if (!page.isClosed()) {
                applyGeolocation(page.sessionId(), latitude, longitude);
            }
        }
    }

    @Override
    public boolean isClosed() {
        return closed.get();
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        for (ChromiumPageEngine page : pages) {
            try {
                page.close();
            } catch (RuntimeException ignored) {
                // best-effort: continue closing the remaining pages regardless
            }
        }
        pages.clear();
        try {
            call(null, "Target.disposeBrowserContext", Map.of("browserContextId", browserContextId));
        } catch (RuntimeException ignored) {
            // the browser itself may already be shutting down
        }
    }

    // -- Tab management -------------------------------------------------------

    /**
     * Opens a new tab in this context, navigates it to {@code url}, and returns
     * the new CDP target ID. The new tab is tracked internally.
     */
    @Override
    public String newTab(String url) {
        requireOpen();
        String effectiveUrl = (url == null || url.isBlank()) ? "about:blank" : url;
        Map<String, Object> response = call(null, "Target.createTarget", Map.of(
                "url", effectiveUrl,
                "browserContextId", browserContextId));
        Object targetId = response.get("targetId");
        if (!(targetId instanceof String id)) {
            throw tech.kayys.batuta.api.error.BrowserSessionException.creationFailed("Target.createTarget returned no targetId", null);
        }
        // Attach and configure the new page so stealth & emulation apply
        String pageSessionId = attach(id);
        try {
            call(pageSessionId, "Page.enable", Map.of());
            applyEmulation(pageSessionId);
        } catch (RuntimeException e) {
            try { call(null, "Target.closeTarget", Map.of("targetId", id)); } catch (RuntimeException ignored) {}
            throw e;
        }
        ChromiumPageEngine page = new ChromiumPageEngine(id, pageSessionId, session, defaultTimeout);
        pages.add(page);
        return id;
    }

    /**
     * Returns a snapshot of all currently open tabs in this context.
     */
    @Override
    public java.util.List<ContextEngine.TabInfo> listTabs() {
        requireOpen();
        java.util.List<ContextEngine.TabInfo> result = new java.util.ArrayList<>();
        for (ChromiumPageEngine page : pages) {
            if (!page.isClosed()) {
                String url;
                String title;
                try {
                    url = page.currentUrl();
                    title = page.currentTitle();
                } catch (RuntimeException e) {
                    url = "unknown";
                    title = "";
                }
                result.add(new ContextEngine.TabInfo(page.targetId(), url, title));
            }
        }
        return result;
    }

    /**
     * Finds the already-attached {@link ChromiumPageEngine} for the given target ID.
     * This allows the agent's active session to be switched to a different tab.
     */
    @Override
    public ChromiumPageEngine switchTab(String targetId) {
        requireOpen();
        for (ChromiumPageEngine page : pages) {
            if (page.targetId().equals(targetId) && !page.isClosed()) {
                // Bring the target into focus via CDP so the browser UI reflects the switch
                try {
                    call(null, "Target.activateTarget", Map.of("targetId", targetId));
                } catch (RuntimeException ignored) { /* best-effort, non-fatal */ }
                return page;
            }
        }
        throw tech.kayys.batuta.api.error.BrowserActionException.executionFailed(
                tech.kayys.batuta.api.action.ActionType.SWITCH_TAB,
                "No open tab found with targetId: " + targetId, null);
    }

    /**
     * Closes the tab with the given {@code targetId} and removes it from tracking.
     */
    @Override
    public void closeTab(String targetId) {
        requireOpen();
        for (ChromiumPageEngine page : new java.util.ArrayList<>(pages)) {
            if (page.targetId().equals(targetId)) {
                page.close();
                pages.remove(page);
                return;
            }
        }
        // Gracefully ignore if already closed / not found
    }

    // -- internal helpers ----------------------------------------------------

    private String createTarget() {
        Map<String, Object> response = call(null, "Target.createTarget", Map.of(
                "url", "about:blank",
                "browserContextId", browserContextId));
        Object targetId = response.get("targetId");
        if (!(targetId instanceof String id)) {
            throw BrowserSessionException.creationFailed("Target.createTarget returned no targetId", null);
        }
        return id;
    }

    private String attach(String targetId) {
        Map<String, Object> response = call(null, "Target.attachToTarget", Map.of(
                "targetId", targetId,
                "flatten", true));
        Object sessionId = response.get("sessionId");
        if (!(sessionId instanceof String id)) {
            throw BrowserSessionException.creationFailed("Target.attachToTarget returned no sessionId", null);
        }
        return id;
    }

    private void applyEmulation(String pageSessionId) {
        ViewportSize viewport = options.viewport();
        if (viewport != null) {
            call(pageSessionId, "Emulation.setDeviceMetricsOverride", Map.of(
                    "width", (double) viewport.width(),
                    "height", (double) viewport.height(),
                    "deviceScaleFactor", 1.0,
                    "mobile", false));
        }
        Optional<String> userAgent = options.userAgent();
        if (userAgent.isPresent()) {
            call(pageSessionId, "Network.setUserAgentOverride", Map.of("userAgent", userAgent.get()));
        }
        Optional<String> locale = options.locale();
        if (locale.isPresent()) {
            call(pageSessionId, "Emulation.setLocaleOverride", Map.of("locale", locale.get()));
        }
        Optional<String> timezoneId = options.timezoneId();
        if (timezoneId.isPresent()) {
            call(pageSessionId, "Emulation.setTimezoneOverride", Map.of("timezoneId", timezoneId.get()));
        }
        if (options.ignoreHttpsErrors()) {
            call(pageSessionId, "Security.setIgnoreCertificateErrors", Map.of("ignore", true));
        }
        if (!Double.isNaN(geolocationLatitude)) {
            applyGeolocation(pageSessionId, geolocationLatitude, geolocationLongitude);
        }

        String stealthScript = "Object.defineProperty(navigator, 'webdriver', { get: () => undefined }); " +
                "window.chrome = { runtime: {} }; " +
                "Object.defineProperty(navigator, 'plugins', { get: () => [1, 2, 3] });";
        call(pageSessionId, "Page.addScriptToEvaluateOnNewDocument", Map.of("source", stealthScript));
    }

    private void applyGeolocation(String pageSessionId, double latitude, double longitude) {
        call(pageSessionId, "Emulation.setGeolocationOverride", Map.of(
                "latitude", latitude,
                "longitude", longitude,
                "accuracy", 1.0));
    }

    private void requireOpen() {
        if (closed.get()) {
            throw BrowserSessionException.contextClosed(new tech.kayys.batuta.api.id.ContextId(browserContextId), null);
        }
    }

    private Map<String, Object> call(String sessionId, String method, Map<String, Object> params) {
        try {
            return session.sendAndWait(sessionId, method, params, defaultTimeout);
        } catch (CdpTimeoutException e) {
            throw BrowserActionException.executionFailed(tech.kayys.batuta.api.action.ActionType.NAVIGATE,
                    method + " timed out", e);
        } catch (CdpException e) {
            throw BrowserActionException.executionFailed(tech.kayys.batuta.api.action.ActionType.NAVIGATE,
                    method + ": " + e.getMessage(), e);
        }
    }

    private static CookieData toCookieData(Map<?, ?> cookie) {
        Optional<Instant> expires = Optional.empty();
        if (cookie.get("expires") instanceof Double seconds && seconds > 0) {
            expires = Optional.of(Instant.ofEpochSecond(seconds.longValue()));
        }
        return new CookieData(
                String.valueOf(cookie.get("name")),
                String.valueOf(cookie.get("value")),
                String.valueOf(cookie.get("domain")),
                String.valueOf(cookie.get("path")),
                expires,
                Boolean.TRUE.equals(cookie.get("httpOnly")),
                Boolean.TRUE.equals(cookie.get("secure")),
                cookie.get("sameSite") == null ? null : cookie.get("sameSite").toString());
    }
}
