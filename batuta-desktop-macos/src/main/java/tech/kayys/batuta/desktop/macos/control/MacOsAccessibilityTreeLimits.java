package tech.kayys.batuta.desktop.macos.control;

/** Hard bounds for one accessibility-tree read. */
public record MacOsAccessibilityTreeLimits(int maxDepth, int maxNodes) {
    public static final MacOsAccessibilityTreeLimits DEFAULT = new MacOsAccessibilityTreeLimits(32, 2_000);

    public MacOsAccessibilityTreeLimits {
        if (maxDepth < 0 || maxDepth > 128) {
            throw new IllegalArgumentException("maxDepth must be between 0 and 128");
        }
        if (maxNodes < 1 || maxNodes > 20_000) {
            throw new IllegalArgumentException("maxNodes must be between 1 and 20000");
        }
    }
}
