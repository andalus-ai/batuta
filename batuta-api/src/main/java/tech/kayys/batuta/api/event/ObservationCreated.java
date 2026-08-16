package tech.kayys.batuta.api.event;

import tech.kayys.batuta.api.id.ObservationId;
import tech.kayys.batuta.api.id.SessionId;
import tech.kayys.batuta.api.observation.ObservationType;

import java.time.Instant;
import java.util.Objects;

/**
 * Published each time an {@code ObservationProvider} captures a new
 * observation.
 */
public record ObservationCreated(ObservationId observationId, SessionId sessionId, ObservationType observationType,
        double confidence, Instant occurredAt) implements BrowserAgentEvent {

    public ObservationCreated {
        Objects.requireNonNull(observationId, "observationId must not be null");
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        Objects.requireNonNull(observationType, "observationType must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }
}
