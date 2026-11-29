package tech.kayys.batuta.desktop.macos.control;

/** Semantic AX operations for a snapshot-scoped control identifier. */
interface MacOsControlActionSource {
    void focus(int processIdentifier, int windowIndex, String nativeIdentifier);
    void invoke(int processIdentifier, int windowIndex, String nativeIdentifier);
    void setValue(int processIdentifier, int windowIndex, String nativeIdentifier, String value);
}
