package tech.kayys.batuta.desktop.api.application;

import java.util.Objects;
import java.util.Optional;

/** Stable, provider-neutral description of an installed or running application. */
public record ApplicationDescriptor(String id, String name, Optional<String> executable) {
    public ApplicationDescriptor {
        id = requireText(id, "id");
        name = requireText(name, "name");
        executable = executable == null ? Optional.empty() : executable;
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field + " must not be null");
        if (value.isBlank()) throw new IllegalArgumentException(field + " must not be blank");
        return value;
    }
}
