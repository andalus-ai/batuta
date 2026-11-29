package tech.kayys.batuta.desktop.macos.diagnostics;

/** Result of an explicit macOS Accessibility permission probe. */
public enum AccessibilityPermissionStatus {
    GRANTED,
    DENIED,
    UNAVAILABLE,
    UNKNOWN
}
