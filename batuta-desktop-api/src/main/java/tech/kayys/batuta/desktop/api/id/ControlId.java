package tech.kayys.batuta.desktop.api.id;

import java.util.Objects;

/** Strongly typed accessibility control identifier. */
public record ControlId(String value) {
    public ControlId {
        Objects.requireNonNull(value, "value must not be null");
        if (value.isBlank()) throw new IllegalArgumentException("value must not be blank");
    }

    @Override public String toString() { return value; }
}
