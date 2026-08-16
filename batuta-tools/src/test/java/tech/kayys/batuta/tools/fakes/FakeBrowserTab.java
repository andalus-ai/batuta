package tech.kayys.batuta.tools.fakes;

import tech.kayys.batuta.api.id.TabId;
import tech.kayys.batuta.api.session.BrowserPage;
import tech.kayys.batuta.api.session.BrowserTab;

/**
 * In-memory fake {@link BrowserTab} test double.
 */
public final class FakeBrowserTab implements BrowserTab {

    private final TabId id = TabId.newId();
    private final int index;
    private final FakeBrowserContext owner;
    public final FakeBrowserPage page = new FakeBrowserPage();
    public boolean active;
    public boolean closed;

    FakeBrowserTab(int index, FakeBrowserContext owner) {
        this.index = index;
        this.owner = owner;
    }

    @Override
    public TabId id() {
        return id;
    }

    @Override
    public int index() {
        return index;
    }

    @Override
    public boolean active() {
        return active;
    }

    @Override
    public BrowserPage page() {
        return page;
    }

    @Override
    public void activate() {
        owner.tabs.forEach(t -> t.active = false);
        active = true;
    }

    @Override
    public void close() {
        closed = true;
        page.close();
    }

    @Override
    public boolean isClosed() {
        return closed;
    }
}
