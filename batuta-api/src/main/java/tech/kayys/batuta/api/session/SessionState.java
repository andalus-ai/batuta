package tech.kayys.batuta.api.session;

/**
 * Lifecycle state of a {@link BrowserSession}. See the state machine
 * documented on {@link BrowserSession} for legal transitions.
 */
public enum SessionState {
    INITIALIZING,
    ACTIVE,
    IDLE,
    SUSPENDED,
    EXPIRED,
    CLOSED,
    FAILED
}
