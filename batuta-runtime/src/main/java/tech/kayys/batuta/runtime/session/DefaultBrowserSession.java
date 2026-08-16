package tech.kayys.batuta.runtime.session;

import tech.kayys.batuta.api.artifact.ArtifactRef;
import tech.kayys.batuta.api.error.BrowserSessionException;
import tech.kayys.batuta.api.id.SessionId;
import tech.kayys.batuta.api.id.TenantId;
import tech.kayys.batuta.api.memory.SessionMemoryHandle;
import tech.kayys.batuta.api.options.BrowserType;
import tech.kayys.batuta.api.runtime.BrowserLifecycle;
import tech.kayys.batuta.api.session.BrowserContext;
import tech.kayys.batuta.api.session.BrowserPage;
import tech.kayys.batuta.api.session.BrowserSession;
import tech.kayys.batuta.api.session.BrowserTab;
import tech.kayys.batuta.api.session.CookieData;
import tech.kayys.batuta.api.session.DownloadInfo;
import tech.kayys.batuta.api.session.NavigationEntry;
import tech.kayys.batuta.api.session.SessionState;
import tech.kayys.batuta.api.session.UploadInfo;
import tech.kayys.batuta.runtime.SessionExpirationPolicy;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Default, provider-agnostic implementation of {@link BrowserSession},
 * the aggregate root of the Browser Agent runtime. Composes a
 * {@link BrowserContext} (already provider-backed) with generic,
 * in-memory bookkeeping for downloads, uploads, artifacts, variables,
 * and activity timestamps, and delegates all state-machine enforcement
 * to an injected {@link BrowserLifecycle} rather than tracking state itself.
 */
public final class DefaultBrowserSession implements BrowserSession {

    private final SessionId id;
    private final TenantId tenantId;
    private final BrowserType browserType;
    private final BrowserContext context;
    private final SessionMemoryHandle memory;
    private final BrowserLifecycle lifecycle;
    private final Clock clock;
    private final SessionExpirationPolicy expirationPolicy;

    private final Instant createdAt;
    private final AtomicReference<Instant> lastActivityAt;

    private final List<DownloadInfo> downloads = new CopyOnWriteArrayList<>();
    private final List<UploadInfo> uploads = new CopyOnWriteArrayList<>();
    private final List<ArtifactRef> artifacts = new CopyOnWriteArrayList<>();
    private final Map<String, Object> variables = new ConcurrentHashMap<>();

    public DefaultBrowserSession(
            SessionId id,
            TenantId tenantId,
            BrowserType browserType,
            BrowserContext context,
            SessionMemoryHandle memory,
            BrowserLifecycle lifecycle,
            Clock clock,
            SessionExpirationPolicy expirationPolicy
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.tenantId = Objects.requireNonNull(tenantId, "tenantId must not be null");
        this.browserType = Objects.requireNonNull(browserType, "browserType must not be null");
        this.context = Objects.requireNonNull(context, "context must not be null");
        this.memory = Objects.requireNonNull(memory, "memory must not be null");
        this.lifecycle = Objects.requireNonNull(lifecycle, "lifecycle must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.expirationPolicy = Objects.requireNonNull(expirationPolicy, "expirationPolicy must not be null");
        this.createdAt = clock.instant();
        this.lastActivityAt = new AtomicReference<>(createdAt);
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
        return browserType;
    }

    @Override
    public BrowserContext context() {
        return context;
    }

    @Override
    public BrowserPage currentPage() {
        return context.tabs().stream()
                .filter(BrowserTab::active)
                .findFirst()
                .map(BrowserTab::page)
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
        return List.copyOf(downloads);
    }

    @Override
    public List<UploadInfo> uploads() {
        return List.copyOf(uploads);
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
        return List.copyOf(artifacts);
    }

    @Override
    public Map<String, Object> variables() {
        return variables;
    }

    @Override
    public SessionMemoryHandle memory() {
        return memory;
    }

    @Override
    public SessionState state() {
        return lifecycle.status(id);
    }

    @Override
    public Instant createdAt() {
        return createdAt;
    }

    @Override
    public Instant lastActivityAt() {
        return lastActivityAt.get();
    }

    @Override
    public Optional<Instant> expiresAt() {
        return Optional.of(lastActivityAt.get().plus(expirationPolicy.idleTimeout()));
    }

    @Override
    public boolean isExpired() {
        if (state() == SessionState.EXPIRED) {
            return true;
        }
        Instant now = clock.instant();
        if (now.isAfter(lastActivityAt.get().plus(expirationPolicy.idleTimeout()))) {
            return true;
        }
        return expirationPolicy.maxLifetime()
                .map(maxLifetime -> now.isAfter(createdAt.plus(maxLifetime)))
                .orElse(false);
    }

    @Override
    public void close() {
        lifecycle.close(id);
        context.close();
    }

    /**
     * Records that an action executed against this session just now,
     * resetting the idle-expiration clock. Not part of the
     * {@link BrowserSession} contract; called by the executor
     * (or, for now, tests) around each action.
     */
    public void touch() {
        lastActivityAt.set(clock.instant());
    }

    /** Appends a completed download to this session's history. Not part of the public contract. */
    public void recordDownload(DownloadInfo download) {
        downloads.add(Objects.requireNonNull(download, "download must not be null"));
    }

    /** Appends a completed upload to this session's history. Not part of the public contract. */
    public void recordUpload(UploadInfo upload) {
        uploads.add(Objects.requireNonNull(upload, "upload must not be null"));
    }

    /** Appends a generated artifact reference to this session's history. Not part of the public contract. */
    public void recordArtifact(ArtifactRef artifact) {
        artifacts.add(Objects.requireNonNull(artifact, "artifact must not be null"));
    }
}
