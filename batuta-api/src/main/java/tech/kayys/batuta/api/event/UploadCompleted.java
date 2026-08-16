package tech.kayys.batuta.api.event;

import tech.kayys.batuta.api.id.SessionId;
import tech.kayys.batuta.api.id.UploadId;

import java.time.Instant;
import java.util.Objects;

/**
 * Published once a file upload has been applied to a page's file input.
 */
public record UploadCompleted(UploadId uploadId, SessionId sessionId, String targetSelector, Instant occurredAt)
        implements BrowserAgentEvent {

    public UploadCompleted {
        Objects.requireNonNull(uploadId, "uploadId must not be null");
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        Objects.requireNonNull(targetSelector, "targetSelector must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }
}
