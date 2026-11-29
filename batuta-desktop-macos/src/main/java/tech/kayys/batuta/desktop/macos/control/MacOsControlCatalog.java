package tech.kayys.batuta.desktop.macos.control;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import tech.kayys.batuta.desktop.api.control.ControlDescriptor;
import tech.kayys.batuta.desktop.api.id.ControlId;
import tech.kayys.batuta.desktop.macos.diagnostics.AccessibilityPermissionReport;
import tech.kayys.batuta.desktop.macos.diagnostics.AccessibilityPermissionStatus;
import tech.kayys.batuta.desktop.macos.window.MacOsAccessibilityAccessException;

/** Maps bounded macOS accessibility snapshots to provider-neutral control descriptors. */
public final class MacOsControlCatalog {
    private final BooleanSupplier macOs;
    private final Supplier<AccessibilityPermissionReport> permissionCheck;
    private final MacOsAccessibilityTreeSource source;

    public MacOsControlCatalog() {
        this(
                () -> System.getProperty("os.name", "").toLowerCase().contains("mac"),
                new tech.kayys.batuta.desktop.macos.diagnostics.MacOsAccessibilityTrustProbe()::check,
                (processIdentifier, windowIndex, limits) ->
                        new MacOsAccessibilityTreeSourceAdapter()
                                .readTree(processIdentifier, windowIndex, limits));
    }

    MacOsControlCatalog(
            BooleanSupplier macOs,
            Supplier<AccessibilityPermissionReport> permissionCheck,
            MacOsAccessibilityTreeSource source) {
        this.macOs = Objects.requireNonNull(macOs, "macOs");
        this.permissionCheck = Objects.requireNonNull(permissionCheck, "permissionCheck");
        this.source = Objects.requireNonNull(source, "source");
    }

    /**
     * Lists semantic controls in depth-first order. The window index is the
     * zero-based position in the latest {@code MacOsWindowCatalog.listWindows}
     * snapshot; it is intentionally not a durable window identity.
     */
    public List<ControlDescriptor> listControls(
            int processIdentifier, int windowIndex, MacOsAccessibilityTreeLimits limits) {
        if (processIdentifier <= 0) {
            throw new IllegalArgumentException("processIdentifier must be positive");
        }
        if (windowIndex < 0) {
            throw new IllegalArgumentException("windowIndex must not be negative");
        }
        Objects.requireNonNull(limits, "limits");
        if (!macOs.getAsBoolean()) {
            throw new UnsupportedOperationException("Accessibility control discovery is available only on macOS.");
        }
        AccessibilityPermissionReport report = permissionCheck.get();
        if (report.status() != AccessibilityPermissionStatus.GRANTED) {
            throw new MacOsAccessibilityAccessException(report);
        }

        List<MacOsControlSnapshot> snapshots =
                source.readTree(processIdentifier, windowIndex, limits);
        if (snapshots.size() > limits.maxNodes()) {
            throw new IllegalStateException("Accessibility source exceeded the configured node limit.");
        }

        List<ControlDescriptor> result = new ArrayList<>(snapshots.size());
        Set<String> seen = new HashSet<>();
        for (int index = 0; index < snapshots.size(); index++) {
            MacOsControlSnapshot snapshot = Objects.requireNonNull(snapshots.get(index), "snapshot");
            String nativeId = requireIdentifier(snapshot.nativeIdentifier());
            if (!seen.add(nativeId)) {
                throw new IllegalStateException("Accessibility source returned a duplicate node identifier.");
            }
            ControlId id = new ControlId("pid:" + processIdentifier + ":window:" + windowIndex + ":node:" + nativeId);
            var parent = snapshot.parentNativeIdentifier()
                    .filter(seen::contains)
                    .map(parentId -> new ControlId(
                            "pid:" + processIdentifier + ":window:" + windowIndex + ":node:" + parentId));
            result.add(new ControlDescriptor(
                    id, parent, snapshot.role(), snapshot.name(), snapshot.value(),
                    java.util.Optional.empty(), snapshot.enabled(), snapshot.visible(), snapshot.focused()));
        }
        return List.copyOf(result);
    }

    private static String requireIdentifier(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Accessibility source returned a blank node identifier.");
        }
        return value;
    }
}
