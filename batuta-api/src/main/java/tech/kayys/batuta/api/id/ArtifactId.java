package tech.kayys.batuta.api.id;

import java.util.Objects;
import java.util.UUID;

/**
 * Identifies an artifact (screenshot, PDF, HAR, DOM snapshot, video, ...) in
 * Wayang Artifact Storage.
 *
 * @param value the underlying identifier value, never {@code null} or blank
 */
public record ArtifactId(String value) implements BrowserId {

    public ArtifactId {
        Objects.requireNonNull(value, "value must not be null");
        if (value.isBlank()) {
            throw new IllegalArgumentException("ArtifactId value must not be blank");
        }
    }

    /**
     * Generates a new random ArtifactId backed by a UUID.
     */
    public static ArtifactId newId() {
        return new ArtifactId(UUID.randomUUID().toString());
    }

    @Override
    public String toString() {
        return value;
    }
}
