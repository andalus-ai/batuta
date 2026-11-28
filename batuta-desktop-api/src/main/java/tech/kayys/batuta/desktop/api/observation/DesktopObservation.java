package tech.kayys.batuta.desktop.api.observation;

import tech.kayys.batuta.desktop.api.evidence.DesktopEvidence;
import tech.kayys.batuta.desktop.api.window.WindowDescriptor;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Point-in-time structured observation of the permitted desktop session. */
public record DesktopObservation(Instant observedAt, List<WindowDescriptor> windows,
                                 Optional<DesktopEvidence> screenshot) {
    public DesktopObservation {
        if (observedAt == null) throw new NullPointerException("observedAt must not be null");
        windows = windows == null ? List.of() : List.copyOf(windows);
        screenshot = screenshot == null ? Optional.empty() : screenshot;
    }
}
