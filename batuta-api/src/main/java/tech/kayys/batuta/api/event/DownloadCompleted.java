package tech.kayys.batuta.api.event;

import tech.kayys.batuta.api.id.DownloadId;
import tech.kayys.batuta.api.id.SessionId;

import java.time.Instant;
import java.util.Objects;

/**
 * Published once a browser download finishes (successfully or not; see
 * the session's {@code DownloadInfo.state()} for the outcome).
 */
public record DownloadCompleted(DownloadId downloadId, SessionId sessionId, String url, long sizeBytes,
        Instant occurredAt)
        implements BrowserAgentEvent {

    public DownloadCompleted {
        Objects.requireNonNull(downloadId, "downloadId must not be null");
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        Objects.requireNonNull(url, "url must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }
}
