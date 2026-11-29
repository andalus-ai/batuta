package tech.kayys.batuta.desktop.macos.diagnostics;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/** Non-sensitive result of checking whether this process can query macOS Accessibility APIs. */
public record AccessibilityPermissionReport(
        AccessibilityPermissionStatus status,
        Instant checkedAt,
        Optional<String> diagnostic) {
    public AccessibilityPermissionReport {
        status = Objects.requireNonNull(status, "status");
        checkedAt = Objects.requireNonNull(checkedAt, "checkedAt");
        diagnostic = diagnostic == null ? Optional.empty() : diagnostic;
    }
}
