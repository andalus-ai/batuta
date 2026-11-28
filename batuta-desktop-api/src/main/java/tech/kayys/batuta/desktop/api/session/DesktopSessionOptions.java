package tech.kayys.batuta.desktop.api.session;

import java.util.Set;

/** Immutable launch policy for a desktop session. Empty allowlists mean provider defaults, not unrestricted access. */
public record DesktopSessionOptions(Set<String> allowedApplicationIds,
                                    boolean captureEvidenceByDefault) {
    public DesktopSessionOptions {
        allowedApplicationIds = allowedApplicationIds == null
                ? Set.of() : Set.copyOf(allowedApplicationIds);
        if (allowedApplicationIds.stream().anyMatch(String::isBlank)) {
            throw new IllegalArgumentException("allowed application ids must not be blank");
        }
    }

    public static DesktopSessionOptions defaults() {
        return new DesktopSessionOptions(Set.of(), false);
    }
}
