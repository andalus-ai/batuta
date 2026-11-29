package tech.kayys.batuta.desktop.macos.application;

import java.util.Optional;

/** Internal snapshot of one running NSRunningApplication instance. */
record MacOsRunningApplication(
        int processIdentifier,
        Optional<String> bundleIdentifier,
        String localizedName,
        Optional<String> executablePath) {
}
