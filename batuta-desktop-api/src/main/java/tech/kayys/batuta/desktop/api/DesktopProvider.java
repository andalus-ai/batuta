package tech.kayys.batuta.desktop.api;

import tech.kayys.batuta.desktop.api.session.DesktopSession;
import tech.kayys.batuta.desktop.api.session.DesktopSessionOptions;
import tech.kayys.batuta.desktop.api.capability.DesktopCapabilities;

/** Provider SPI implemented by a platform-specific desktop integration. */
public interface DesktopProvider {
    String id();
    String displayName();
    DesktopCapabilities capabilities();
    DesktopSession openSession(DesktopSessionOptions options);
}
