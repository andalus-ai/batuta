package tech.kayys.batuta.desktop.macos.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MacOsRunningApplicationCatalogTest {
    @Test
    void mapsRunningApplicationMetadataToProviderNeutralDescriptors() {
        var catalog = new MacOsRunningApplicationCatalog(
                () -> true,
                () -> List.of(new MacOsRunningApplication(
                        412,
                        Optional.of("com.example.editor"),
                        "Example Editor",
                        Optional.of("/Applications/Example Editor.app/Contents/MacOS/Editor"))));

        var applications = catalog.listRunningApplications();

        assertThat(applications).hasSize(1);
        assertThat(applications.getFirst().id().value()).isEqualTo("com.example.editor:412");
        assertThat(applications.getFirst().name()).isEqualTo("Example Editor");
        assertThat(applications.getFirst().executable())
                .contains("/Applications/Example Editor.app/Contents/MacOS/Editor");
    }

    @Test
    void usesProcessIdentityWhenBundleIdentifierIsUnavailable() {
        var catalog = new MacOsRunningApplicationCatalog(
                () -> true,
                () -> List.of(new MacOsRunningApplication(
                        77, Optional.empty(), "Background Process", Optional.empty())));

        var application = catalog.listRunningApplications().getFirst();

        assertThat(application.id().value()).isEqualTo("process:77");
        assertThat(application.executable()).isEmpty();
    }

    @Test
    void rejectsNonMacOsWithoutCallingNativeSource() {
        var catalog = new MacOsRunningApplicationCatalog(
                () -> false,
                () -> { throw new AssertionError("native source must not be called"); });

        assertThatThrownBy(catalog::listRunningApplications)
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessageContaining("only on macOS");
    }
}
