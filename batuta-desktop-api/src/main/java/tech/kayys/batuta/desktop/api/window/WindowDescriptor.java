package tech.kayys.batuta.desktop.api.window;

import tech.kayys.batuta.desktop.api.geometry.ScreenRectangle;
import tech.kayys.batuta.desktop.api.id.WindowId;
import java.util.Objects;
import java.util.Optional;

/** Provider-neutral description of a top-level desktop window. */
public record WindowDescriptor(WindowId id, String title, Optional<ScreenRectangle> bounds,
                               boolean focused, boolean minimized) {
    public WindowDescriptor {
        id = Objects.requireNonNull(id, "id must not be null");
        title = title == null ? "" : title;
        bounds = bounds == null ? Optional.empty() : bounds;
    }
}
