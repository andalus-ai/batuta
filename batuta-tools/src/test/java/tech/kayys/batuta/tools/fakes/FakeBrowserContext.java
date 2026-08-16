package tech.kayys.batuta.tools.fakes;

import tech.kayys.batuta.api.id.ContextId;
import tech.kayys.batuta.api.id.SessionId;
import tech.kayys.batuta.api.options.ViewportSize;
import tech.kayys.batuta.api.session.BrowserContext;
import tech.kayys.batuta.api.session.BrowserTab;
import tech.kayys.batuta.api.session.CookieData;

import java.util.ArrayList;
import java.util.List;

/**
 * In-memory fake {@link BrowserContext} test double.
 */
public final class FakeBrowserContext implements BrowserContext {

    private final ContextId id = ContextId.newId();
    private final SessionId sessionId;
    public final List<FakeBrowserTab> tabs = new ArrayList<>();
    public final List<CookieData> cookies = new ArrayList<>();
    public String storageState = "{}";
    public boolean closed;

    public FakeBrowserContext(SessionId sessionId) {
        this.sessionId = sessionId;
    }

    @Override
    public ContextId id() {
        return id;
    }

    @Override
    public SessionId sessionId() {
        return sessionId;
    }

    @Override
    public List<BrowserTab> tabs() {
        return List.copyOf(tabs);
    }

    @Override
    public BrowserTab newTab() {
        tabs.forEach(t -> t.active = false);
        FakeBrowserTab tab = new FakeBrowserTab(tabs.size(), this);
        tab.active = true;
        tabs.add(tab);
        return tab;
    }

    @Override
    public ViewportSize viewport() {
        return ViewportSize.DEFAULT;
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
        return storageState;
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
        tabs.forEach(t -> t.closed = true);
    }
}
