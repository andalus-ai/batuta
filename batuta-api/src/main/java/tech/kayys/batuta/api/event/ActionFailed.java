package tech.kayys.batuta.api.event;

import tech.kayys.batuta.api.action.ActionType;
import tech.kayys.batuta.api.error.BrowserErrorDetail;
import tech.kayys.batuta.api.id.ActionId;
import tech.kayys.batuta.api.id.SessionId;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Published once a {@code BrowserAction} fails, including after
 * exhausting all retry attempts allowed by its {@code RetryPolicy}.
 */
public record ActionFailed(ActionId actionId, SessionId sessionId, ActionType actionType, int attempt,
        BrowserErrorDetail error, Duration duration, Instant occurredAt)
        implements BrowserAgentEvent {

    public ActionFailed {
        Objects.requireNonNull(actionId, "actionId must not be null");
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        Objects.requireNonNull(actionType, "actionType must not be null");
        Objects.requireNonNull(error, "error must not be null");
        Objects.requireNonNull(duration, "duration must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }
}
