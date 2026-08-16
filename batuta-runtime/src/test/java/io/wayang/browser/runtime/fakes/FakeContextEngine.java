package tech.kayys.batuta.runtime.fakes;

import tech.kayys.batuta.api.session.CookieData;
import tech.kayys.batuta.runtime.spi.ContextEngine;
import tech.kayys.batuta.runtime.spi.PageEngine;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Purely in-memory fake of {@link ContextEngine}.
 */
public final class FakeContextEngine implements ContextEngine {

    public final List<FakePageEngine> pages = new CopyOnWriteArrayList<>();
    private final List<CookieData> cookies = new ArrayList<>();
    private volatile boolean closed;
    public volatile int newPageCallCount;

    @Override
    public PageEngine newPage() {
        newPageCallCount++;
        FakePageEngine page = new FakePageEngine();
        pages.add(page);
        return page;
    }

    @Override
    public List<CookieData> cookies() {
        return List.copyOf(cookies);
    }

    @Override
    public void addCookies(List<CookieData> newCookies) {
        cookies.addAll(newCookies);
    }

    @Override
    public void clearCookies() {
        cookies.clear();
    }

    @Override
    public String storageState() {
        return "{\"cookies\":" + cookies.size() + "}";
    }

    @Override
    public void grantPermissions(List<String> permissions) {
        // no-op fake
    }

    @Override
    public void setGeolocation(double latitude, double longitude) {
        // no-op fake
    }

    @Override
    public boolean isClosed() {
        return closed;
    }

    @Override
    public void close() {
        closed = true;
        pages.forEach(FakePageEngine::close);
    }

    // -- Tab management stubs -------------------------------------------------

    @Override
    public String newTab(String url) {
        FakePageEngine page = new FakePageEngine();
        pages.add(page);
        newPageCallCount++;
        return page.targetId();
    }

    @Override
    public List<TabInfo> listTabs() {
        List<TabInfo> result = new ArrayList<>();
        for (FakePageEngine page : pages) {
            if (!page.isClosed()) {
                result.add(new TabInfo(page.targetId(), page.currentUrl(), page.currentTitle()));
            }
        }
        return result;
    }

    @Override
    public PageEngine switchTab(String targetId) {
        for (FakePageEngine page : pages) {
            if (page.targetId().equals(targetId) && !page.isClosed()) {
                return page;
            }
        }
        throw new IllegalArgumentException("No tab with targetId: " + targetId);
    }

    @Override
    public void closeTab(String targetId) {
        pages.removeIf(p -> p.targetId().equals(targetId));
    }
}
