package tech.kayys.batuta.runtime.fakes;

import tech.kayys.batuta.api.session.NavigationEntry;
import tech.kayys.batuta.runtime.spi.PageEngine;

import java.time.Duration;
import java.time.Instant;

/**
 * Purely in-memory fake of {@link PageEngine}, used to test the runtime
 * module's own bookkeeping (navigation history, tab management, session
 * lifecycle) without any real browser process or provider binding.
 */
public final class FakePageEngine implements PageEngine {

    private static final java.util.concurrent.atomic.AtomicInteger ID_SEQ = new java.util.concurrent.atomic.AtomicInteger();

    private volatile String currentUrl = "about:blank";
    private volatile String currentTitle = "";
    private volatile boolean closed;
    private final String id = "fake-target-" + ID_SEQ.incrementAndGet();
    public volatile boolean throwOnNextNavigate;

    @Override
    public NavigationEntry navigate(String url, Duration timeout) {
        if (throwOnNextNavigate) {
            throwOnNextNavigate = false;
            throw tech.kayys.batuta.api.error.BrowserNavigationException.of(url, "fake failure", null);
        }
        currentUrl = url;
        currentTitle = "Title of " + url;
        return new NavigationEntry(url, currentTitle, Instant.now());
    }

    @Override
    public String currentUrl() {
        return currentUrl;
    }

    @Override
    public String currentTitle() {
        return currentTitle;
    }

    @Override
    public String content() {
        return "<html><head><title>" + currentTitle + "</title></head><body></body></html>";
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T> T evaluate(String script, Class<T> resultType) {
        if (resultType == String.class) {
            return (T) ("evaluated:" + script);
        }
        return null;
    }

    @Override
    public boolean isClosed() {
        return closed;
    }

    @Override
    public void close() {
        closed = true;
    }

    // --- element interaction: these fakes just record that they were called
    // and don't simulate real DOM state; runtime-module tests only exercise
    // navigation/tab bookkeeping, not element interaction fidelity (that's
    // covered by batuta-tools' and batuta-rustwright's own tests)

    public volatile String lastClickedSelector;
    public volatile String lastFilledSelector;
    public volatile String lastFilledText;

    @Override
    public void click(String selector, Duration timeout) {
        lastClickedSelector = selector;
    }

    @Override
    public void doubleClick(String selector, Duration timeout) {
        lastClickedSelector = selector;
    }

    @Override
    public void hover(String selector, Duration timeout) {
        // no-op fake
    }

    @Override
    public void fill(String selector, String text, Duration timeout) {
        lastFilledSelector = selector;
        lastFilledText = text;
    }

    @Override
    public void selectOption(String selector, java.util.List<String> values, Duration timeout) {
        // no-op fake
    }

    @Override
    public void waitForSelector(String selector, Duration timeout) {
        // no-op fake
    }

    @Override
    public void dragAndDrop(String sourceSelector, String targetSelector, Duration timeout) {
        // no-op fake
    }

    @Override
    public void pressKey(String selector, String key, Duration timeout) {
        // no-op fake
    }

    @Override
    public void scrollIntoView(String selector, Duration timeout) {
        // no-op fake
    }

    @Override
    public void setInputFiles(String selector, java.util.List<java.nio.file.Path> filePaths, Duration timeout) {
        // no-op fake
    }

    @Override
    public byte[] screenshot(boolean fullPage) {
        return new byte[] { (byte) 0x89, 'P', 'N', 'G' }; // fake PNG magic bytes
    }

    @Override
    public byte[] pdf() {
        return new byte[] { '%', 'P', 'D', 'F' }; // fake PDF magic bytes
    }

    @Override
    public String textContent(String selector, Duration timeout) {
        return "text of " + selector;
    }

    @Override
    public String accessibilityTree(int maxDepth) {
        return "[{\"id\":\"1\",\"role\":\"button\",\"name\":\"Fake Button\"}]";
    }

    @Override
    public String targetId() {
        return id;
    }

    @Override
    public void setDownloadBehavior(String downloadDir) {
        // no-op
    }

    @Override
    public java.util.List<ConsoleMessage> consoleMessages() {
        return java.util.List.of();
    }

    @Override
    public java.util.List<NetworkRequest> networkRequests() {
        return java.util.List.of();
    }
}
