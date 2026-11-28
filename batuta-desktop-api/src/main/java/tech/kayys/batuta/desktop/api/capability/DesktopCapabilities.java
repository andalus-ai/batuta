package tech.kayys.batuta.desktop.api.capability;

import java.util.Objects;
import java.util.Set;

/** Immutable feature declaration for a desktop provider or session. */
public record DesktopCapabilities(Set<DesktopFeature> features) {
    public DesktopCapabilities {
        features = features == null ? Set.of() : Set.copyOf(features);
    }

    public boolean supports(DesktopFeature feature) {
        return features.contains(Objects.requireNonNull(feature, "feature"));
    }

    public static DesktopCapabilities none() {
        return new DesktopCapabilities(Set.of());
    }
}
