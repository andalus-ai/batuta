package tech.kayys.batuta.desktop.api.application;

import tech.kayys.batuta.desktop.api.id.ApplicationId;
import java.util.Objects;
import java.util.Optional;

/** Stable, provider-neutral description of an installed or running application. */
public record ApplicationDescriptor(ApplicationId id, String name, Optional<String> executable) {
    public ApplicationDescriptor {
        id = Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(name, "name must not be null");
        if (name.isBlank()) throw new IllegalArgumentException("name must not be blank");
        executable = executable == null ? Optional.empty() : executable;
    }
}
