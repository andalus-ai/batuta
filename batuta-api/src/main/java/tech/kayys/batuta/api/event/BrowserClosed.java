package tech.kayys.batuta.api.event;

import tech.kayys.batuta.api.id.SessionId;
import tech.kayys.batuta.api.id.TenantId;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Published once a {@code BrowserSession} has been closed, whether by
 * explicit close, expiration, or failure.
 *
 * @param reason human-readable close reason, empty for a normal explicit close
 */
public record BrowserClosed(SessionId sessionId, TenantId tenantId, Optional<String> reason, Instant occurredAt)
        implements BrowserAgentEvent {

    public BrowserClosed {
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        Objects.requireNonNull(tenantId, "tenantId must not be null");
        reason = reason == null ? Optional.empty() : reason;
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }
}
