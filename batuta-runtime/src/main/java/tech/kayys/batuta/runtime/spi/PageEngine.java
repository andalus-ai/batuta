package tech.kayys.batuta.runtime.spi;

import tech.kayys.batuta.api.session.NavigationEntry;

import java.time.Duration;

/**
 * The minimal raw operations a browser provider (Playwright, Rustwright,
 * a future remote provider, ...) must supply for a single page/tab.
 * {@code batuta-runtime}'s {@code DefaultBrowserPage} wraps one
 * of these to implement the public
 * {@link tech.kayys.batuta.api.session.BrowserPage}
 * contract, adding navigation-history bookkeeping on top.
 *
 * <p>
 * This is a Port in the Clean Architecture sense: a provider module
 * is an Adapter that implements it against its own engine (e.g. calls
 * into a Rustwright sidecar process over IPC) without this module ever
 * knowing that engine exists.
 */
public interface PageEngine {

    /**
     * Navigates to {@code url}, blocking (the calling virtual thread, not
     * a platform thread) until navigation completes or {@code timeout} elapses.
     *
     * @throws tech.kayys.batuta.api.error.BrowserNavigationException if navigation
     *                                                                fails
     * @throws tech.kayys.batuta.api.error.BrowserTimeoutException    if
     *                                                                {@code timeout}
     *                                                                elapses first
     */
    NavigationEntry navigate(String url, Duration timeout);

    /** @return the page's current URL, as reported by the engine right now. */
    String currentUrl();

    /**
     * @return the page's current document title, as reported by the engine right
     *         now.
     */
    String currentTitle();

    /** @return the full current HTML document content. */
    String content();

    /**
     * Evaluates a JavaScript expression in the page context.
     *
     * @throws tech.kayys.batuta.api.error.BrowserActionException if evaluation
     *                                                            throws or the
     *                                                            result cannot be
     *                                                            coerced to
     *                                                            {@code resultType}
     */
    <T> T evaluate(String script, Class<T> resultType);

    /**
     * @return {@code true} if the underlying engine reports this page as closed.
     */
    boolean isClosed();

    /** Closes the underlying engine page. Idempotent. */
    void close();

    // --- element interaction: mirrors the additions on BrowserPage; see that
    // interface's javadoc for the semantics each method must provide.

    void click(String selector, Duration timeout);

    void doubleClick(String selector, Duration timeout);

    void hover(String selector, Duration timeout);

    void fill(String selector, String text, Duration timeout);

    void selectOption(String selector, java.util.List<String> values, Duration timeout);

    void waitForSelector(String selector, Duration timeout);

    void dragAndDrop(String sourceSelector, String targetSelector, Duration timeout);

    void pressKey(String selector, String key, Duration timeout);

    void scrollIntoView(String selector, Duration timeout);

    void setInputFiles(String selector, java.util.List<java.nio.file.Path> filePaths, Duration timeout);

    byte[] screenshot(boolean fullPage);

    byte[] pdf();

    String textContent(String selector, Duration timeout);

    /**
     * Returns a simplified accessibility tree for the current page.
     *
     * <p>Uses the CDP {@code Accessibility.getFullAXTree} domain to return a
     * structured, agent-friendly representation of the page — only the
     * interactable nodes (buttons, links, inputs, headings, etc.) rather
     * than the full raw DOM. This is far more token-efficient than
     * {@link #content()} for AI agent decision-making.
     *
     * @param maxDepth maximum tree depth to return; -1 for full tree
     * @return a JSON string representing the accessibility node tree
     */
    String accessibilityTree(int maxDepth);

    /**
     * Returns the unique target/tab ID for this page, usable with
     * context-level tab management methods.
     */
    String targetId();

    /**
     * Configures the browser to save downloads to the given directory.
     * After calling this, the agent can trigger a download and retrieve the
     * resulting file path.
     *
     * @param downloadDir the absolute path to save downloaded files to
     */
    void setDownloadBehavior(String downloadDir);

    /**
     * Returns a snapshot of console messages logged by the page since navigation.
     *
     * @return list of console messages
     */
    java.util.List<ConsoleMessage> consoleMessages();

    /**
     * Returns a snapshot of network requests made by the page since navigation.
     *
     * @return list of network requests
     */
    java.util.List<NetworkRequest> networkRequests();

    /** Snapshot of a JavaScript console message or uncaught exception. */
    record ConsoleMessage(String type, String text, String url, int line) {}

    /** Snapshot of an HTTP request made by the page. */
    record NetworkRequest(String method, String url, String status, String type) {}
}
