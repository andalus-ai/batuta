package tech.kayys.batuta.desktop.macos.control;

/** Semantic AX operations for a snapshot-scoped control identifier. */
interface MacOsControlActionSource {
    void focus(int processIdentifier, int windowIndex, String nativeIdentifier, String expectedAccessibilityIdentifier);
    void invoke(int processIdentifier, int windowIndex, String nativeIdentifier, String expectedAccessibilityIdentifier);
    void setValue(int processIdentifier, int windowIndex, String nativeIdentifier,
            String expectedAccessibilityIdentifier, String value);
}
