package tech.kayys.batuta.api.event;

import tech.kayys.batuta.api.id.PageId;
import tech.kayys.batuta.api.id.SessionId;

import java.time.Instant;
import java.util.Objects;

/**
 * Published when a page finishes loading after navigation.
 */
public record PageLoaded(SessionId sessionId, PageId pageId, String url, String title, Instant occurredAt)
        implements BrowserAgentEvent {

    public PageLoaded {
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        Objects.requireNonNull(pageId, "pageId must not be null");
        Objects.requireNonNull(url, "url must not be null");
        title = title == null ? "" : title;
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }
}
