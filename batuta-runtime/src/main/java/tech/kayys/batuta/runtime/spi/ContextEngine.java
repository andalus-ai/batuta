package tech.kayys.batuta.runtime.spi;

import tech.kayys.batuta.api.session.CookieData;

import java.util.List;

/**
 * The minimal raw operations a browser provider must supply for a single
 * isolated browsing context (cookie jar, storage, permission grants, and
 * the ability to open new pages within it). Wrapped by
 * {@code DefaultBrowserContext} to implement
 * {@link tech.kayys.batuta.api.session.BrowserContext}, which adds tab
 * bookkeeping (index/active-tab tracking) on top.
 */
public interface ContextEngine {

    /**
     * Opens a new page within this context.
     *
     * @throws tech.kayys.batuta.api.error.BrowserSessionException if the page cannot be created (e.g. context already closed)
     */
    PageEngine newPage();

    /** @return the current cookie jar for this context. */
    List<CookieData> cookies();

    /** Adds or overwrites the given cookies in this context's cookie jar. */
    void addCookies(List<CookieData> cookies);

    /** Removes all cookies from this context. */
    void clearCookies();

    /** @return an opaque, provider-defined storage-state blob (cookies + localStorage). */
    String storageState();

    /** Grants the given browser permissions for this context. */
    void grantPermissions(List<String> permissions);

    /** Overrides the reported geolocation for this context. */
    void setGeolocation(double latitude, double longitude);

    /** @return {@code true} if the underlying engine reports this context as closed. */
    boolean isClosed();

    /** Closes the underlying engine context and every page within it. Idempotent. */
    void close();

    // -- Tab management -------------------------------------------------------

    /**
     * Opens a new tab navigated to {@code url} and returns its target ID.
     * The new tab becomes the active page within this context.
     *
     * @param url the initial URL to navigate to, or {@code "about:blank"} for a blank tab
     * @return the targetId of the newly created tab
     */
    String newTab(String url);

    /**
     * Returns a snapshot of all currently open tab IDs and their URLs in
     * this context, in creation order.
     *
     * @return list of {@link TabInfo} records describing each open tab
     */
    java.util.List<TabInfo> listTabs();

    /**
     * Makes the tab with the given {@code targetId} the active page,
     * routing subsequent page operations to it.
     *
     * @param targetId the CDP targetId of the tab to switch to
     * @throws tech.kayys.batuta.api.error.BrowserActionException if no tab with that ID exists
     */
    PageEngine switchTab(String targetId);

    /**
     * Closes the tab with the given {@code targetId}.
     *
     * @param targetId the CDP targetId of the tab to close
     */
    void closeTab(String targetId);

    /**
     * Lightweight snapshot of an open browser tab.
     *
     * @param targetId the CDP target ID, stable for the tab's lifetime
     * @param url      the current URL of the tab
     * @param title    the current document title of the tab
     */
    record TabInfo(String targetId, String url, String title) {}
}
