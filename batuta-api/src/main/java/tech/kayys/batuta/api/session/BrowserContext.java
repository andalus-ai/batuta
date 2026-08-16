package tech.kayys.batuta.api.session;

import tech.kayys.batuta.api.id.ContextId;
import tech.kayys.batuta.api.id.SessionId;
import tech.kayys.batuta.api.options.ViewportSize;

import java.util.List;

/**
 * An isolated browsing partition (analogous to a Playwright
 * {@code BrowserContext} or an incognito window): its own cookie jar,
 * storage, and set of tabs, independent of other contexts from the same
 * underlying browser process. A {@link BrowserSession} owns exactly one
 * primary context for the lifetime of the session.
 */
public interface BrowserContext {

    /** @return the unique identifier of this context. */
    ContextId id();

    /** @return the id of the session that owns this context. */
    SessionId sessionId();

    /** @return all tabs currently open in this context, in tab-strip order. */
    List<BrowserTab> tabs();

    /**
     * Opens a new tab (and its underlying page) in this context and makes it
     * active.
     */
    BrowserTab newTab();

    /**
     * @return the configured default viewport size for new pages in this context.
     */
    ViewportSize viewport();

    /** @return the current cookie jar for this context. */
    List<CookieData> cookies();

    /** Adds or overwrites the given cookies in this context's cookie jar. */
    void addCookies(List<CookieData> cookies);

    /** Removes all cookies from this context. */
    void clearCookies();

    /**
     * Serializes this context's storage state (cookies + localStorage)
     * so it can be persisted into a {@link BrowserProfile} for reuse by
     * a later session.
     *
     * @return an opaque, provider-defined storage-state blob
     */
    String storageState();

    /**
     * Grants the given browser permissions (e.g. {@code "geolocation"},
     * {@code "notifications"}) for this context.
     */
    void grantPermissions(List<String> permissions);

    /** Overrides the reported geolocation for this context. */
    void setGeolocation(double latitude, double longitude);

    /** @return {@code true} if this context has been closed. */
    boolean isClosed();

    /** Closes this context and every tab/page within it. Idempotent. */
    void close();
}
