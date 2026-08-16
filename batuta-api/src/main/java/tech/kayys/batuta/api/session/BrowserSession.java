package tech.kayys.batuta.api.session;

import tech.kayys.batuta.api.artifact.ArtifactRef;
import tech.kayys.batuta.api.id.SessionId;
import tech.kayys.batuta.api.id.TenantId;
import tech.kayys.batuta.api.memory.SessionMemoryHandle;
import tech.kayys.batuta.api.options.BrowserType;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The aggregate root of the Browser Agent runtime: everything about one
 * logical "browsing conversation" for one tenant, from launch through
 * close. A {@code BrowserExecutor} creates one of these per execution
 * request and every {@code BrowserAction} operates against it.
 *
 * <h2>State machine</h2>
 * 
 * <pre>
 *   INITIALIZING --&gt; ACTIVE --&gt; IDLE --&gt; ACTIVE   (activity resumes)
 *        |               |         |
 *        |               v         v
 *        |            FAILED   SUSPENDED --&gt; ACTIVE  (reconnect)
 *        |               |         |
 *        v               v         v
 *      FAILED          CLOSED   EXPIRED --&gt; CLOSED
 * </pre>
 * 
 * Terminal states are {@code CLOSED} and {@code FAILED}; every other
 * state can still transition. See {@code BrowserLifecycle} (runtime
 * package) for the component that drives these transitions.
 */
public interface BrowserSession {

    /** @return the unique identifier of this session. */
    SessionId id();

    /**
     * @return the tenant that owns this session; enforced by the security layer on
     *         every operation.
     */
    TenantId tenantId();

    /** @return which browser engine backs this session. */
    BrowserType browserType();

    /** @return this session's single primary browsing context. */
    BrowserContext context();

    /** @return the currently active page (the foreground tab's page). */
    BrowserPage currentPage();

    /**
     * @return all tabs currently open in this session's context. Convenience
     *         delegate to {@code context().tabs()}.
     */
    List<BrowserTab> tabs();

    /**
     * @return the current cookie jar. Convenience delegate to
     *         {@code context().cookies()}.
     */
    List<CookieData> cookies();

    /** @return downloads initiated during this session, most recent last. */
    List<DownloadInfo> downloads();

    /** @return uploads performed during this session, most recent last. */
    List<UploadInfo> uploads();

    /**
     * @return the current page's URL. Convenience delegate to
     *         {@code currentPage().url()}.
     */
    String currentUrl();

    /** @return the current page's navigation history. */
    List<NavigationEntry> navigationHistory();

    /**
     * @return artifacts (screenshots, PDFs, HAR files, ...) generated during this
     *         session.
     */
    List<ArtifactRef> artifacts();

    /**
     * @return session-scoped variables set by the planner/executor
     *         (e.g. extracted values carried between steps). Distinct
     *         from long-term memory, which is addressed via {@link #memory()}.
     */
    Map<String, Object> variables();

    /**
     * @return a handle to this session's memory store (see
     *         {@link SessionMemoryHandle}).
     */
    SessionMemoryHandle memory();

    /** @return the current lifecycle state of this session. */
    SessionState state();

    /** @return when this session was created. */
    Instant createdAt();

    /**
     * @return the timestamp of the most recent action executed against this
     *         session.
     */
    Instant lastActivityAt();

    /**
     * @return when this session is scheduled to expire due to inactivity, if
     *         session expiration is enabled.
     */
    Optional<Instant> expiresAt();

    /**
     * @return {@code true} if this session is past its {@link #expiresAt()} or
     *         otherwise no longer usable.
     */
    boolean isExpired();

    /**
     * Closes this session: closes its context and all pages, flushes
     * pending artifacts, and transitions {@link #state()} to
     * {@link SessionState#CLOSED}. Idempotent.
     */
    void close();
}
