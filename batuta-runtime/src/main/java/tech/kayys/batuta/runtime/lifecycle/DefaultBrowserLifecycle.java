package tech.kayys.batuta.runtime.lifecycle;

import tech.kayys.batuta.api.error.BrowserException;
import tech.kayys.batuta.api.id.SessionId;
import tech.kayys.batuta.api.runtime.BrowserLifecycle;
import tech.kayys.batuta.api.session.SessionState;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static tech.kayys.batuta.api.session.SessionState.ACTIVE;
import static tech.kayys.batuta.api.session.SessionState.CLOSED;
import static tech.kayys.batuta.api.session.SessionState.EXPIRED;
import static tech.kayys.batuta.api.session.SessionState.FAILED;
import static tech.kayys.batuta.api.session.SessionState.IDLE;
import static tech.kayys.batuta.api.session.SessionState.INITIALIZING;
import static tech.kayys.batuta.api.session.SessionState.SUSPENDED;

/**
 * Thread-safe, in-memory implementation of {@link BrowserLifecycle}.
 * Enforces the state machine documented on
 * {@link tech.kayys.batuta.api.session.BrowserSession}:
 * <pre>
 *   INITIALIZING --&gt; ACTIVE --&gt; IDLE --&gt; ACTIVE
 *        |               |         |
 *        |               v         v
 *        |            FAILED   SUSPENDED --&gt; ACTIVE
 *        |               |         |
 *        v               v         v
 *      FAILED          CLOSED   EXPIRED --&gt; CLOSED
 * </pre>
 * A session not yet seen by this lifecycle reports {@link SessionState#INITIALIZING}
 * by convention, matching a freshly-created, not-yet-activated session.
 * Transitioning to a session's current state (including {@code CLOSED} on
 * an already-closed session) is always a no-op, matching the
 * "idempotent close" contract on {@code BrowserSession}/{@code BrowserContext}/{@code BrowserPage}.
 */
public final class DefaultBrowserLifecycle implements BrowserLifecycle {

    private static final Map<SessionState, Set<SessionState>> LEGAL_TRANSITIONS = buildTransitionTable();

    private final Map<SessionId, SessionState> states = new ConcurrentHashMap<>();
    private final Map<SessionId, BrowserException> lastFailure = new ConcurrentHashMap<>();
    private final List<LifecycleListener> listeners;

    public DefaultBrowserLifecycle() {
        this(List.of());
    }

    public DefaultBrowserLifecycle(List<LifecycleListener> listeners) {
        this.listeners = List.copyOf(Objects.requireNonNull(listeners, "listeners must not be null"));
    }

    @Override
    public SessionState status(SessionId sessionId) {
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        return states.getOrDefault(sessionId, INITIALIZING);
    }

    @Override
    public void activate(SessionId sessionId) {
        transition(sessionId, ACTIVE);
    }

    @Override
    public void idle(SessionId sessionId) {
        transition(sessionId, IDLE);
    }

    @Override
    public void suspend(SessionId sessionId) {
        transition(sessionId, SUSPENDED);
    }

    @Override
    public void resume(SessionId sessionId) {
        transition(sessionId, ACTIVE);
    }

    @Override
    public void expire(SessionId sessionId) {
        transition(sessionId, EXPIRED);
    }

    @Override
    public void fail(SessionId sessionId, BrowserException cause) {
        Objects.requireNonNull(cause, "cause must not be null");
        lastFailure.put(sessionId, cause);
        transition(sessionId, FAILED);
    }

    @Override
    public void close(SessionId sessionId) {
        transition(sessionId, CLOSED);
    }

    /** @return the exception that most recently caused this session to fail, if any. */
    public java.util.Optional<BrowserException> lastFailure(SessionId sessionId) {
        return java.util.Optional.ofNullable(lastFailure.get(sessionId));
    }

    private void transition(SessionId sessionId, SessionState target) {
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        Objects.requireNonNull(target, "target must not be null");

        SessionState[] previousHolder = new SessionState[1];
        states.compute(sessionId, (id, current) -> {
            SessionState from = current == null ? INITIALIZING : current;
            previousHolder[0] = from;
            if (from == target) {
                return from; // idempotent no-op, e.g. closing an already-closed session
            }
            Set<SessionState> allowed = LEGAL_TRANSITIONS.get(from);
            if (allowed == null || !allowed.contains(target)) {
                throw new IllegalStateException(
                        "Illegal session state transition for " + id + ": " + from + " -> " + target);
            }
            return target;
        });

        SessionState from = previousHolder[0];
        if (from != target) {
            for (LifecycleListener listener : listeners) {
                listener.onTransition(sessionId, from, target);
            }
        }
    }

    private static Map<SessionState, Set<SessionState>> buildTransitionTable() {
        Map<SessionState, Set<SessionState>> table = new EnumMap<>(SessionState.class);
        table.put(INITIALIZING, EnumSet.of(ACTIVE, FAILED, CLOSED));
        table.put(ACTIVE, EnumSet.of(IDLE, SUSPENDED, FAILED, CLOSED));
        table.put(IDLE, EnumSet.of(ACTIVE, SUSPENDED, EXPIRED, FAILED, CLOSED));
        table.put(SUSPENDED, EnumSet.of(ACTIVE, EXPIRED, FAILED, CLOSED));
        table.put(EXPIRED, EnumSet.of(CLOSED));
        table.put(FAILED, EnumSet.of(CLOSED));
        table.put(CLOSED, EnumSet.noneOf(SessionState.class));
        return Map.copyOf(table);
    }
}
