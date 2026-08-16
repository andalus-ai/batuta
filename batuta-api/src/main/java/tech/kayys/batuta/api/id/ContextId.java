package tech.kayys.batuta.api.id;

import java.util.Objects;
import java.util.UUID;

/**
 * Identifies a BrowserContext (an isolated browser profile/incognito-like
 * partition) within a session.
 *
 * @param value the underlying identifier value, never {@code null} or blank
 */
public record ContextId(String value) implements BrowserId {

    public ContextId {
        Objects.requireNonNull(value, "value must not be null");
        if (value.isBlank()) {
            throw new IllegalArgumentException("ContextId value must not be blank");
        }
    }

    /**
     * Generates a new random ContextId backed by a UUID.
     */
    public static ContextId newId() {
        return new ContextId(UUID.randomUUID().toString());
    }

    @Override
    public String toString() {
        return value;
    }
}
