package tech.kayys.batuta.api.id;

import java.util.Objects;
import java.util.UUID;

/**
 * Identifies a single browser upload.
 *
 * @param value the underlying identifier value, never {@code null} or blank
 */
public record UploadId(String value) implements BrowserId {

    public UploadId {
        Objects.requireNonNull(value, "value must not be null");
        if (value.isBlank()) {
            throw new IllegalArgumentException("UploadId value must not be blank");
        }
    }

    /**
     * Generates a new random UploadId backed by a UUID.
     */
    public static UploadId newId() {
        return new UploadId(UUID.randomUUID().toString());
    }

    @Override
    public String toString() {
        return value;
    }
}
