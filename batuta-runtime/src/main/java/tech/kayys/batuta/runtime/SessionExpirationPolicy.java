package tech.kayys.batuta.runtime;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

/**
 * Governs when an idle {@code BrowserSession} is considered expired.
 * Consulted by {@code DefaultBrowserSession.isExpired()} /
 * {@code expiresAt()} and by {@code InMemoryBrowserManager.evictExpired()}.
 *
 * @param idleTimeout  how long a session may go without activity before expiring
 * @param maxLifetime  optional hard cap on total session lifetime regardless of activity
 */
public record SessionExpirationPolicy(Duration idleTimeout, Optional<Duration> maxLifetime) {

    public static final SessionExpirationPolicy DEFAULT =
            new SessionExpirationPolicy(Duration.ofMinutes(15), Optional.empty());

    public SessionExpirationPolicy {
        Objects.requireNonNull(idleTimeout, "idleTimeout must not be null");
        if (idleTimeout.isNegative() || idleTimeout.isZero()) {
            throw new IllegalArgumentException("idleTimeout must be positive, was " + idleTimeout);
        }
        maxLifetime = maxLifetime == null ? Optional.empty() : maxLifetime;
        if (maxLifetime.isPresent() && (maxLifetime.get().isNegative() || maxLifetime.get().isZero())) {
            throw new IllegalArgumentException("maxLifetime must be positive when present, was " + maxLifetime.get());
        }
    }

    public static SessionExpirationPolicy withIdleTimeout(Duration idleTimeout) {
        return new SessionExpirationPolicy(idleTimeout, Optional.empty());
    }
}
