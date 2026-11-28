package tech.kayys.batuta.desktop.api.id;

import java.util.Objects;

/** Strongly typed provider-scoped application identifier. */
public record ApplicationId(String value) {
    public ApplicationId {
        Objects.requireNonNull(value, "value must not be null");
        if (value.isBlank()) throw new IllegalArgumentException("value must not be blank");
    }

    @Override public String toString() { return value; }
}
