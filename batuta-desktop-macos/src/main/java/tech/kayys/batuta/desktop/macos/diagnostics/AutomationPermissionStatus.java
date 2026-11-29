package tech.kayys.batuta.desktop.macos.diagnostics;

/** Result of an explicit macOS Apple Events Automation permission probe. */
public enum AutomationPermissionStatus {
    GRANTED,
    DENIED,
    UNAVAILABLE,
    UNKNOWN
}
