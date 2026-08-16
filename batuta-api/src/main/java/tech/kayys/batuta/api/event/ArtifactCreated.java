package tech.kayys.batuta.api.event;

import tech.kayys.batuta.api.artifact.ArtifactType;
import tech.kayys.batuta.api.id.ArtifactId;
import tech.kayys.batuta.api.id.SessionId;

import java.time.Instant;
import java.util.Objects;

/**
 * Published each time an artifact (screenshot, PDF, HAR, DOM snapshot,
 * video, ...) is persisted to Wayang Artifact Storage.
 */
public record ArtifactCreated(ArtifactId artifactId, SessionId sessionId, ArtifactType artifactType, Instant occurredAt)
        implements BrowserAgentEvent {

    public ArtifactCreated {
        Objects.requireNonNull(artifactId, "artifactId must not be null");
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        Objects.requireNonNull(artifactType, "artifactType must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }
}
