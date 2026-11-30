package tech.kayys.batuta.desktop.api.geometry;

/**
 * A point relative to the content coordinate origin of a selected desktop window.
 * Coordinates are logical desktop units, not physical display pixels.
 */
public record WindowPoint(int x, int y) {
    public WindowPoint {
        if (x < 0 || y < 0) {
            throw new IllegalArgumentException("window-local coordinates must not be negative");
        }
    }
}
