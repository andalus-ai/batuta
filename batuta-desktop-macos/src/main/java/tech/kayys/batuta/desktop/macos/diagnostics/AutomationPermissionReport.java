package tech.kayys.batuta.desktop.macos.diagnostics;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/** Non-sensitive result of checking whether this process can send Apple Events to System Events. */
public record AutomationPermissionReport(
        AutomationPermissionStatus status,
        Instant checkedAt,
        Optional<String> diagnostic) {
    public AutomationPermissionReport {
        status = Objects.requireNonNull(status, "status");
        checkedAt = Objects.requireNonNull(checkedAt, "checkedAt");
        diagnostic = diagnostic == null ? Optional.empty() : diagnostic;
    }
}
