package tech.kayys.batuta.api.id;

import java.util.Objects;
import java.util.UUID;

/**
 * Identifies a single browser download.
 *
 * @param value the underlying identifier value, never {@code null} or blank
 */
public record DownloadId(String value) implements BrowserId {

    public DownloadId {
        Objects.requireNonNull(value, "value must not be null");
        if (value.isBlank()) {
            throw new IllegalArgumentException("DownloadId value must not be blank");
        }
    }

    /**
     * Generates a new random DownloadId backed by a UUID.
     */
    public static DownloadId newId() {
        return new DownloadId(UUID.randomUUID().toString());
    }

    @Override
    public String toString() {
        return value;
    }
}
