package tech.kayys.batuta.api.id;

import java.util.Objects;
import java.util.UUID;

/**
 * Identifies a persisted BrowserProfile (storage state, cookies, user data
 * dir).
 *
 * @param value the underlying identifier value, never {@code null} or blank
 */
public record ProfileId(String value) implements BrowserId {

    public ProfileId {
        Objects.requireNonNull(value, "value must not be null");
        if (value.isBlank()) {
            throw new IllegalArgumentException("ProfileId value must not be blank");
        }
    }

    /**
     * Generates a new random ProfileId backed by a UUID.
     */
    public static ProfileId newId() {
        return new ProfileId(UUID.randomUUID().toString());
    }

    @Override
    public String toString() {
        return value;
    }
}
