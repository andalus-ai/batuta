package tech.kayys.batuta.tools.fakes;

import tech.kayys.batuta.api.artifact.ArtifactRef;
import tech.kayys.batuta.api.error.BrowserSessionException;
import tech.kayys.batuta.api.id.SessionId;
import tech.kayys.batuta.api.id.TenantId;
import tech.kayys.batuta.api.memory.SessionMemoryHandle;
import tech.kayys.batuta.api.options.BrowserType;
import tech.kayys.batuta.api.session.BrowserContext;
import tech.kayys.batuta.api.session.BrowserPage;
import tech.kayys.batuta.api.session.BrowserSession;
import tech.kayys.batuta.api.session.BrowserTab;
import tech.kayys.batuta.api.session.CookieData;
import tech.kayys.batuta.api.session.DownloadInfo;
import tech.kayys.batuta.api.session.NavigationEntry;
import tech.kayys.batuta.api.session.SessionState;
import tech.kayys.batuta.api.session.UploadInfo;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory fake {@link BrowserSession} test double: one context, one
 * initial active tab, everything else in-memory and mutable for assertions.
 */
public final class FakeBrowserSession implements BrowserSession {

    private final SessionId id = SessionId.newId();
    private final TenantId tenantId = new TenantId("test-tenant");
    public final FakeBrowserContext context;
    private final Instant createdAt = Instant.now();
    private final Map<String, Object> variables = new ConcurrentHashMap<>();
    public boolean closed;

    public FakeBrowserSession() {
        this.context = new FakeBrowserContext(id);
        context.newTab();
    }

    @Override
    public SessionId id() {
        return id;
    }

    @Override
    public TenantId tenantId() {
        return tenantId;
    }

    @Override
    public BrowserType browserType() {
        return BrowserType.CHROMIUM;
    }

    @Override
    public BrowserContext context() {
        return context;
    }

    @Override
    public BrowserPage currentPage() {
        return context.tabs.stream()
                .filter(t -> t.active)
                .findFirst()
                .map(t -> (BrowserPage) t.page)
                .orElseThrow(() -> BrowserSessionException.noActivePage(id));
    }

    @Override
    public List<BrowserTab> tabs() {
        return context.tabs();
    }

    @Override
    public List<CookieData> cookies() {
        return context.cookies();
    }

    @Override
    public List<DownloadInfo> downloads() {
        return List.of();
    }

    @Override
    public List<UploadInfo> uploads() {
        return List.of();
    }

    @Override
    public String currentUrl() {
        return currentPage().url();
    }

    @Override
    public List<NavigationEntry> navigationHistory() {
        return currentPage().navigationHistory();
    }

    @Override
    public List<ArtifactRef> artifacts() {
        return List.of();
    }

    @Override
    public Map<String, Object> variables() {
        return variables;
    }

    @Override
    public SessionMemoryHandle memory() {
        return new SessionMemoryHandle("fake-mem-" + id.value());
    }

    @Override
    public SessionState state() {
        return closed ? SessionState.CLOSED : SessionState.ACTIVE;
    }

    @Override
    public Instant createdAt() {
        return createdAt;
    }

    @Override
    public Instant lastActivityAt() {
        return createdAt;
    }

    @Override
    public Optional<Instant> expiresAt() {
        return Optional.empty();
    }

    @Override
    public boolean isExpired() {
        return false;
    }

    @Override
    public void close() {
        closed = true;
        context.close();
    }
}
