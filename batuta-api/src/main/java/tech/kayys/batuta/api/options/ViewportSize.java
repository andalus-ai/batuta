package tech.kayys.batuta.api.options;

/**
 * Viewport dimensions, in CSS pixels, for a browser context.
 *
 * @param width  viewport width, must be positive
 * @param height viewport height, must be positive
 */
public record ViewportSize(int width, int height) {

    public static final ViewportSize DEFAULT = new ViewportSize(1280, 800);

    public ViewportSize {
        if (width <= 0) {
            throw new IllegalArgumentException("width must be positive, was " + width);
        }
        if (height <= 0) {
            throw new IllegalArgumentException("height must be positive, was " + height);
        }
    }
}
