package tech.kayys.batuta.desktop.api.input;

import tech.kayys.batuta.desktop.api.geometry.ScreenPoint;

/** Explicit coordinate-based input capability; use semantic controls where possible. */
public interface PointerInput {
    void moveTo(ScreenPoint point);
    void click(ScreenPoint point, PointerButton button);
    void scroll(ScreenPoint point, int horizontalAmount, int verticalAmount);
}
