package tech.kayys.batuta.mcp.session;

import tech.kayys.batuta.runtime.spi.ContextEngine;
import tech.kayys.batuta.runtime.spi.PageEngine;

import java.time.Duration;
import java.util.List;

/**
 * Thin wrapper around a {@link PageEngine} (and optionally a {@link ContextEngine})
 * that provides the MCP request handler with a stable, typed API for performing
 * browser actions.
 *
 * <p>This is the <strong>strongly-typed embedded Java API</strong> for Batuta. Java
 * developers can use this directly to control the browser with compile-time safety
 * and IDE auto-completion, without dealing with any JSON serialisation or the MCP
 * protocol itself.
 *
 * <p>It deliberately avoids exposing {@link PageEngine}'s SPI surface directly, keeping
 * transport and handler code decoupled from the provider layer. When a {@link ContextEngine}
 * is provided, multi-tab management tools (list, new, switch, close) are also available.
 *
 * <p><strong>Example (embedded Java use):</strong>
 * <pre>{@code
 * McpBrowserSession session = new McpBrowserSession(contextEngine, pageEngine);
 *
 * session.navigate("https://example.com", Duration.ofSeconds(30));
 * session.fill("#q", "hello world", Duration.ofSeconds(5));
 * session.click("[name=btnK]", Duration.ofSeconds(5));
 * System.out.println(session.accessibilityTree(-1));
 * }</pre>
 */
public final class McpBrowserSession {

    private final ContextEngine context;
    private PageEngine page;

    /**
     * Creates a session backed by both a context (for tab management) and a page.
     *
     * @param context the isolated browsing context — provides tab management tools
     * @param page    the active page/tab — provides all page interaction tools
     */
    public McpBrowserSession(ContextEngine context, PageEngine page) {
        this.context = context;
        this.page = page;
    }

    /**
     * Creates a session with only a page; tab management tools will throw.
     *
     * @param page the active page/tab
     */
    public McpBrowserSession(PageEngine page) {
        this(null, page);
    }

    // -- Navigation -----------------------------------------------------------

    /**
     * Navigates the active page to {@code url} and returns the final URL after
     * all redirects.
     *
     * @param url     the URL to navigate to
     * @param timeout maximum time to wait for the page load event
     * @return the final URL of the loaded page
     */
    public String navigate(String url, Duration timeout) {
        page.navigate(url, timeout);
        return page.currentUrl();
    }

    /** @return the active page's current URL. */
    public String currentUrl() { return page.currentUrl(); }

    /** @return the active page's current document title. */
    public String currentTitle() { return page.currentTitle(); }

    /** @return the active page's full HTML content. */
    public String content() { return page.content(); }

    // -- Element Interaction --------------------------------------------------

    /**
     * Clicks the element matching {@code selector}.
     * Automatically scrolls the element into view and uses real mouse events
     * with human-like delays to avoid bot detection.
     *
     * @param selector a CSS selector
     * @param timeout  maximum time to wait for the element to be present
     */
    public void click(String selector, Duration timeout) {
        page.click(selector, timeout);
    }

    /**
     * Double-clicks the element matching {@code selector} using native mouse events.
     *
     * @param selector a CSS selector
     * @param timeout  maximum time to wait for the element to be present
     */
    public void doubleClick(String selector, Duration timeout) {
        page.doubleClick(selector, timeout);
    }

    /**
     * Types {@code text} into the element matching {@code selector}, character
     * by character with a 50ms delay between each keystroke (human simulation).
     *
     * @param selector a CSS selector for the input element
     * @param text     the text to type
     * @param timeout  maximum time to wait for the element to be present
     */
    public void fill(String selector, String text, Duration timeout) {
        page.fill(selector, text, timeout);
    }

    /**
     * Moves the mouse cursor to hover over the element matching {@code selector}.
     * Useful for triggering hover-activated tooltips or dropdown menus.
     *
     * @param selector a CSS selector
     * @param timeout  maximum time to wait for the element to be present
     */
    public void hover(String selector, Duration timeout) {
        page.hover(selector, timeout);
    }

    /**
     * Scrolls the element matching {@code selector} into the visible viewport.
     *
     * @param selector a CSS selector
     * @param timeout  maximum time to wait for the element to be present
     */
    public void scrollIntoView(String selector, Duration timeout) {
        page.scrollIntoView(selector, timeout);
    }

    /**
     * Blocks until the element matching {@code selector} appears in the DOM.
     *
     * @param selector a CSS selector
     * @param timeout  maximum time to wait
     */
    public void waitForSelector(String selector, Duration timeout) {
        page.waitForSelector(selector, timeout);
    }

    /**
     * Presses a keyboard key (e.g. {@code "Enter"}, {@code "Escape"}, {@code "Tab"}).
     * If {@code selector} is non-blank, the element is focused first.
     *
     * @param selector a CSS selector for the element to focus, or blank to use current focus
     * @param key      the key name (CDP key event key, e.g. "Enter")
     * @param timeout  maximum time to wait for the element if selector is specified
     */
    public void pressKey(String selector, String key, Duration timeout) {
        page.pressKey(selector, key, timeout);
    }

    /**
     * Selects one or more options in a {@code <select>} element.
     *
     * @param selector a CSS selector for the select element
     * @param values   the option values to select
     * @param timeout  maximum time to wait for the element
     */
    public void selectOption(String selector, List<String> values, Duration timeout) {
        page.selectOption(selector, values, timeout);
    }

    /**
     * Performs a drag-and-drop from the source element to the target element,
     * moving the mouse in realistic steps.
     *
     * @param sourceSelector a CSS selector for the element to drag
     * @param targetSelector a CSS selector for the drop target
     * @param timeout        maximum time to wait for both elements to be present
     */
    public void dragAndDrop(String sourceSelector, String targetSelector, Duration timeout) {
        page.dragAndDrop(sourceSelector, targetSelector, timeout);
    }

    // -- Extraction -----------------------------------------------------------

    /**
     * Returns the inner text content of the first element matching {@code selector}.
     *
     * @param selector a CSS selector
     * @param timeout  maximum time to wait for the element
     * @return the plain text content of the element
     */
    public String textContent(String selector, Duration timeout) {
        return page.textContent(selector, timeout);
    }

    /**
     * Evaluates a JavaScript expression in the page context and returns the result
     * as a string.
     *
     * @param expression a JavaScript expression (e.g., {@code "document.querySelector('h1').innerText"})
     * @return the string-coerced result of the expression
     */
    public String evaluate(String expression) {
        return page.evaluate(expression, String.class);
    }

    /**
     * Returns a compact accessibility tree of the page, filtered to only
     * semantically meaningful nodes (buttons, inputs, headings, links, etc.).
     *
     * <p>This is the recommended tool for an AI agent to understand the page
     * structure because it is far more token-efficient than the raw HTML returned
     * by {@link #content()}.
     *
     * <p>Each node in the returned JSON array has the shape:
     * <pre>{@code {"id": "...", "role": "button", "name": "Submit", "domId": 123}}</pre>
     *
     * @param maxDepth maximum tree depth (-1 for full tree)
     * @return a JSON array string of accessible node descriptors
     */
    public String accessibilityTree(int maxDepth) {
        return page.accessibilityTree(maxDepth);
    }

    // -- Media ----------------------------------------------------------------

    /**
     * Replaces the file list for a file input element.
     *
     * @param selector a CSS selector targeting an {@code <input type="file">}
     * @param filePaths list of absolute file paths to upload
     * @param timeout maximum time to wait for the element
     */
    public void setInputFiles(String selector, List<java.nio.file.Path> filePaths, Duration timeout) {
        page.setInputFiles(selector, filePaths, timeout);
    }

    // -- Introspection / Diagnostics ------------------------------------------

    /**
     * Takes a screenshot of the current viewport or the full page.
     *
     * @param fullPage true to capture the entire scrollable page height
     * @return PNG bytes
     */
    public byte[] screenshot(boolean fullPage) {
        return page.screenshot(fullPage);
    }

    /** Convenience overload that captures the full page. */
    public byte[] screenshot() {
        return page.screenshot(true);
    }

    /**
     * Generates a PDF of the current page using print CSS media rules.
     *
     * @return PDF bytes
     */
    public byte[] pdf() {
        return page.pdf();
    }

    /**
     * Returns a snapshot of console messages logged by the page since navigation.
     */
    public List<PageEngine.ConsoleMessage> consoleMessages() {
        return page.consoleMessages();
    }

    /**
     * Returns a snapshot of network requests made by the page since navigation.
     */
    public List<PageEngine.NetworkRequest> networkRequests() {
        return page.networkRequests();
    }

    // -- Upload / Download ----------------------------------------------------

    /**
     * Configures the browser to save all subsequent downloads to {@code downloadDir}.
     * After calling this, trigger the download action in the page (e.g. click a link),
     * and the file will be saved to the specified directory.
     *
     * @param downloadDir absolute path to the directory where files should be saved
     */
    public void setDownloadBehavior(String downloadDir) {
        page.setDownloadBehavior(downloadDir);
    }

    // -- Tab Management -------------------------------------------------------

    /**
     * Lists all open tabs in the current browser context.
     *
     * @return a list of tab snapshots, each with targetId, URL, and title
     * @throws IllegalStateException if this session was created without a context
     */
    public List<ContextEngine.TabInfo> listTabs() {
        requireContext("listTabs");
        return context.listTabs();
    }

    /**
     * Opens a new tab navigated to {@code url}.
     * The new tab is registered in the context; use {@link #switchTab(String)} to
     * make it the active tab for subsequent operations.
     *
     * @param url the initial URL to navigate to; use {@code "about:blank"} for a blank tab
     * @return the CDP target ID of the new tab, needed for {@link #switchTab(String)}
     * @throws IllegalStateException if this session was created without a context
     */
    public String newTab(String url) {
        requireContext("newTab");
        return context.newTab(url);
    }

    /**
     * Switches the active page to the tab identified by {@code targetId}.
     * All subsequent page operations will be performed against this tab.
     *
     * @param targetId the CDP target ID returned by {@link #newTab(String)} or
     *                 from a {@link ContextEngine.TabInfo} returned by {@link #listTabs()}
     * @throws tech.kayys.batuta.api.error.BrowserActionException if the tab doesn't exist
     * @throws IllegalStateException if this session was created without a context
     */
    public void switchTab(String targetId) {
        requireContext("switchTab");
        this.page = context.switchTab(targetId);
    }

    /**
     * Closes the tab identified by {@code targetId}.
     *
     * @param targetId the CDP target ID of the tab to close
     * @throws IllegalStateException if this session was created without a context
     */
    public void closeTab(String targetId) {
        requireContext("closeTab");
        context.closeTab(targetId);
    }

    // -- Lifecycle ------------------------------------------------------------

    /** @return {@code true} if the active page has been closed. */
    public boolean isClosed() { return page.isClosed(); }

    /**
     * Returns the CDP target ID of the currently active tab.
     * This is useful for saving/restoring which tab is active.
     *
     * @return the target ID string
     */
    public String activeTabId() { return page.targetId(); }

    // -- Private helpers ------------------------------------------------------

    private void requireContext(String method) {
        if (context == null) {
            throw new IllegalStateException(
                    "Tab management method '" + method + "' requires a ContextEngine. " +
                    "Create McpBrowserSession with McpBrowserSession(contextEngine, pageEngine).");
        }
    }
}
