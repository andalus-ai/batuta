package tech.kayys.batuta.tools.fakes;

import tech.kayys.batuta.api.error.BrowserException;
import tech.kayys.batuta.api.id.ContextId;
import tech.kayys.batuta.api.id.PageId;
import tech.kayys.batuta.api.session.BrowserPage;
import tech.kayys.batuta.api.session.NavigationEntry;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * In-memory fake {@link BrowserPage} recording every call it receives, so
 * action tests can assert both "the right engine call happened" and "the
 * right value/exception came back", without any real browser or provider.
 */
public final class FakeBrowserPage implements BrowserPage {

    private final PageId id = PageId.newId();
    private final ContextId contextId = ContextId.newId();

    public String url = "https://example.com";
    public String title = "Example";
    public String content = "<html></html>";
    public byte[] screenshotBytes = new byte[] {1, 2, 3};
    public byte[] pdfBytes = new byte[] {4, 5, 6};
    public String textContentValue = "some text";
    public Object evaluateResult = "evaluated";
    public boolean closed;

    public final List<String> calls = new ArrayList<>();
    public Supplier<BrowserException> failNextCallWith;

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
        return url;
    }

    @Override
    public String title() {
        return title;
    }

    @Override
    public NavigationEntry navigate(String url, Duration timeout) {
        calls.add("navigate(" + url + ")");
        maybeFail();
        this.url = url;
        return new NavigationEntry(url, title, Instant.now());
    }

    @Override
    public List<NavigationEntry> navigationHistory() {
        return List.of();
    }

    @Override
    public String content() {
        calls.add("content()");
        return content;
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T> T evaluate(String script, Class<T> resultType) {
        calls.add("evaluate(" + script + ")");
        maybeFail();
        return (T) evaluateResult;
    }

    @Override
    public boolean isClosed() {
        return closed;
    }

    @Override
    public void close() {
        closed = true;
    }

    @Override
    public void click(String selector, Duration timeout) {
        calls.add("click(" + selector + ")");
        maybeFail();
    }

    @Override
    public void doubleClick(String selector, Duration timeout) {
        calls.add("doubleClick(" + selector + ")");
        maybeFail();
    }

    @Override
    public void hover(String selector, Duration timeout) {
        calls.add("hover(" + selector + ")");
        maybeFail();
    }

    @Override
    public void fill(String selector, String text, Duration timeout) {
        calls.add("fill(" + selector + "," + text + ")");
        maybeFail();
    }

    @Override
    public void selectOption(String selector, List<String> values, Duration timeout) {
        calls.add("selectOption(" + selector + "," + values + ")");
        maybeFail();
    }

    @Override
    public void waitForSelector(String selector, Duration timeout) {
        calls.add("waitForSelector(" + selector + ")");
        maybeFail();
    }

    @Override
    public void dragAndDrop(String sourceSelector, String targetSelector, Duration timeout) {
        calls.add("dragAndDrop(" + sourceSelector + "," + targetSelector + ")");
        maybeFail();
    }

    @Override
    public void pressKey(String selector, String key, Duration timeout) {
        calls.add("pressKey(" + selector + "," + key + ")");
        maybeFail();
    }

    @Override
    public void scrollIntoView(String selector, Duration timeout) {
        calls.add("scrollIntoView(" + selector + ")");
        maybeFail();
    }

    @Override
    public void setInputFiles(String selector, List<Path> filePaths, Duration timeout) {
        calls.add("setInputFiles(" + selector + "," + filePaths + ")");
        maybeFail();
    }

    @Override
    public byte[] screenshot(boolean fullPage) {
        calls.add("screenshot(" + fullPage + ")");
        maybeFail();
        return screenshotBytes;
    }

    @Override
    public byte[] pdf() {
        calls.add("pdf()");
        maybeFail();
        return pdfBytes;
    }

    @Override
    public String textContent(String selector, Duration timeout) {
        calls.add("textContent(" + selector + ")");
        maybeFail();
        return textContentValue;
    }

    private void maybeFail() {
        if (failNextCallWith != null) {
            Supplier<BrowserException> supplier = failNextCallWith;
            failNextCallWith = null;
            throw supplier.get();
        }
    }
}
