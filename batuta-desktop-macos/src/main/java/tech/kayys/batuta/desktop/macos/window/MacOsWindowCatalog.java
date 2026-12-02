package tech.kayys.batuta.desktop.macos.window;

import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import tech.kayys.batuta.desktop.api.id.WindowId;
import tech.kayys.batuta.desktop.api.window.WindowDescriptor;
import tech.kayys.batuta.desktop.macos.diagnostics.AccessibilityPermissionReport;
import tech.kayys.batuta.desktop.macos.diagnostics.AccessibilityPermissionStatus;
import tech.kayys.batuta.desktop.macos.diagnostics.MacOsAccessibilityTrustProbe;

/**
 * Discovers top-level windows for a process through macOS Accessibility.
 * Window IDs are snapshot-scoped because AX does not guarantee a stable
 * cross-session identifier for every application window.
 */
public final class MacOsWindowCatalog {
    private final BooleanSupplier macOs;
    private final Supplier<AccessibilityPermissionReport> permissionCheck;
    private final MacOsWindowSource source;

    public MacOsWindowCatalog() {
        this(
                () -> System.getProperty("os.name", "").toLowerCase().contains("mac"),
                new MacOsAccessibilityTrustProbe()::check,
                processIdentifier -> new MacOsAccessibilityWindowSource().listWindows(processIdentifier));
    }

    MacOsWindowCatalog(
            BooleanSupplier macOs,
            Supplier<AccessibilityPermissionReport> permissionCheck,
            MacOsWindowSource source) {
        this.macOs = Objects.requireNonNull(macOs, "macOs");
        this.permissionCheck = Objects.requireNonNull(permissionCheck, "permissionCheck");
        this.source = Objects.requireNonNull(source, "source");
    }

    public List<WindowDescriptor> listWindows(int processIdentifier) {
        if (processIdentifier <= 0) {
            throw new IllegalArgumentException("processIdentifier must be positive");
        }
        if (!macOs.getAsBoolean()) {
            throw new UnsupportedOperationException("Window discovery is available only on macOS.");
        }

        AccessibilityPermissionReport report = permissionCheck.get();
        if (report.status() != AccessibilityPermissionStatus.GRANTED) {
            throw new MacOsAccessibilityAccessException(report);
        }

        List<MacOsWindowSnapshot> snapshots = source.listWindows(processIdentifier);
        java.util.Map<String, Long> identifierCounts = snapshots.stream()
                .flatMap(snapshot -> snapshot.nativeIdentifier().stream())
                .collect(java.util.stream.Collectors.groupingBy(value -> value, java.util.stream.Collectors.counting()));
        return java.util.stream.IntStream.range(0, snapshots.size())
                .mapToObj(index -> {
                    MacOsWindowSnapshot snapshot = snapshots.get(index);
                    String identity = snapshot.nativeIdentifier()
                            .filter(value -> identifierCounts.getOrDefault(value, 0L) == 1L)
                            .orElse(Integer.toString(index));
                    return new WindowDescriptor(
                            new WindowId(processIdentifier + ":" + identity),
                            snapshot.title(),
                            snapshot.bounds(),
                            snapshot.focused(),
                            snapshot.minimized());
                })
                .toList();
    }

    /**
     * Resolves a previously discovered window against a fresh AX snapshot.
     * Only a unique, application-supplied AXIdentifier is accepted for
     * operations; positional fallback IDs are descriptive, not authority.
     */
    public int resolveWindowIndex(int processIdentifier, WindowDescriptor descriptor) {
        return resolveWindow(processIdentifier, descriptor).index();
    }

    /**
     * Resolves a descriptor against one fresh AX snapshot and returns the geometry
     * and state from that same snapshot. Consumers must use this result rather than
     * the descriptor's potentially stale bounds when validating coordinate input.
     */
    MacOsResolvedWindow resolveWindow(int processIdentifier, WindowDescriptor descriptor) {
        Objects.requireNonNull(descriptor, "descriptor");
        if (processIdentifier <= 0) {
            throw new IllegalArgumentException("processIdentifier must be positive");
        }
        if (!macOs.getAsBoolean()) {
            throw new UnsupportedOperationException("Window discovery is available only on macOS.");
        }
        AccessibilityPermissionReport report = permissionCheck.get();
        if (report.status() != AccessibilityPermissionStatus.GRANTED) {
            throw new MacOsAccessibilityAccessException(report);
        }

        List<MacOsWindowSnapshot> snapshots = source.listWindows(processIdentifier);
        java.util.Map<String, Long> identifierCounts = snapshots.stream()
                .flatMap(snapshot -> snapshot.nativeIdentifier().stream())
                .collect(java.util.stream.Collectors.groupingBy(value -> value, java.util.stream.Collectors.counting()));
        for (int index = 0; index < snapshots.size(); index++) {
            MacOsWindowSnapshot snapshot = snapshots.get(index);
            java.util.Optional<String> identifier = snapshot.nativeIdentifier()
                    .filter(value -> !value.isBlank())
                    .filter(value -> identifierCounts.getOrDefault(value, 0L) == 1L);
            if (identifier.isEmpty()) continue;
            WindowId currentId = new WindowId(processIdentifier + ":" + identifier.get());
            if (currentId.equals(descriptor.id())) return new MacOsResolvedWindow(index, snapshot);
        }
        throw new IllegalStateException(
                "The window no longer has a unique Accessibility identifier; rediscover it before acting.");
    }
}
