package tech.kayys.batuta.api.session;

import tech.kayys.batuta.api.id.PageId;

import java.time.Duration;
import java.util.List;

/**
 * Low-level handle to a single browser page/document. This interface
 * knows nothing about AI, planning, or MCP — it is a thin, provider-agnostic
 * abstraction over "one tab's worth of browser". Concrete implementations
 * live in {@code batuta-playwright} (and, in future, other
 * providers) and are never constructed directly by callers; obtain one
 * via {@link BrowserContext#newPage()} or {@link BrowserSession#currentPage()}.
 *
 * <p>
 * Higher-level operations (click, type, extract, screenshot, ...) are
 * modeled as {@code BrowserAction}s in {@code batuta-api.action}
 * and {@code batuta-tools}, not as methods here, so that every
 * such operation uniformly gets validation, retry, audit logging, and
 * structured error handling.
 */
public interface BrowserPage {

    /** @return the unique identifier of this page. */
    PageId id();

    /** @return the id of the context that owns this page. */
    tech.kayys.batuta.api.id.ContextId contextId();

    /** @return the page's current URL. */
    String url();

    /** @return the page's current document title. */
    String title();

    /**
     * Navigates this page to the given URL, waiting up to {@code timeout}
     * for the navigation to complete.
     *
     * @return a {@link NavigationEntry} describing the completed navigation
     * @throws tech.kayys.batuta.api.error.BrowserNavigationException if navigation
     *                                                                fails outright
     * @throws tech.kayys.batuta.api.error.BrowserTimeoutException    if navigation
     *                                                                does not
     *                                                                complete
     *                                                                within
     *                                                                {@code timeout}
     */
    NavigationEntry navigate(String url, Duration timeout);

    /** @return the full navigation history for this page, oldest first. */
    List<NavigationEntry> navigationHistory();

    /** @return the current full HTML document content. */
    String content();

    /**
     * Evaluates a JavaScript expression in the page context and returns
     * the result coerced to {@code resultType}.
     *
     * @throws tech.kayys.batuta.api.error.BrowserActionException if evaluation
     *                                                            throws or the
     *                                                            result cannot be
     *                                                            coerced
     */
    <T> T evaluate(String script, Class<T> resultType);

    void click(String selector, Duration timeout);
    void doubleClick(String selector, Duration timeout);
    void dragAndDrop(String source, String target, Duration timeout);
    String textContent(String selector, Duration timeout);
    void hover(String selector, Duration timeout);
    void pressKey(String selector, String key, Duration timeout);
    byte[] pdf();
    byte[] screenshot(boolean fullPage);
    void scrollIntoView(String selector, Duration timeout);
    void selectOption(String selector, List<String> values, Duration timeout);
    void fill(String selector, String text, Duration timeout);
    void setInputFiles(String selector, List<java.nio.file.Path> files, Duration timeout);
    void waitForSelector(String selector, Duration timeout);

    /**
     * @return {@code true} if this page has been closed and is no longer usable.
     */
    boolean isClosed();

    /** Closes this page. Idempotent. */
    void close();
}
