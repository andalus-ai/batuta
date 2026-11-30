package tech.kayys.batuta.desktop.macos.window;

import java.util.Optional;
import tech.kayys.batuta.desktop.api.geometry.ScreenRectangle;

record MacOsWindowSnapshot(
        String title,
        boolean focused,
        boolean minimized,
        Optional<String> nativeIdentifier,
        Optional<ScreenRectangle> bounds) {
    MacOsWindowSnapshot {
        nativeIdentifier = nativeIdentifier == null ? Optional.empty() : nativeIdentifier;
        bounds = bounds == null ? Optional.empty() : bounds;
    }
}
