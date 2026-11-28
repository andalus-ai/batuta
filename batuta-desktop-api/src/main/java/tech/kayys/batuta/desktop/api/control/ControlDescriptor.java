package tech.kayys.batuta.desktop.api.control;

import tech.kayys.batuta.desktop.api.geometry.ScreenRectangle;
import java.util.Objects;
import java.util.Optional;

/** Immutable accessibility-node description. Values may be omitted by providers. */
public record ControlDescriptor(String id, Optional<String> parentId, ControlRole role,
                                String name, Optional<String> value, Optional<ScreenRectangle> bounds,
                                boolean enabled, boolean visible, boolean focused) {
    public ControlDescriptor {
        id = requireText(id, "id");
        parentId = parentId == null ? Optional.empty() : parentId;
        role = Objects.requireNonNull(role, "role must not be null");
        name = name == null ? "" : name;
        value = value == null ? Optional.empty() : value;
        bounds = bounds == null ? Optional.empty() : bounds;
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field + " must not be null");
        if (value.isBlank()) throw new IllegalArgumentException(field + " must not be blank");
        return value;
    }
}
