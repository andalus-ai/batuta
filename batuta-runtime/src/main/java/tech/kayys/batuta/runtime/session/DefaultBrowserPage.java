package tech.kayys.batuta.runtime.session;

import tech.kayys.batuta.api.id.ContextId;
import tech.kayys.batuta.api.id.PageId;
import tech.kayys.batuta.api.session.BrowserPage;
import tech.kayys.batuta.api.session.NavigationEntry;
import tech.kayys.batuta.runtime.spi.PageEngine;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Default, provider-agnostic implementation of {@link BrowserPage}. Adds
 * navigation-history bookkeeping on top of the raw {@link PageEngine}
 * supplied by a provider module.
 */
public final class DefaultBrowserPage implements BrowserPage {

    private final PageId id;
    private final ContextId contextId;
    private final PageEngine engine;
    private final List<NavigationEntry> history = new CopyOnWriteArrayList<>();

    public DefaultBrowserPage(PageId id, ContextId contextId, PageEngine engine) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.contextId = Objects.requireNonNull(contextId, "contextId must not be null");
        this.engine = Objects.requireNonNull(engine, "engine must not be null");
    }

    @Override
    public PageId id() {
        return id;
    }

    @Override
    public ContextId contextId() {
        return contextId;
    }

    @Override
    public String url() {
        return engine.currentUrl();
    }

    @Override
    public String title() {
        return engine.currentTitle();
    }

    @Override
    public NavigationEntry navigate(String url, Duration timeout) {
        Objects.requireNonNull(url, "url must not be null");
        Objects.requireNonNull(timeout, "timeout must not be null");
        NavigationEntry entry = engine.navigate(url, timeout);
        history.add(entry);
        return entry;
    }

    @Override
    public List<NavigationEntry> navigationHistory() {
        return Collections.unmodifiableList(history);
    }

    @Override
    public String content() {
        return engine.content();
    }

    @Override
    public <T> T evaluate(String script, Class<T> resultType) {
        Objects.requireNonNull(script, "script must not be null");
        Objects.requireNonNull(resultType, "resultType must not be null");
        return engine.evaluate(script, resultType);
    }

    @Override
    public boolean isClosed() {
        return engine.isClosed();
    }

    @Override
    public void close() {
        engine.close();
    }

    @Override
    public void click(String selector, Duration timeout) {
        engine.click(requireSelector(selector), requireTimeout(timeout));
    }

    @Override
    public void doubleClick(String selector, Duration timeout) {
        engine.doubleClick(requireSelector(selector), requireTimeout(timeout));
    }

    @Override
    public void hover(String selector, Duration timeout) {
        engine.hover(requireSelector(selector), requireTimeout(timeout));
    }

    @Override
    public void fill(String selector, String text, Duration timeout) {
        Objects.requireNonNull(text, "text must not be null");
        engine.fill(requireSelector(selector), text, requireTimeout(timeout));
    }

    @Override
    public void selectOption(String selector, List<String> values, Duration timeout) {
        Objects.requireNonNull(values, "values must not be null");
        engine.selectOption(requireSelector(selector), values, requireTimeout(timeout));
    }

    @Override
    public void waitForSelector(String selector, Duration timeout) {
        engine.waitForSelector(requireSelector(selector), requireTimeout(timeout));
    }

    @Override
    public void dragAndDrop(String sourceSelector, String targetSelector, Duration timeout) {
        engine.dragAndDrop(requireSelector(sourceSelector), requireSelector(targetSelector), requireTimeout(timeout));
    }

    @Override
    public void pressKey(String selector, String key, Duration timeout) {
        Objects.requireNonNull(key, "key must not be null");
        engine.pressKey(requireSelector(selector), key, requireTimeout(timeout));
    }

    @Override
    public void scrollIntoView(String selector, Duration timeout) {
        engine.scrollIntoView(requireSelector(selector), requireTimeout(timeout));
    }

    @Override
    public void setInputFiles(String selector, List<java.nio.file.Path> filePaths, Duration timeout) {
        Objects.requireNonNull(filePaths, "filePaths must not be null");
        engine.setInputFiles(requireSelector(selector), filePaths, requireTimeout(timeout));
    }

    @Override
    public byte[] screenshot(boolean fullPage) {
        return engine.screenshot(fullPage);
    }

    @Override
    public byte[] pdf() {
        return engine.pdf();
    }

    @Override
    public String textContent(String selector, Duration timeout) {
        return engine.textContent(requireSelector(selector), requireTimeout(timeout));
    }

    private static String requireSelector(String selector) {
        Objects.requireNonNull(selector, "selector must not be null");
        if (selector.isBlank()) {
            throw new IllegalArgumentException("selector must not be blank");
        }
        return selector;
    }

    private static Duration requireTimeout(Duration timeout) {
        return Objects.requireNonNull(timeout, "timeout must not be null");
    }
}
