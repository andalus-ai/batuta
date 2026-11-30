package tech.kayys.batuta.desktop.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import tech.kayys.batuta.desktop.api.geometry.WindowPoint;

class WindowPointTest {
    @Test
    void acceptsWindowLocalLogicalCoordinates() {
        assertThat(new WindowPoint(0, 0)).isEqualTo(new WindowPoint(0, 0));
        assertThat(new WindowPoint(120, 80).x()).isEqualTo(120);
    }

    @Test
    void rejectsNegativeCoordinates() {
        assertThatThrownBy(() -> new WindowPoint(-1, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new WindowPoint(0, -1))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
