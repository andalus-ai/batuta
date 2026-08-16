package tech.kayys.batuta.api.id;

import java.util.Objects;
import java.util.UUID;

/**
 * Identifies a single BrowserSession, unique within a tenant.
 *
 * @param value the underlying identifier value, never {@code null} or blank
 */
public record SessionId(String value) implements BrowserId {

    public SessionId {
        Objects.requireNonNull(value, "value must not be null");
        if (value.isBlank()) {
            throw new IllegalArgumentException("SessionId value must not be blank");
        }
    }

    /**
     * Generates a new random SessionId backed by a UUID.
     */
    public static SessionId newId() {
        return new SessionId(UUID.randomUUID().toString());
    }

    @Override
    public String toString() {
        return value;
    }
}
