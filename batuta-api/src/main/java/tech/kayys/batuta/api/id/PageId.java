package tech.kayys.batuta.api.id;

import java.util.Objects;
import java.util.UUID;

/**
 * Identifies a single BrowserPage within a BrowserContext.
 *
 * @param value the underlying identifier value, never {@code null} or blank
 */
public record PageId(String value) implements BrowserId {

    public PageId {
        Objects.requireNonNull(value, "value must not be null");
        if (value.isBlank()) {
            throw new IllegalArgumentException("PageId value must not be blank");
        }
    }

    /**
     * Generates a new random PageId backed by a UUID.
     */
    public static PageId newId() {
        return new PageId(UUID.randomUUID().toString());
    }

    @Override
    public String toString() {
        return value;
    }
}
