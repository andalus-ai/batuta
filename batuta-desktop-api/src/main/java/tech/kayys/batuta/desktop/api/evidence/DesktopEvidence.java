package tech.kayys.batuta.desktop.api.evidence;

import java.net.URI;
import java.time.Instant;
import java.util.Objects;

/** Opaque reference to captured evidence; the API does not prescribe storage. */
public record DesktopEvidence(URI uri, String mediaType, Instant capturedAt) {
    public DesktopEvidence {
        Objects.requireNonNull(uri, "uri must not be null");
        Objects.requireNonNull(mediaType, "mediaType must not be null");
        Objects.requireNonNull(capturedAt, "capturedAt must not be null");
    }
}
