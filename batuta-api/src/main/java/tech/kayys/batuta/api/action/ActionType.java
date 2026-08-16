package tech.kayys.batuta.api.action;

/**
 * Every kind of browser action the platform can execute. Each value
 * corresponds 1:1 to a {@code BrowserAction} implementation in
 * {@code batuta-tools} and to an MCP tool descriptor
 * (e.g. {@code NAVIGATE} -> {@code browser.goto}).
 */
public enum ActionType {
    NAVIGATE,
    CLICK,
    DOUBLE_CLICK,
    TYPE,
    HOVER,
    SELECT,
    WAIT,
    SCROLL,
    DRAG_DROP,
    KEYBOARD,
    MOUSE,
    UPLOAD,
    DOWNLOAD,
    SCREENSHOT,
    EXTRACT_TEXT,
    EXTRACT_TABLE,
    EVALUATE_JAVASCRIPT,
    PDF,
    CLOSE_TAB,
    SWITCH_TAB,
    NEW_TAB,
    LIST_TABS,
    ACCESSIBILITY_TREE,
    COOKIE,
    STORAGE,
    CONSOLE,
    NETWORK
}
