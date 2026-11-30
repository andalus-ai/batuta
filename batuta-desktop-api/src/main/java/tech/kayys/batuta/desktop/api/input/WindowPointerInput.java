package tech.kayys.batuta.desktop.api.input;

import tech.kayys.batuta.desktop.api.geometry.WindowPoint;

/**
 * Pointer operations scoped to one selected top-level window.
 *
 * <p>Implementations must re-resolve the window and its current bounds immediately
 * before dispatch, reject stale or minimized targets, and reject points outside
 * the current window bounds. Coordinates are window-local logical units. An
 * implementation must not silently clamp or redirect an out-of-bounds point.</p>
 *
 * <p>This contract does not authorize access to a window or grant OS permissions;
 * the owning session's application allowlist and provider permission checks still apply.</p>
 */
public interface WindowPointerInput {
    void moveTo(WindowPoint point);
    void click(WindowPoint point, PointerButton button);
    void scroll(WindowPoint point, int horizontalAmount, int verticalAmount);
}
