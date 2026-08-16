package tech.kayys.batuta.api.artifact;

import tech.kayys.batuta.api.id.ArtifactId;

import java.net.URI;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;

/**
 * A lightweight, storage-agnostic pointer to an artifact persisted in
 * Wayang Artifact Storage. The Browser Agent never touches storage
 * directly outside of {@code batuta-artifact}; every other
 * module deals only in {@code ArtifactRef}s.
 *
 * @param id        unique artifact identifier
 * @param type      kind of artifact
 * @param uri       storage URI resolvable by Wayang Artifact Storage
 * @param createdAt when the artifact was created
 * @param metadata  free-form metadata (content type, byte size, page URL it was
 *                  captured from, ...)
 */
public record ArtifactRef(ArtifactId id, ArtifactType type, URI uri, Instant createdAt, Map<String, String> metadata) {

    public ArtifactRef {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(uri, "uri must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }
}
