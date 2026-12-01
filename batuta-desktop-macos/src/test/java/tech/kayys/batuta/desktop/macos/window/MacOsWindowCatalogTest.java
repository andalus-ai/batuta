package tech.kayys.batuta.desktop.macos.window;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import tech.kayys.batuta.desktop.api.geometry.ScreenRectangle;
import tech.kayys.batuta.desktop.macos.diagnostics.AccessibilityPermissionReport;
import tech.kayys.batuta.desktop.macos.diagnostics.AccessibilityPermissionStatus;

class MacOsWindowCatalogTest {
    @Test
    void mapsWindowSnapshotsToProviderNeutralDescriptors() {
        var catalog = new MacOsWindowCatalog(
                () -> true,
                () -> granted(),
                pid -> List.of(
                        new MacOsWindowSnapshot("Editor", true, false, Optional.of("window-12"),
                                Optional.of(new ScreenRectangle(10, 20, 800, 600))),
                        new MacOsWindowSnapshot("Inspector", false, true, Optional.empty(), Optional.empty())));

        var windows = catalog.listWindows(412);

        assertThat(windows).hasSize(2);
        assertThat(windows.get(0).id().value()).isEqualTo("412:window-12");
        assertThat(windows.get(0).title()).isEqualTo("Editor");
        assertThat(windows.get(0).focused()).isTrue();
        assertThat(windows.get(0).minimized()).isFalse();
        assertThat(windows.get(0).bounds()).contains(new ScreenRectangle(10, 20, 800, 600));
        assertThat(windows.get(1).id().value()).isEqualTo("412:1");
        assertThat(windows.get(1).minimized()).isTrue();
        assertThat(windows.get(1).bounds()).isEmpty();
    }

    @Test
    void fallsBackToSnapshotPositionsWhenNativeIdentifiersAreDuplicated() {
        var catalog = new MacOsWindowCatalog(
                () -> true,
                () -> granted(),
                pid -> List.of(
                        new MacOsWindowSnapshot("One", false, false, Optional.of("duplicate"),
                                Optional.of(new ScreenRectangle(0, 0, 400, 300))),
                        new MacOsWindowSnapshot("Two", false, false, Optional.of("duplicate"),
                                Optional.of(new ScreenRectangle(500, 0, 400, 300)))));

        var windows = catalog.listWindows(412);

        assertThat(windows).extracting(window -> window.id().value())
                .containsExactly("412:0", "412:1");
    }

    @Test
    void refusesToQueryWindowsWhenAccessibilityIsDenied() {
        var catalog = new MacOsWindowCatalog(
                () -> true,
                () -> new AccessibilityPermissionReport(
                        AccessibilityPermissionStatus.DENIED,
                        Instant.parse("2026-01-01T00:00:00Z"),
                        Optional.of("Review Privacy & Security > Accessibility.")),
                pid -> { throw new AssertionError("AX source must not be called"); });

        assertThatThrownBy(() -> catalog.listWindows(412))
                .isInstanceOf(MacOsAccessibilityAccessException.class)
                .hasMessageContaining("Accessibility")
                .satisfies(error -> assertThat(((MacOsAccessibilityAccessException) error).status())
                        .isEqualTo(AccessibilityPermissionStatus.DENIED));
    }

    @Test
    void defaultCatalogDefersNativeFrameworkLoadingOnNonMacOs() {
        if (!System.getProperty("os.name", "").toLowerCase().contains("mac")) {
            assertThatThrownBy(() -> new MacOsWindowCatalog().listWindows(412))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Test
    void rejectsInvalidPidBeforeNativeAccess() {
        var catalog = new MacOsWindowCatalog(
                () -> true,
                () -> { throw new AssertionError("permission check must not run"); },
                pid -> { throw new AssertionError("AX source must not run"); });

        assertThatThrownBy(() -> catalog.listWindows(0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNonMacOsWithoutCheckingPermissionsOrCallingNativeSource() {
        var catalog = new MacOsWindowCatalog(
                () -> false,
                () -> { throw new AssertionError("permission check must not run"); },
                pid -> { throw new AssertionError("AX source must not run"); });

        assertThatThrownBy(() -> catalog.listWindows(412))
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessageContaining("only on macOS");
    }


    @Test
    void resolvesWindowAgainAfterTheApplicationReordersItsWindows() {
        var current = new java.util.concurrent.atomic.AtomicReference<>(List.of(
                new MacOsWindowSnapshot("Editor", false, false, Optional.of("editor"), Optional.empty()),
                new MacOsWindowSnapshot("Inspector", false, false, Optional.of("inspector"), Optional.empty())));
        var catalog = new MacOsWindowCatalog(() -> true, MacOsWindowCatalogTest::granted, pid -> current.get());
        var original = catalog.listWindows(412).get(0);

        current.set(List.of(
                new MacOsWindowSnapshot("Inspector", false, false, Optional.of("inspector"), Optional.empty()),
                new MacOsWindowSnapshot("Editor", false, false, Optional.of("editor"), Optional.empty())));

        assertThat(catalog.resolveWindowIndex(412, original)).isEqualTo(1);
    }

    @Test
    void returnsIndexAndGeometryFromTheSameFreshWindowSnapshot() {
        var current = new java.util.concurrent.atomic.AtomicReference<>(List.of(
                new MacOsWindowSnapshot("Editor", false, false, Optional.of("editor"),
                        Optional.of(new ScreenRectangle(20, 30, 800, 600)))));
        var catalog = new MacOsWindowCatalog(() -> true, MacOsWindowCatalogTest::granted, pid -> current.get());
        var original = catalog.listWindows(412).getFirst();

        current.set(List.of(
                new MacOsWindowSnapshot("Editor", true, false, Optional.of("editor"),
                        Optional.of(new ScreenRectangle(120, 130, 1000, 700)))));

        MacOsResolvedWindow resolved = catalog.resolveWindow(412, original);

        assertThat(resolved.index()).isZero();
        assertThat(resolved.snapshot().bounds())
                .contains(new ScreenRectangle(120, 130, 1000, 700));
        assertThat(resolved.snapshot().focused()).isTrue();
        assertThat(resolved.snapshot().minimized()).isFalse();
    }

    @Test
    void returnsCurrentMinimizedStateInsteadOfReusingTheDiscoveryDescriptor() {
        var current = new java.util.concurrent.atomic.AtomicReference<>(List.of(
                new MacOsWindowSnapshot("Editor", false, false, Optional.of("editor"),
                        Optional.of(new ScreenRectangle(20, 30, 800, 600)))));
        var catalog = new MacOsWindowCatalog(() -> true, MacOsWindowCatalogTest::granted, pid -> current.get());
        var original = catalog.listWindows(412).getFirst();

        current.set(List.of(
                new MacOsWindowSnapshot("Editor", false, true, Optional.of("editor"),
                        Optional.of(new ScreenRectangle(20, 30, 800, 600)))));

        MacOsResolvedWindow resolved = catalog.resolveWindow(412, original);

        assertThat(resolved.snapshot().minimized()).isTrue();
    }

    @Test
    void refusesToResolveWindowsWithoutUniqueNativeIdentifiers() {
        var current = new java.util.concurrent.atomic.AtomicReference<>(List.of(
                new MacOsWindowSnapshot("Editor", false, false, Optional.empty(), Optional.empty())));
        var catalog = new MacOsWindowCatalog(() -> true, MacOsWindowCatalogTest::granted, pid -> current.get());
        var original = catalog.listWindows(412).getFirst();

        assertThatThrownBy(() -> catalog.resolveWindowIndex(412, original))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("unique Accessibility identifier");

        current.set(List.of(
                new MacOsWindowSnapshot("Editor", false, false, Optional.of("duplicate"), Optional.empty()),
                new MacOsWindowSnapshot("Inspector", false, false, Optional.of("duplicate"), Optional.empty())));
        assertThatThrownBy(() -> catalog.resolveWindowIndex(412, original))
                .isInstanceOf(IllegalStateException.class);
    }

    private static AccessibilityPermissionReport granted() {
        return new AccessibilityPermissionReport(
                AccessibilityPermissionStatus.GRANTED,
                Instant.parse("2026-01-01T00:00:00Z"),
                Optional.empty());
    }
}
