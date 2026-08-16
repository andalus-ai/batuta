package tech.kayys.batuta.api.observation;

import tech.kayys.batuta.api.id.ObservationId;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;

/**
 * The uniform result shape returned by every {@link ObservationProvider},
 * regardless of {@link ObservationType}. The planner consumes a stream
 * of these during its observe/reason/act loop.
 *
 * @param <T>        the type of the observation's payload (e.g. {@code String}
 *                   for DOM/Markdown,
 *                   {@code byte[]} for screenshots, a structured tree type for
 *                   accessibility)
 * @param id         unique identifier of this observation, for correlation with
 *                   planner reasoning traces
 * @param type       which observation mode produced this payload
 * @param timestamp  when the observation was captured
 * @param payload    the observed data itself
 * @param metadata   free-form metadata (e.g. viewport size, element count,
 *                   model used for vision/OCR)
 * @param confidence a 0.0-1.0 confidence score; providers that are always exact
 *                   (e.g. raw DOM) report {@code 1.0}
 */
public record Observation<T>(
        ObservationId id,
        ObservationType type,
        Instant timestamp,
        T payload,
        Map<String, Object> metadata,
        double confidence) {

    public Observation {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(timestamp, "timestamp must not be null");
        metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
        if (confidence < 0.0 || confidence > 1.0) {
            throw new IllegalArgumentException("confidence must be within [0.0, 1.0], was " + confidence);
        }
    }
}
