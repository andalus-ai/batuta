package tech.kayys.batuta.desktop.macos.diagnostics;

/** Result of checking this process's macOS Accessibility trust state. */
public enum AccessibilityPermissionStatus {
    GRANTED,
    DENIED,
    UNAVAILABLE,
    UNKNOWN
}
