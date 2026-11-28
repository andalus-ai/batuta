package tech.kayys.batuta.desktop.api.window;

import tech.kayys.batuta.desktop.api.control.ControlDescriptor;
import tech.kayys.batuta.desktop.api.evidence.DesktopEvidence;
import java.util.List;
import java.util.Optional;

/** A top-level desktop window; intentionally distinct from a browser page or tab. */
public interface DesktopWindow {
    WindowDescriptor descriptor();
    List<ControlDescriptor> controls();
    Optional<DesktopEvidence> screenshot();
    void activate();
}
