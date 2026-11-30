package tech.kayys.batuta.desktop.macos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;
import org.junit.jupiter.api.Test;
import tech.kayys.batuta.desktop.api.capability.DesktopFeature;
import tech.kayys.batuta.desktop.api.session.DesktopSessionOptions;
import tech.kayys.batuta.desktop.macos.application.MacOsRunningApplicationCatalog;
import tech.kayys.batuta.desktop.macos.control.MacOsControlCatalog;
import tech.kayys.batuta.desktop.macos.window.MacOsWindowCatalog;

class MacOsDesktopProviderTest {
    @Test
    void declaresOnlyImplementedDiscoveryAndSemanticControlFeatures() {
        var provider = new MacOsDesktopProvider(
                () -> false, new MacOsRunningApplicationCatalog(),
                new MacOsWindowCatalog(), new MacOsControlCatalog());

        assertThat(provider.id()).isEqualTo("macos");
        assertThat(provider.capabilities().features()).containsExactlyInAnyOrder(
                DesktopFeature.APPLICATION_DISCOVERY,
                DesktopFeature.WINDOW_DISCOVERY,
                DesktopFeature.ACCESSIBILITY_TREE,
                DesktopFeature.SEMANTIC_CONTROL_ACTION,
                DesktopFeature.CONTROL_VALUE);
        assertThat(provider.capabilities().supports(DesktopFeature.POINTER_INPUT)).isFalse();
        assertThat(provider.capabilities().supports(DesktopFeature.KEYBOARD_INPUT)).isFalse();
        assertThat(provider.capabilities().supports(DesktopFeature.SCREENSHOT)).isFalse();
    }

    @Test
    void rejectsNonMacOsBeforeOpeningSession() {
        var provider = new MacOsDesktopProvider(
                () -> false, new MacOsRunningApplicationCatalog(),
                new MacOsWindowCatalog(), new MacOsControlCatalog());

        assertThatThrownBy(() -> provider.openSession(
                new DesktopSessionOptions(Set.of("com.example.app:123"), false)))
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessageContaining("only on macOS");
    }

    @Test
    void allowlistAcceptsStableBundleIdButNotGenericProcessFallback() {
        assertThat(MacOsDesktopSession.isAllowedApplication(
                new tech.kayys.batuta.desktop.api.id.ApplicationId("com.example.editor:412"),
                Set.of("com.example.editor"))).isTrue();
        assertThat(MacOsDesktopSession.isAllowedApplication(
                new tech.kayys.batuta.desktop.api.id.ApplicationId("process:412"),
                Set.of("process"))).isFalse();
        assertThat(MacOsDesktopSession.isAllowedApplication(
                new tech.kayys.batuta.desktop.api.id.ApplicationId("process:412"),
                Set.of("process:412"))).isTrue();
    }

    @Test
    void requiresAnExplicitApplicationAllowlist() {
        var provider = new MacOsDesktopProvider(
                () -> true, new MacOsRunningApplicationCatalog(),
                new MacOsWindowCatalog(), new MacOsControlCatalog());

        assertThatThrownBy(() -> provider.openSession(DesktopSessionOptions.defaults()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("allowed application ID");
    }
}
