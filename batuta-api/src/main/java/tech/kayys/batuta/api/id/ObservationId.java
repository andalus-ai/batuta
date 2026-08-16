package tech.kayys.batuta.api.id;

import java.util.Objects;
import java.util.UUID;

/**
 * Identifies a single Observation captured by an ObservationProvider.
 *
 * @param value the underlying identifier value, never {@code null} or blank
 */
public record ObservationId(String value) implements BrowserId {

    public ObservationId {
        Objects.requireNonNull(value, "value must not be null");
        if (value.isBlank()) {
            throw new IllegalArgumentException("ObservationId value must not be blank");
        }
    }

    /**
     * Generates a new random ObservationId backed by a UUID.
     */
    public static ObservationId newId() {
        return new ObservationId(UUID.randomUUID().toString());
    }

    @Override
    public String toString() {
        return value;
    }
}
