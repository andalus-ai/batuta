package tech.kayys.batuta.desktop.api.window;

import tech.kayys.batuta.desktop.api.control.ControlDescriptor;
import tech.kayys.batuta.desktop.api.control.DesktopControl;
import tech.kayys.batuta.desktop.api.evidence.DesktopEvidence;
import tech.kayys.batuta.desktop.api.id.ControlId;
import java.util.List;
import java.util.Optional;
import tech.kayys.batuta.desktop.api.input.WindowPointerInput;

/** A top-level desktop window; intentionally distinct from a browser page or tab. */
public interface DesktopWindow {
    WindowDescriptor descriptor();
    List<ControlDescriptor> controls();
    Optional<DesktopControl> control(ControlId id);
    Optional<DesktopEvidence> screenshot();

    /** Returns pointer actions scoped to this window, when the provider can enforce that scope. */
    default Optional<WindowPointerInput> pointerInput() { return Optional.empty(); }
    void activate();
}
