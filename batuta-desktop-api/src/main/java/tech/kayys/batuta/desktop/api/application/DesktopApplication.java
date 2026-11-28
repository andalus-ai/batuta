package tech.kayys.batuta.desktop.api.application;

import tech.kayys.batuta.desktop.api.window.DesktopWindow;
import java.util.List;

/** A running desktop application within a session's permitted scope. */
public interface DesktopApplication {
    ApplicationDescriptor descriptor();
    List<DesktopWindow> windows();
    void activate();
}
