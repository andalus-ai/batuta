package tech.kayys.batuta.desktop.api.session;

import tech.kayys.batuta.desktop.api.application.DesktopApplication;
import tech.kayys.batuta.desktop.api.application.DesktopApplicationLauncher;
import tech.kayys.batuta.desktop.api.clipboard.DesktopClipboard;
import tech.kayys.batuta.desktop.api.capability.DesktopCapabilities;
import tech.kayys.batuta.desktop.api.input.KeyboardInput;
import tech.kayys.batuta.desktop.api.input.PointerInput;
import tech.kayys.batuta.desktop.api.observation.DesktopObservation;
import tech.kayys.batuta.desktop.api.window.DesktopWindow;
import java.util.List;
import java.util.Optional;

/** A bounded desktop automation session. The session owns its provider resources. */
public interface DesktopSession extends AutoCloseable {
    DesktopSessionId id();
    DesktopCapabilities capabilities();
    List<DesktopApplication> applications();
    List<DesktopWindow> windows();
    DesktopObservation observe();

    /** Present only when the provider advertises {@code APPLICATION_LAUNCH}. */
    Optional<DesktopApplicationLauncher> applicationLauncher();

    /** Present only when clipboard access is permitted and supported. */
    Optional<DesktopClipboard> clipboard();

    /** Present only when the provider advertises {@code POINTER_INPUT}. */
    Optional<PointerInput> pointerInput();

    /** Present only when the provider advertises {@code KEYBOARD_INPUT}. */
    Optional<KeyboardInput> keyboardInput();

    @Override
    void close();
}
