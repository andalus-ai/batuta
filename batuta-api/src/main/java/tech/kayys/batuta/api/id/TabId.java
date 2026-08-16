package tech.kayys.batuta.api.id;

import java.util.Objects;
import java.util.UUID;

/**
 * Identifies a BrowserTab handle exposed to callers; typically 1:1 with a
 * PageId.
 *
 * @param value the underlying identifier value, never {@code null} or blank
 */
public record TabId(String value) implements BrowserId {

    public TabId {
        Objects.requireNonNull(value, "value must not be null");
        if (value.isBlank()) {
            throw new IllegalArgumentException("TabId value must not be blank");
        }
    }

    /**
     * Generates a new random TabId backed by a UUID.
     */
    public static TabId newId() {
        return new TabId(UUID.randomUUID().toString());
    }

    @Override
    public String toString() {
        return value;
    }
}
