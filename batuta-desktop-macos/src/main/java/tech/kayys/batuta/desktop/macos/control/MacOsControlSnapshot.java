package tech.kayys.batuta.desktop.macos.control;

import java.util.Optional;
import tech.kayys.batuta.desktop.api.control.ControlRole;

/** Immutable, native-handle-free snapshot of one accessibility element. */
record MacOsControlSnapshot(
        String nativeIdentifier,
        Optional<String> accessibilityIdentifier,
        Optional<String> parentNativeIdentifier,
        ControlRole role,
        String name,
        Optional<String> value,
        boolean enabled,
        boolean visible,
        boolean focused) {
}
