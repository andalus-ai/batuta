package tech.kayys.batuta.api.event;

import tech.kayys.batuta.api.action.ActionType;
import tech.kayys.batuta.api.id.ActionId;
import tech.kayys.batuta.api.id.SessionId;

import java.time.Instant;
import java.util.Objects;

/**
 * Published immediately before a {@code BrowserAction} begins execution.
 */
public record ActionStarted(ActionId actionId, SessionId sessionId, ActionType actionType, int attempt,
        Instant occurredAt)
        implements BrowserAgentEvent {

    public ActionStarted {
        Objects.requireNonNull(actionId, "actionId must not be null");
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        Objects.requireNonNull(actionType, "actionType must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }
}
