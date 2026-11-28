package tech.kayys.batuta.desktop.api.control;

import tech.kayys.batuta.desktop.api.geometry.ScreenRectangle;
import tech.kayys.batuta.desktop.api.id.ControlId;
import java.util.Objects;
import java.util.Optional;

/** Immutable accessibility-node description. Values may be omitted by providers. */
public record ControlDescriptor(ControlId id, Optional<ControlId> parentId, ControlRole role,
                                String name, Optional<String> value, Optional<ScreenRectangle> bounds,
                                boolean enabled, boolean visible, boolean focused) {
    public ControlDescriptor {
        id = Objects.requireNonNull(id, "id must not be null");
        parentId = parentId == null ? Optional.empty() : parentId;
        role = Objects.requireNonNull(role, "role must not be null");
        name = name == null ? "" : name;
        value = value == null ? Optional.empty() : value;
        bounds = bounds == null ? Optional.empty() : bounds;
    }
}
