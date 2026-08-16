package tech.kayys.batuta.api.session;

import tech.kayys.batuta.api.id.TabId;

/**
 * A caller-facing tab handle within a {@link BrowserContext}. In most
 * providers this maps 1:1 to a {@link BrowserPage}; it is kept as a
 * distinct type so that "list of open tabs" and "switch to tab N"
 * (as required by {@code SwitchTabAction} / {@code CloseTabAction})
 * have a stable identity independent of page navigation, since a page's
 * URL and title change constantly but its tab identity should not.
 */
public interface BrowserTab {

    /** @return the unique identifier of this tab. */
    TabId id();

    /** @return zero-based position of this tab within its context's tab strip. */
    int index();

    /** @return {@code true} if this is the currently focused/foreground tab. */
    boolean active();

    /** @return the page currently loaded in this tab. */
    BrowserPage page();

    /** Brings this tab to the foreground, making it the active tab. */
    void activate();

    /** Closes this tab (and its underlying page). Idempotent. */
    void close();

    /** @return {@code true} if this tab has been closed. */
    boolean isClosed();
}
