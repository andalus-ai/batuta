package tech.kayys.batuta.desktop.api;

import org.junit.jupiter.api.Test;
import tech.kayys.batuta.desktop.api.capability.DesktopCapabilities;
import tech.kayys.batuta.desktop.api.capability.DesktopFeature;
import tech.kayys.batuta.desktop.api.geometry.ScreenRectangle;
import tech.kayys.batuta.desktop.api.session.DesktopSessionId;
import tech.kayys.batuta.desktop.api.session.DesktopSessionOptions;

import java.util.EnumSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DesktopApiValueTypesTest {

    @Test
    void capabilitiesAreImmutableAndQueryable() {
        var features = EnumSet.of(DesktopFeature.ACCESSIBILITY_TREE, DesktopFeature.SCREENSHOT);
        var capabilities = new DesktopCapabilities(features);
        features.clear();

        assertThat(capabilities.supports(DesktopFeature.ACCESSIBILITY_TREE)).isTrue();
        assertThat(capabilities.supports(DesktopFeature.SCREENSHOT)).isTrue();
        assertThat(capabilities.supports(DesktopFeature.POINTER_INPUT)).isFalse();
        assertThatThrownBy(() -> capabilities.features().clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void sessionIdRejectsBlankValuesAndCanGenerateIds() {
        assertThat(DesktopSessionId.newId().value()).isNotBlank();
        assertThatIllegalArgumentException().isThrownBy(() -> new DesktopSessionId(" "));
    }

    @Test
    void sessionOptionsDefensivelyCopyApplicationAllowlist() {
        var allowed = new java.util.HashSet<>(Set.of("com.example.editor"));
        var options = new DesktopSessionOptions(allowed, false);
        allowed.clear();

        assertThat(options.allowedApplicationIds()).containsExactly("com.example.editor");
        assertThat(options.captureEvidenceByDefault()).isFalse();
    }

    @Test
    void rectangleRejectsNegativeDimensions() {
        assertThatIllegalArgumentException().isThrownBy(
                () -> new ScreenRectangle(0, 0, -1, 10));
        assertThatIllegalArgumentException().isThrownBy(
                () -> new ScreenRectangle(0, 0, 10, -1));
    }
}
