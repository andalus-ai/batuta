package tech.kayys.batuta.desktop.api.capability;

/** Independently discoverable desktop operations supported by a provider. */
public enum DesktopFeature {
    APPLICATION_DISCOVERY,
    APPLICATION_LAUNCH,
    WINDOW_DISCOVERY,
    WINDOW_ACTIVATION,
    ACCESSIBILITY_TREE,
    SEMANTIC_CONTROL_ACTION,
    CONTROL_VALUE,
    POINTER_INPUT,
    KEYBOARD_INPUT,
    SCREENSHOT,
    CLIPBOARD_READ,
    CLIPBOARD_WRITE,
    WINDOW_RESIZE,
    WINDOW_MOVE
}
