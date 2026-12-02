package tech.kayys.batuta.desktop.macos.control;

/** Semantic AX operations scoped by stable window and control identities. */
interface MacOsControlActionSource {
    void focus(int processIdentifier, int windowIndex, String expectedWindowAccessibilityIdentifier,
            String nativeIdentifier, String expectedAccessibilityIdentifier);
    void invoke(int processIdentifier, int windowIndex, String expectedWindowAccessibilityIdentifier,
            String nativeIdentifier, String expectedAccessibilityIdentifier);
    void setValue(int processIdentifier, int windowIndex, String expectedWindowAccessibilityIdentifier,
            String nativeIdentifier, String expectedAccessibilityIdentifier, String value);
}
