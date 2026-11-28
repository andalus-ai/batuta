package tech.kayys.batuta.desktop.api.session;

import java.util.Objects;
import java.util.UUID;

/** Strongly typed identifier for a desktop automation session. */
public record DesktopSessionId(String value) {
    public DesktopSessionId {
        Objects.requireNonNull(value, "value must not be null");
        if (value.isBlank()) throw new IllegalArgumentException("value must not be blank");
    }

    public static DesktopSessionId newId() {
        return new DesktopSessionId(UUID.randomUUID().toString());
    }

    @Override public String toString() { return value; }
}
