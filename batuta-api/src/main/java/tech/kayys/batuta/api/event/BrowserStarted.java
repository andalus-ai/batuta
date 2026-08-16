package tech.kayys.batuta.api.event;

import tech.kayys.batuta.api.id.SessionId;
import tech.kayys.batuta.api.id.TenantId;
import tech.kayys.batuta.api.options.BrowserType;

import java.time.Instant;
import java.util.Objects;

/**
 * Published once a {@code BrowserSession}'s runtime has launched (or
 * connected, for a remote provider) and the session is ready to accept actions.
 */
public record BrowserStarted(SessionId sessionId, TenantId tenantId, BrowserType browserType, Instant occurredAt)
        implements BrowserAgentEvent {

    public BrowserStarted {
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        Objects.requireNonNull(tenantId, "tenantId must not be null");
        Objects.requireNonNull(browserType, "browserType must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }
}
