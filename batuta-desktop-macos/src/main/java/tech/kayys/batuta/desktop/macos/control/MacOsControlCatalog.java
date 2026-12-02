package tech.kayys.batuta.desktop.macos.control;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import tech.kayys.batuta.desktop.api.control.ControlDescriptor;
import tech.kayys.batuta.desktop.api.control.ControlRole;
import tech.kayys.batuta.desktop.api.control.DesktopControl;
import tech.kayys.batuta.desktop.api.id.ControlId;
import tech.kayys.batuta.desktop.macos.diagnostics.AccessibilityPermissionReport;
import tech.kayys.batuta.desktop.macos.diagnostics.AccessibilityPermissionStatus;
import tech.kayys.batuta.desktop.macos.window.MacOsAccessibilityAccessException;

/** Maps bounded macOS accessibility snapshots to provider-neutral controls. */
public final class MacOsControlCatalog {
    private final BooleanSupplier macOs;
    private final Supplier<AccessibilityPermissionReport> permissionCheck;
    private final MacOsAccessibilityTreeSource source;
    private final Supplier<MacOsControlActionSource> actionSource;

    public MacOsControlCatalog() {
        this(
                () -> System.getProperty("os.name", "").toLowerCase().contains("mac"),
                new tech.kayys.batuta.desktop.macos.diagnostics.MacOsAccessibilityTrustProbe()::check,
                nativeTreeSource(),
                MacOsAccessibilityControlActionSource::new);
    }

    private static MacOsAccessibilityTreeSource nativeTreeSource() {
        return new MacOsAccessibilityTreeSource() {
            @Override
            public List<MacOsControlSnapshot> readTree(
                    int processIdentifier, int windowIndex, MacOsAccessibilityTreeLimits limits) {
                return new MacOsAccessibilityTreeSourceAdapter()
                        .readTree(processIdentifier, windowIndex, limits);
            }

            @Override
            public List<MacOsControlSnapshot> readTree(
                    int processIdentifier, int windowIndex, String expectedWindowAccessibilityIdentifier,
                    MacOsAccessibilityTreeLimits limits) {
                return new MacOsAccessibilityTreeSourceAdapter()
                        .readTree(processIdentifier, windowIndex, expectedWindowAccessibilityIdentifier, limits);
            }
        };
    }

    MacOsControlCatalog(
            BooleanSupplier macOs,
            Supplier<AccessibilityPermissionReport> permissionCheck,
            MacOsAccessibilityTreeSource source) {
        this(macOs, permissionCheck, source, () -> {
            throw new UnsupportedOperationException("Semantic control actions are not configured.");
        });
    }

    MacOsControlCatalog(
            BooleanSupplier macOs,
            Supplier<AccessibilityPermissionReport> permissionCheck,
            MacOsAccessibilityTreeSource source,
            Supplier<MacOsControlActionSource> actionSource) {
        this.macOs = Objects.requireNonNull(macOs, "macOs");
        this.permissionCheck = Objects.requireNonNull(permissionCheck, "permissionCheck");
        this.source = Objects.requireNonNull(source, "source");
        this.actionSource = Objects.requireNonNull(actionSource, "actionSource");
    }

    /**
     * Lists controls in depth-first order. The window index is the zero-based
     * position in the latest window snapshot and is not a durable identity.
     */
    public List<ControlDescriptor> listControls(
            int processIdentifier, int windowIndex, MacOsAccessibilityTreeLimits limits) {
        return listControls(processIdentifier, windowIndex, null, limits);
    }

    /** Lists controls from the fresh native window matching the supplied AXIdentifier. */
    public List<ControlDescriptor> listControls(
            int processIdentifier, int windowIndex, String expectedWindowAccessibilityIdentifier,
            MacOsAccessibilityTreeLimits limits) {
        requireAccess(processIdentifier, windowIndex);
        Objects.requireNonNull(limits, "limits");
        List<MacOsControlSnapshot> snapshots = expectedWindowAccessibilityIdentifier == null
                ? source.readTree(processIdentifier, windowIndex, limits)
                : source.readTree(processIdentifier, windowIndex, expectedWindowAccessibilityIdentifier, limits);
        if (snapshots.size() > limits.maxNodes()) {
            throw new IllegalStateException("Accessibility source exceeded the configured node limit.");
        }

        List<ControlDescriptor> result = new ArrayList<>(snapshots.size());
        Set<String> seen = new HashSet<>();
        for (MacOsControlSnapshot snapshot : snapshots) {
            Objects.requireNonNull(snapshot, "snapshot");
            String nativeId = requireIdentifier(snapshot.nativeIdentifier());
            if (!seen.add(nativeId)) {
                throw new IllegalStateException("Accessibility source returned a duplicate node identifier.");
            }
            ControlId id = controlId(processIdentifier, windowIndex, nativeId);
            var parent = snapshot.parentNativeIdentifier()
                    .filter(seen::contains)
                    .map(parentId -> controlId(processIdentifier, windowIndex, parentId));
            result.add(new ControlDescriptor(
                    id, parent, snapshot.role(), snapshot.name(), snapshot.value(),
                    java.util.Optional.empty(), snapshot.enabled(), snapshot.visible(), snapshot.focused()));
        }
        return List.copyOf(result);
    }

    /**
     * Creates a semantic handle for a descriptor from this provider's latest tree
     * snapshot. Each action re-reads the tree and validates the target's role and
     * accessible name before dispatch. Native handles are never retained.
     */
    public DesktopControl control(int processIdentifier, int windowIndex, ControlDescriptor descriptor) {
        return control(processIdentifier, () -> windowIndex, descriptor);
    }

    /**
     * Creates a semantic handle whose parent window index is resolved from the
     * latest provider snapshot for every operation. The supplier must fail closed
     * when the original window cannot be uniquely identified.
     */
    public DesktopControl control(
            int processIdentifier, IntSupplier currentWindowIndex, ControlDescriptor descriptor) {
        return control(processIdentifier, currentWindowIndex, null, descriptor);
    }

    /**
     * Creates a semantic handle bound to the application's unique window AXIdentifier.
     * The native action adapter resolves this identity from a fresh AXWindows list
     * immediately before dispatch; the index is retained only for compatibility
     * with the control-tree snapshot path.
     */
    public DesktopControl control(
            int processIdentifier, IntSupplier currentWindowIndex,
            String expectedWindowAccessibilityIdentifier, ControlDescriptor descriptor) {
        Objects.requireNonNull(descriptor, "descriptor");
        Objects.requireNonNull(currentWindowIndex, "currentWindowIndex");
        int initialWindowIndex = currentWindowIndex.getAsInt();
        requireAccess(processIdentifier, initialWindowIndex);
        String prefix = "pid:" + processIdentifier + ":window:" + initialWindowIndex + ":node:";
        String id = descriptor.id().value();
        if (!id.startsWith(prefix)) {
            throw new IllegalArgumentException("Control descriptor does not belong to this application/window snapshot.");
        }
        String nativeIdentifier = requireIdentifier(id.substring(prefix.length()));
        List<MacOsControlSnapshot> initialTree = readTree(
                processIdentifier, initialWindowIndex, expectedWindowAccessibilityIdentifier,
                MacOsAccessibilityTreeLimits.DEFAULT);
        MacOsControlSnapshot original = findByPath(initialTree, nativeIdentifier);
        verifyDescriptorIdentity(original, descriptor);
        String expectedAccessibilityIdentifier =
                requireUniqueAccessibilityIdentifier(initialTree, original);

        return new DesktopControl() {
            @Override
            public ControlDescriptor descriptor() {
                return descriptor;
            }

            @Override
            public void invoke() {
                ActionTarget target = resolveActionTarget();
                actions().invoke(processIdentifier, target.windowIndex(), target.windowAccessibilityIdentifier(),
                        target.nativeIdentifier(), target.accessibilityIdentifier());
            }

            @Override
            public void focus() {
                ActionTarget target = resolveActionTarget();
                actions().focus(processIdentifier, target.windowIndex(), target.windowAccessibilityIdentifier(),
                        target.nativeIdentifier(), target.accessibilityIdentifier());
            }

            @Override
            public void setValue(String value) {
                Objects.requireNonNull(value, "value");
                ActionTarget target = resolveActionTarget();
                actions().setValue(processIdentifier, target.windowIndex(), target.windowAccessibilityIdentifier(),
                        target.nativeIdentifier(), target.accessibilityIdentifier(), value);
            }

            private ActionTarget resolveActionTarget() {
                int windowIndex = currentWindowIndex.getAsInt();
                requireAccess(processIdentifier, windowIndex);
                List<MacOsControlSnapshot> currentTree = readTree(
                        processIdentifier, windowIndex, expectedWindowAccessibilityIdentifier,
                        MacOsAccessibilityTreeLimits.DEFAULT);
                MacOsControlSnapshot current = findByPath(currentTree, nativeIdentifier);
                verifyDescriptorIdentity(current, descriptor);
                String currentAccessibilityIdentifier =
                        requireUniqueAccessibilityIdentifier(currentTree, current);
                if (!expectedAccessibilityIdentifier.equals(currentAccessibilityIdentifier)) {
                    throw new IllegalStateException(
                            "The accessibility control identifier changed; rediscover controls before acting.");
                }
                if (!current.enabled()) {
                    throw new IllegalStateException("The accessibility control is disabled.");
                }
                if (!current.visible()) {
                    throw new IllegalStateException("The accessibility control is not visible.");
                }
                if (expectedWindowAccessibilityIdentifier == null || expectedWindowAccessibilityIdentifier.isBlank()) {
                    throw new IllegalStateException(
                            "The window has no stable application-provided AXIdentifier; rediscover it before acting.");
                }
                return new ActionTarget(windowIndex, expectedWindowAccessibilityIdentifier,
                        current.nativeIdentifier(), currentAccessibilityIdentifier);
            }

            private MacOsControlActionSource actions() {
                return actionSource.get();
            }
        };
    }

    private static MacOsControlSnapshot findByPath(List<MacOsControlSnapshot> snapshots, String nativeIdentifier) {
        List<MacOsControlSnapshot> matches = snapshots.stream()
                .filter(snapshot -> nativeIdentifier.equals(snapshot.nativeIdentifier()))
                .toList();
        if (matches.size() != 1) {
            throw new IllegalStateException(
                    "The control path is missing or ambiguous in the current accessibility tree; rediscover controls.");
        }
        return matches.getFirst();
    }

    private static void verifyDescriptorIdentity(
            MacOsControlSnapshot current, ControlDescriptor descriptor) {
        if (current.role() != descriptor.role() || !current.name().equals(descriptor.name())) {
            throw new IllegalStateException(
                    "The accessibility element at this path changed identity; rediscover controls before acting.");
        }
        if (current.role() == ControlRole.UNKNOWN || current.name().isBlank()) {
            throw new IllegalStateException(
                    "The control has no sufficiently specific semantic identity for a safe action.");
        }
    }

    private static String requireUniqueAccessibilityIdentifier(
            List<MacOsControlSnapshot> snapshots, MacOsControlSnapshot target) {
        String identifier = target.accessibilityIdentifier()
                .filter(value -> !value.isBlank())
                .orElseThrow(() -> new IllegalStateException(
                        "The control has no application-provided AXIdentifier and cannot be acted on safely."));
        long matches = snapshots.stream()
                .filter(candidate -> candidate.accessibilityIdentifier().filter(identifier::equals).isPresent())
                .count();
        if (matches != 1) {
            throw new IllegalStateException(
                    "The control AXIdentifier is missing or ambiguous in the current accessibility tree.");
        }
        return identifier;
    }

    private List<MacOsControlSnapshot> readTree(
            int processIdentifier, int windowIndex, String expectedWindowAccessibilityIdentifier,
            MacOsAccessibilityTreeLimits limits) {
        return expectedWindowAccessibilityIdentifier == null
                ? source.readTree(processIdentifier, windowIndex, limits)
                : source.readTree(processIdentifier, windowIndex, expectedWindowAccessibilityIdentifier, limits);
    }

    private void requireAccess(int processIdentifier, int windowIndex) {
        if (processIdentifier <= 0) throw new IllegalArgumentException("processIdentifier must be positive");
        if (windowIndex < 0) throw new IllegalArgumentException("windowIndex must not be negative");
        if (!macOs.getAsBoolean()) {
            throw new UnsupportedOperationException("macOS Accessibility operations are available only on macOS.");
        }
        AccessibilityPermissionReport report = permissionCheck.get();
        if (report.status() != AccessibilityPermissionStatus.GRANTED) {
            throw new MacOsAccessibilityAccessException(report);
        }
    }

    private static ControlId controlId(int pid, int window, String nativeId) {
        return new ControlId("pid:" + pid + ":window:" + window + ":node:" + nativeId);
    }

    private static String requireIdentifier(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Accessibility source returned a blank node identifier.");
        }
        return value;
    }

    private record ActionTarget(
            int windowIndex, String windowAccessibilityIdentifier,
            String nativeIdentifier, String accessibilityIdentifier) { }
}
