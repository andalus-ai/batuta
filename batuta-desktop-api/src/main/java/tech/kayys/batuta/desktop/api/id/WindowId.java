package tech.kayys.batuta.desktop.api.id;

import java.util.Objects;

/** Strongly typed desktop window identifier. */
public record WindowId(String value) {
    public WindowId {
        Objects.requireNonNull(value, "value must not be null");
        if (value.isBlank()) throw new IllegalArgumentException("value must not be blank");
    }

    @Override public String toString() { return value; }
}
