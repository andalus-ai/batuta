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
}
