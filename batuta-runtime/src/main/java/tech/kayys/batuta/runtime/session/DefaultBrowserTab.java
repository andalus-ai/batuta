package tech.kayys.batuta.runtime.session;

import tech.kayys.batuta.api.id.TabId;
import tech.kayys.batuta.api.session.BrowserPage;
import tech.kayys.batuta.api.session.BrowserTab;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Default {@link BrowserTab} implementation. Holds a package-private
 * back-reference to its owning {@link DefaultBrowserContext} so that
 * {@link #activate()} can deactivate sibling tabs and {@link #close()}
 * can remove itself from the context's tab strip and re-index the
 * remaining tabs -- bookkeeping that belongs to the context, not to any
 * one tab.
 */
public final class DefaultBrowserTab implements BrowserTab {

    private final TabId id;
    private final AtomicInteger index;
    private final AtomicBoolean active = new AtomicBoolean(false);
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private final DefaultBrowserPage page;
    private final DefaultBrowserContext owner;

    DefaultBrowserTab(TabId id, int index, DefaultBrowserPage page, DefaultBrowserContext owner) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.index = new AtomicInteger(index);
        this.page = Objects.requireNonNull(page, "page must not be null");
        this.owner = Objects.requireNonNull(owner, "owner must not be null");
    }

    @Override
    public TabId id() {
        return id;
    }

    @Override
    public int index() {
        return index.get();
    }

    @Override
    public boolean active() {
        return active.get();
    }

    @Override
    public BrowserPage page() {
        return page;
    }

    @Override
    public void activate() {
        owner.activateTab(this);
    }

    @Override
    public void close() {
        if (closed.compareAndSet(false, true)) {
            page.close();
            owner.removeTab(this);
        }
    }

    @Override
    public boolean isClosed() {
        return closed.get();
    }

    // package-private, used only by DefaultBrowserContext
    void reindex(int newIndex) {
        index.set(newIndex);
    }

    void setActiveFlag(boolean value) {
        active.set(value);
    }
}
