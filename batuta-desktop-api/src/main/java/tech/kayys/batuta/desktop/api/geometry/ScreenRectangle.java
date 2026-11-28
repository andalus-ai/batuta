package tech.kayys.batuta.desktop.api.geometry;

/** Rectangle in logical desktop pixels. */
public record ScreenRectangle(int x, int y, int width, int height) {
    public ScreenRectangle {
        if (width < 0 || height < 0) {
            throw new IllegalArgumentException("width and height must not be negative");
        }
    }
}
