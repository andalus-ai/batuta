package tech.kayys.batuta.desktop.macos.control;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import tech.kayys.batuta.desktop.api.control.ControlRole;
import tech.kayys.batuta.desktop.macos.diagnostics.AccessibilityPermissionReport;
import tech.kayys.batuta.desktop.macos.diagnostics.AccessibilityPermissionStatus;

class MacOsControlCatalogTest {
    @Test
    void mapsTreeSnapshotsAndOnlyLinksParentsAlreadySeen() {
        var catalog = catalog((pid, window, limits) -> List.of(
                snapshot("root", Optional.empty(), ControlRole.GROUP, "Root"),
                snapshot("save", Optional.of("root"), ControlRole.BUTTON, "Save"),
                snapshot("orphan", Optional.of("missing"), ControlRole.TEXT_FIELD, "Search")));

        var controls = catalog.listControls(412, 0, MacOsAccessibilityTreeLimits.DEFAULT);

        assertThat(controls).hasSize(3);
        assertThat(controls.get(0).parentId()).isEmpty();
        assertThat(controls.get(1).parentId()).hasValueSatisfying(parent ->
                assertThat(parent.value()).contains("node:root"));
        assertThat(controls.get(1).role()).isEqualTo(ControlRole.BUTTON);
        assertThat(controls.get(2).parentId()).isEmpty();
    }

    @Test
    void rejectsSourceThatExceedsConfiguredNodeLimit() {
        var catalog = catalog((pid, window, limits) -> List.of(
                snapshot("a", Optional.empty(), ControlRole.GROUP, "A"),
                snapshot("b", Optional.of("a"), ControlRole.BUTTON, "B")));

        assertThatThrownBy(() -> catalog.listControls(
                1, 0, new MacOsAccessibilityTreeLimits(2, 1)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("node limit");
    }

    @Test
    void defaultCatalogDefersNativeFrameworkLoadingOnNonMacOs() {
        assertThatThrownBy(() -> new MacOsControlCatalog().listControls(
                1, 0, MacOsAccessibilityTreeLimits.DEFAULT))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void rejectsDuplicateNativeIdentifiers() {
        var catalog = catalog((pid, window, limits) -> List.of(
                snapshot("same", Optional.empty(), ControlRole.GROUP, "A"),
                snapshot("same", Optional.empty(), ControlRole.BUTTON, "B")));

        assertThatThrownBy(() -> catalog.listControls(1, 0, MacOsAccessibilityTreeLimits.DEFAULT))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("duplicate");
    }

    @Test
    void validatesLimitsAndRejectsNonMacOsBeforeNativeSource() {
        assertThatThrownBy(() -> new MacOsAccessibilityTreeLimits(129, 10))
                .isInstanceOf(IllegalArgumentException.class);

        var catalog = new MacOsControlCatalog(
                () -> false, MacOsControlCatalogTest::granted,
                (pid, window, limits) -> { throw new AssertionError("source must not run"); });
        assertThatThrownBy(() -> catalog.listControls(1, 0, MacOsAccessibilityTreeLimits.DEFAULT))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    private static MacOsControlCatalog catalog(MacOsAccessibilityTreeSource source) {
        return new MacOsControlCatalog(() -> true, MacOsControlCatalogTest::granted, source);
    }

    private static MacOsControlSnapshot snapshot(
            String id, Optional<String> parent, ControlRole role, String name) {
        return new MacOsControlSnapshot(id, parent, role, name, Optional.empty(), true, true, false);
    }

    private static AccessibilityPermissionReport granted() {
        return new AccessibilityPermissionReport(
                AccessibilityPermissionStatus.GRANTED,
                Instant.parse("2026-01-01T00:00:00Z"), Optional.empty());
    }
}
