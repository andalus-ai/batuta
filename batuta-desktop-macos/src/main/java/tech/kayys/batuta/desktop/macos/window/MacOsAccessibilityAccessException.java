package tech.kayys.batuta.desktop.macos.window;

import java.util.Objects;
import tech.kayys.batuta.desktop.macos.diagnostics.AccessibilityPermissionReport;
import tech.kayys.batuta.desktop.macos.diagnostics.AccessibilityPermissionStatus;

/** Explicit failure raised when window discovery cannot proceed due to AX trust state. */
public final class MacOsAccessibilityAccessException extends IllegalStateException {
    private final AccessibilityPermissionStatus status;

    public MacOsAccessibilityAccessException(AccessibilityPermissionReport report) {
        super(Objects.requireNonNull(report, "report").diagnostic()
                .orElse("macOS Accessibility access is not available."));
        this.status = report.status();
    }

    public AccessibilityPermissionStatus status() {
        return status;
    }
}
