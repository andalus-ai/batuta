package tech.kayys.batuta.desktop.api.window;

import tech.kayys.batuta.desktop.api.geometry.ScreenRectangle;
import java.util.Objects;
import java.util.Optional;

/** Provider-neutral description of a top-level desktop window. */
public record WindowDescriptor(String id, String title, Optional<ScreenRectangle> bounds,
                               boolean focused, boolean minimized) {
    public WindowDescriptor {
        id = requireText(id, "id");
        title = title == null ? "" : title;
        bounds = bounds == null ? Optional.empty() : bounds;
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field + " must not be null");
        if (value.isBlank()) throw new IllegalArgumentException(field + " must not be blank");
        return value;
    }
}
