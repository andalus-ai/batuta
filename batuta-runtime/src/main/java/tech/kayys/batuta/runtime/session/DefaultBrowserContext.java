package tech.kayys.batuta.runtime.session;

import tech.kayys.batuta.api.id.ContextId;
import tech.kayys.batuta.api.id.PageId;
import tech.kayys.batuta.api.id.SessionId;
import tech.kayys.batuta.api.id.TabId;
import tech.kayys.batuta.api.session.BrowserContext;
import tech.kayys.batuta.api.session.BrowserTab;
import tech.kayys.batuta.api.session.CookieData;
import tech.kayys.batuta.api.options.ViewportSize;
import tech.kayys.batuta.runtime.spi.ContextEngine;
import tech.kayys.batuta.runtime.spi.PageEngine;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Default, provider-agnostic implementation of {@link BrowserContext}.
 * Owns tab identity, ordering, and single-active-tab enforcement on top
 * of the raw {@link ContextEngine} supplied by a provider module. All
 * compound tab operations (open, activate, close) are synchronized on
 * this instance since they touch more than one piece of state (the tab
 * list plus each tab's active flag) and must appear atomic to concurrent
 * callers (e.g. two actions racing to switch tabs).
 */
public final class DefaultBrowserContext implements BrowserContext {

    private final ContextId id;
    private final SessionId sessionId;
    private final ContextEngine engine;
    private final ViewportSize viewport;
    private final List<DefaultBrowserTab> tabs = new ArrayList<>();
    private final AtomicBoolean closed = new AtomicBoolean(false);

    public DefaultBrowserContext(ContextId id, SessionId sessionId, ContextEngine engine, ViewportSize viewport) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.sessionId = Objects.requireNonNull(sessionId, "sessionId must not be null");
        this.engine = Objects.requireNonNull(engine, "engine must not be null");
        this.viewport = Objects.requireNonNull(viewport, "viewport must not be null");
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
    public synchronized List<BrowserTab> tabs() {
        return List.copyOf(tabs);
    }

    @Override
    public synchronized BrowserTab newTab() {
        PageEngine pageEngine = engine.newPage();
        DefaultBrowserPage page = new DefaultBrowserPage(PageId.newId(), id, pageEngine);
        DefaultBrowserTab tab = new DefaultBrowserTab(TabId.newId(), tabs.size(), page, this);
        tabs.forEach(t -> t.setActiveFlag(false));
        tab.setActiveFlag(true);
        tabs.add(tab);
        return tab;
    }

    @Override
    public ViewportSize viewport() {
        return viewport;
    }

    @Override
    public List<CookieData> cookies() {
        return engine.cookies();
    }

    @Override
    public void addCookies(List<CookieData> cookies) {
        engine.addCookies(cookies);
    }

    @Override
    public void clearCookies() {
        engine.clearCookies();
    }

    @Override
    public String storageState() {
        return engine.storageState();
    }

    @Override
    public void grantPermissions(List<String> permissions) {
        engine.grantPermissions(permissions);
    }

    @Override
    public void setGeolocation(double latitude, double longitude) {
        engine.setGeolocation(latitude, longitude);
    }

    @Override
    public boolean isClosed() {
        return closed.get();
    }

    @Override
    public synchronized void close() {
        if (closed.compareAndSet(false, true)) {
            // copy first: tab.close() below calls back into removeTab(), which
            // would otherwise mutate `tabs` while we're iterating it
            List<DefaultBrowserTab> snapshot = new ArrayList<>(tabs);
            for (DefaultBrowserTab tab : snapshot) {
                tab.close();
            }
            engine.close();
        }
    }

    // --- package-private coordination hooks used by DefaultBrowserTab ---

    synchronized void activateTab(DefaultBrowserTab target) {
        if (!tabs.contains(target)) {
            throw new IllegalStateException("Tab does not belong to this context: " + target.id());
        }
        tabs.forEach(t -> t.setActiveFlag(t == target));
    }

    synchronized void removeTab(DefaultBrowserTab tab) {
        boolean wasActive = tab.active();
        if (!tabs.remove(tab)) {
            return; // already removed, e.g. via context.close()'s snapshot iteration
        }
        for (int i = 0; i < tabs.size(); i++) {
            tabs.get(i).reindex(i);
        }
        if (wasActive && !tabs.isEmpty()) {
            tabs.get(tabs.size() - 1).setActiveFlag(true);
        }
    }
}
