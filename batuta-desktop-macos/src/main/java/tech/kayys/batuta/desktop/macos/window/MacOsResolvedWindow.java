package tech.kayys.batuta.desktop.macos.window;

/**
 * Window identity and state resolved from one fresh Accessibility snapshot.
 *
 * <p>The index is valid only for the snapshot used to create this value. The
 * snapshot's bounds and minimized/focused state must be used together; callers
 * must not combine the index with geometry from an earlier discovery result.</p>
 */
record MacOsResolvedWindow(int index, MacOsWindowSnapshot snapshot) {
    MacOsResolvedWindow {
        if (index < 0) throw new IllegalArgumentException("index must not be negative");
        if (snapshot == null) throw new NullPointerException("snapshot");
    }
}
