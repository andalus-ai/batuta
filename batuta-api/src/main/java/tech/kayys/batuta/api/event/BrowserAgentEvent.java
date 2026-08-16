package tech.kayys.batuta.api.event;

import java.time.Instant;

/**
 * Domain events published by the Browser Agent to the existing Wayang
 * Event Bus. This module defines only the event payload shapes; the
 * envelope (event id, publish time, routing key, tenant) and the actual
 * bus client are Wayang platform concerns outside this module.
 *
 * <p>
 * Sealed so that a subscriber's pattern-matching {@code switch} over
 * event type is exhaustive and the compiler flags any new event kind
 * that isn't yet handled.
 */
public sealed interface BrowserAgentEvent permits
        BrowserStarted,
        BrowserClosed,
        PageLoaded,
        ActionStarted,
        ActionCompleted,
        ActionFailed,
        ObservationCreated,
        ArtifactCreated,
        DownloadCompleted,
        UploadCompleted {

    /** @return when the underlying event occurred. */
    Instant occurredAt();
}
