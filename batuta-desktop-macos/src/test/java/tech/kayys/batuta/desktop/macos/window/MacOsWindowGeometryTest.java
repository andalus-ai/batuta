package tech.kayys.batuta.desktop.macos.window;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tech.kayys.batuta.desktop.api.geometry.ScreenRectangle;

class MacOsWindowGeometryTest {
    @Test
    void mapsFiniteNativeGeometryToLogicalScreenBounds() {
        assertThat(MacOsWindowGeometry.rectangle(10.4, -20.6, 800.2, 600.8))
                .contains(new ScreenRectangle(10, -21, 800, 601));
    }

    @Test
    void rejectsNonFiniteOrOutOfRangeGeometry() {
        assertThat(MacOsWindowGeometry.rectangle(Double.NaN, 0, 10, 10)).isEmpty();
        assertThat(MacOsWindowGeometry.rectangle(0, Double.POSITIVE_INFINITY, 10, 10)).isEmpty();
        assertThat(MacOsWindowGeometry.rectangle(0, 0, Double.MAX_VALUE, 10)).isEmpty();
    }

    @Test
    void rejectsNegativeDimensions() {
        assertThat(MacOsWindowGeometry.rectangle(0, 0, -1, 10)).isEmpty();
        assertThat(MacOsWindowGeometry.rectangle(0, 0, 10, -1)).isEmpty();
    }
}
