package tech.kayys.batuta.desktop.macos.window;

import java.util.List;

@FunctionalInterface
interface MacOsWindowSource {
    List<MacOsWindowSnapshot> listWindows(int processIdentifier);
}
