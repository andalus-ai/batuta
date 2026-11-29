package tech.kayys.batuta.desktop.macos.window;

import java.util.Optional;

record MacOsWindowSnapshot(String title, boolean focused, boolean minimized, Optional<String> nativeIdentifier) {
}
