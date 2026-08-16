package tech.kayys.batuta.api.id;

import java.util.Objects;
import java.util.UUID;

/**
 * Identifies a single BrowserAction invocation for audit/tracing correlation.
 *
 * @param value the underlying identifier value, never {@code null} or blank
 */
public record ActionId(String value) implements BrowserId {

    public ActionId {
        Objects.requireNonNull(value, "value must not be null");
        if (value.isBlank()) {
            throw new IllegalArgumentException("ActionId value must not be blank");
        }
    }

    /**
     * Generates a new random ActionId backed by a UUID.
     */
    public static ActionId newId() {
        return new ActionId(UUID.randomUUID().toString());
    }

    @Override
    public String toString() {
        return value;
    }
}
