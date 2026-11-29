package tech.kayys.batuta.desktop.macos.control;

import java.util.List;

/**
 * Native tree traversal is isolated behind this adapter so its AX/CoreFoundation
 * ownership and traversal policy can evolve independently of descriptor mapping.
 */
final class MacOsAccessibilityTreeSourceAdapter implements MacOsAccessibilityTreeSource {
    @Override
    public List<MacOsControlSnapshot> readTree(
            int processIdentifier, int windowIndex, MacOsAccessibilityTreeLimits limits) {
        throw new UnsupportedOperationException(
                "Native macOS accessibility-tree traversal is not yet available; use an injected source in tests.");
    }
}
