package tech.kayys.batuta.desktop.macos.window;

import java.util.Optional;
import tech.kayys.batuta.desktop.api.geometry.ScreenRectangle;

/** Validates native AX geometry before exposing provider-neutral logical screen bounds. */
final class MacOsWindowGeometry {
    private MacOsWindowGeometry() { }

    static Optional<ScreenRectangle> rectangle(double x, double y, double width, double height) {
        if (!finiteInt(x) || !finiteInt(y) || !finiteInt(width) || !finiteInt(height)
                || width < 0 || height < 0) return Optional.empty();
        return Optional.of(new ScreenRectangle(
                (int) Math.round(x), (int) Math.round(y),
                (int) Math.round(width), (int) Math.round(height)));
    }

    private static boolean finiteInt(double value) {
        return Double.isFinite(value) && value >= Integer.MIN_VALUE && value <= Integer.MAX_VALUE;
    }
}
