package tech.kayys.batuta.api.runtime;

import tech.kayys.batuta.api.error.BrowserException;
import tech.kayys.batuta.api.id.SessionId;
import tech.kayys.batuta.api.session.SessionState;

/**
 * Drives the {@link SessionState} state machine documented on
 * {@link tech.kayys.batuta.api.session.BrowserSession}. Kept as a
 * separate interface from {@link BrowserManager} so that state
 * transitions (and the audit/event-publishing side effects attached to
 * them) are a single, testable responsibility rather than being
 * scattered across pooling logic.
 */
public interface BrowserLifecycle {

    /** @return the current state of the given session. */
    SessionState status(SessionId sessionId);

    /**
     * Marks the session active, e.g. when it starts or resumes handling an action.
     */
    void activate(SessionId sessionId);

    /**
     * Marks the session idle, e.g. between planner steps with no in-flight action.
     */
    void idle(SessionId sessionId);

    /**
     * Suspends the session (e.g. runtime disconnected but state is preserved for
     * reconnection).
     */
    void suspend(SessionId sessionId);

    /**
     * Resumes a previously suspended session, reconnecting it to a live
     * browser runtime.
     *
     * @throws BrowserException if reconnection fails
     */
    void resume(SessionId sessionId);

    /**
     * Marks the session expired due to inactivity past its configured threshold.
     */
    void expire(SessionId sessionId);

    /** Marks the session failed due to an unrecoverable error. */
    void fail(SessionId sessionId, BrowserException cause);

    /** Transitions the session to its terminal {@code CLOSED} state. Idempotent. */
    void close(SessionId sessionId);
}
