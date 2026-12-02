package tech.kayys.batuta.desktop.macos.control;

import java.util.List;

/**
 * Reads a bounded, flat accessibility-tree snapshot for one top-level window.
 * Implementations must release native resources before returning and must not
 * expose native handles through the returned values.
 */
@FunctionalInterface
interface MacOsAccessibilityTreeSource {
    List<MacOsControlSnapshot> readTree(
            int processIdentifier, int windowIndex, MacOsAccessibilityTreeLimits limits);

    /**
     * Reads the window identified by its unique application-provided AXIdentifier.
     * Implementations should resolve it from a fresh AXWindows list; the index is
     * only a snapshot position used to preserve provider-neutral control IDs.
     */
    default List<MacOsControlSnapshot> readTree(
            int processIdentifier, int windowIndex, String expectedWindowAccessibilityIdentifier,
            MacOsAccessibilityTreeLimits limits) {
        if (expectedWindowAccessibilityIdentifier == null || expectedWindowAccessibilityIdentifier.isBlank()) {
            throw new IllegalArgumentException("A stable window AXIdentifier is required.");
        }
        return readTree(processIdentifier, windowIndex, limits);
    }
}
