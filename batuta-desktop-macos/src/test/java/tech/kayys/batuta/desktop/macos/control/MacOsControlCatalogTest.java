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
import tech.kayys.batuta.desktop.macos.window.MacOsAccessibilityAccessException;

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

    @Test
    void semanticControlDelegatesFocusInvokeAndTextToProviderSource() {
        var calls = new java.util.ArrayList<String>();
        MacOsControlActionSource actions = new MacOsControlActionSource() {
            public void focus(int pid, int window, String windowAxIdentifier, String id, String axIdentifier) { calls.add("focus:" + pid + ":" + window + ":" + id + ":" + axIdentifier); }
            public void invoke(int pid, int window, String windowAxIdentifier, String id, String axIdentifier) { calls.add("invoke:" + pid + ":" + window + ":" + id + ":" + axIdentifier); }
            public void setValue(int pid, int window, String windowAxIdentifier, String id, String axIdentifier, String value) {
                calls.add("value:" + pid + ":" + window + ":" + id + ":" + axIdentifier + ":" + value);
            }
        };
        var catalog = new MacOsControlCatalog(
                () -> true, MacOsControlCatalogTest::granted,
                (pid, window, limits) -> List.of(snapshot("0.2", Optional.empty(),
                        ControlRole.TEXT_FIELD, "Search")),
                () -> actions);
        var descriptor = catalog.listControls(73, 1, MacOsAccessibilityTreeLimits.DEFAULT).getFirst();
        var control = catalog.control(73, () -> 1, "window-ax", descriptor);

        control.focus();
        control.invoke();
        control.setValue("batuta");

        assertThat(calls).containsExactly(
                "focus:73:1:0.2:ax:0.2", "invoke:73:1:0.2:ax:0.2", "value:73:1:0.2:ax:0.2:batuta");
    }

    @Test
    void stableWindowIdentifierIsUsedForListingAndEverySemanticRevalidationRead() {
        var windowIdentifiers = new java.util.ArrayList<String>();
        MacOsAccessibilityTreeSource source = new MacOsAccessibilityTreeSource() {
            @Override
            public List<MacOsControlSnapshot> readTree(
                    int pid, int window, MacOsAccessibilityTreeLimits limits) {
                throw new AssertionError("stable session reads must not fall back to window indexes");
            }

            @Override
            public List<MacOsControlSnapshot> readTree(
                    int pid, int window, String expectedWindowIdentifier, MacOsAccessibilityTreeLimits limits) {
                windowIdentifiers.add(expectedWindowIdentifier);
                return List.of(snapshot("0", Optional.empty(), ControlRole.BUTTON, "Save"));
            }
        };
        var catalog = new MacOsControlCatalog(
                () -> true, MacOsControlCatalogTest::granted, source,
                () -> new MacOsControlActionSource() {
                    public void focus(int pid, int window, String windowAx, String id, String ax) { }
                    public void invoke(int pid, int window, String windowAx, String id, String ax) { }
                    public void setValue(int pid, int window, String windowAx, String id, String ax, String value) { }
                });

        var descriptor = catalog.listControls(
                73, 1, "stable-window", MacOsAccessibilityTreeLimits.DEFAULT).getFirst();
        catalog.control(73, () -> 1, "stable-window", descriptor).invoke();

        assertThat(windowIdentifiers).containsExactly("stable-window", "stable-window", "stable-window");
    }

    @Test
    void semanticControlRejectsForeignSnapshotIdentifiers() {
        var catalog = catalog((pid, window, limits) -> List.of());
        var foreign = new tech.kayys.batuta.desktop.api.control.ControlDescriptor(
                new tech.kayys.batuta.desktop.api.id.ControlId("pid:99:window:0:node:0"),
                Optional.empty(), ControlRole.BUTTON, "Save", Optional.empty(),
                Optional.empty(), true, true, false);

        assertThatThrownBy(() -> catalog.control(73, 0, foreign))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("does not belong");
    }

    @Test
    void semanticControlRechecksAccessibilityPermissionBeforeEveryAction() {
        var status = new java.util.concurrent.atomic.AtomicReference<>(AccessibilityPermissionStatus.GRANTED);
        var catalog = new MacOsControlCatalog(
                () -> true,
                () -> new AccessibilityPermissionReport(status.get(), Instant.parse("2026-01-01T00:00:00Z"),
                        Optional.empty()),
                (pid, window, limits) -> List.of(snapshot("0", Optional.empty(), ControlRole.BUTTON, "Save")),
                () -> new MacOsControlActionSource() {
                    public void focus(int pid, int window, String windowAxIdentifier, String id, String axIdentifier) { }
                    public void invoke(int pid, int window, String windowAxIdentifier, String id, String axIdentifier) { }
                    public void setValue(int pid, int window, String windowAxIdentifier, String id, String axIdentifier, String value) { }
                });
        var descriptor = catalog.listControls(73, 0, MacOsAccessibilityTreeLimits.DEFAULT).getFirst();
        var control = catalog.control(73, 0, descriptor);
        status.set(AccessibilityPermissionStatus.DENIED);

        assertThatThrownBy(control::invoke)
                .isInstanceOf(MacOsAccessibilityAccessException.class);
    }

    @Test
    void disabledControlsCannotBeActedOn() {
        var catalog = new MacOsControlCatalog(
                () -> true, MacOsControlCatalogTest::granted,
                (pid, window, limits) -> List.of(new MacOsControlSnapshot(
                        "0", Optional.of("ax:disabled"), Optional.empty(), ControlRole.BUTTON, "Disabled", Optional.empty(),
                        false, true, false)),
                () -> { throw new AssertionError("action source must not be created"); });
        var descriptor = catalog.listControls(73, 0, MacOsAccessibilityTreeLimits.DEFAULT).getFirst();
        var control = catalog.control(73, 0, descriptor);

        assertThatThrownBy(control::invoke)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("disabled");
    }

    @Test
    void invisibleControlsCannotBeActedOn() {
        var catalog = new MacOsControlCatalog(
                () -> true, MacOsControlCatalogTest::granted,
                (pid, window, limits) -> List.of(new MacOsControlSnapshot(
                        "0", Optional.of("ax:hidden"), Optional.empty(), ControlRole.BUTTON, "Hidden", Optional.empty(),
                        true, false, false)),
                () -> { throw new AssertionError("action source must not be created"); });
        var descriptor = catalog.listControls(73, 0, MacOsAccessibilityTreeLimits.DEFAULT).getFirst();
        var control = catalog.control(73, 0, descriptor);

        assertThatThrownBy(control::invoke)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not visible");
    }


    @Test
    void semanticControlUsesFreshWindowIndexForEachAction() {
        var currentWindow = new java.util.concurrent.atomic.AtomicInteger(1);
        var calls = new java.util.ArrayList<Integer>();
        var catalog = new MacOsControlCatalog(
                () -> true, MacOsControlCatalogTest::granted,
                (pid, window, limits) -> List.of(snapshot("0", Optional.empty(), ControlRole.BUTTON, "Save")),
                () -> new MacOsControlActionSource() {
                    public void focus(int pid, int window, String windowAxIdentifier, String id, String axIdentifier) { calls.add(window); }
                    public void invoke(int pid, int window, String windowAxIdentifier, String id, String axIdentifier) { calls.add(window); }
                    public void setValue(int pid, int window, String windowAxIdentifier, String id, String axIdentifier, String value) { calls.add(window); }
                });
        var descriptor = catalog.listControls(73, 1, MacOsAccessibilityTreeLimits.DEFAULT).getFirst();
        var control = catalog.control(73, currentWindow::get, "window-ax", descriptor);
        currentWindow.set(4);

        control.invoke();

        assertThat(calls).containsExactly(4);
    }


    @Test
    void semanticControlRejectsAReusedPathWhoseAccessibleIdentityChanged() {
        var current = new java.util.concurrent.atomic.AtomicReference<>(List.of(
                snapshot("0", Optional.empty(), ControlRole.BUTTON, "Save")));
        var catalog = new MacOsControlCatalog(
                () -> true, MacOsControlCatalogTest::granted,
                (pid, window, limits) -> current.get(),
                () -> { throw new AssertionError("action source must not be created"); });
        var descriptor = catalog.listControls(73, 0, MacOsAccessibilityTreeLimits.DEFAULT).getFirst();
        var control = catalog.control(73, 0, descriptor);
        current.set(List.of(snapshot("0", Optional.empty(), ControlRole.BUTTON, "Cancel")));

        assertThatThrownBy(control::invoke)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("changed identity");
    }

    @Test
    void semanticControlRejectsChangedAxIdentifierEvenWhenPathRoleAndNameRemain() {
        var current = new java.util.concurrent.atomic.AtomicReference<>(List.of(
                snapshot("0", Optional.empty(), ControlRole.BUTTON, "Save")));
        var catalog = new MacOsControlCatalog(
                () -> true, MacOsControlCatalogTest::granted,
                (pid, window, limits) -> current.get(),
                () -> { throw new AssertionError("action source must not be created"); });
        var descriptor = catalog.listControls(73, 0, MacOsAccessibilityTreeLimits.DEFAULT).getFirst();
        var control = catalog.control(73, 0, descriptor);
        current.set(List.of(new MacOsControlSnapshot(
                "0", Optional.of("ax:replacement"), Optional.empty(), ControlRole.BUTTON, "Save",
                Optional.empty(), true, true, false)));

        assertThatThrownBy(control::invoke)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("identifier changed");
    }

    @Test
    void uniqueAxIdentifiersDisambiguateControlsWithSameRoleAndName() {
        var calls = new java.util.ArrayList<String>();
        var catalog = new MacOsControlCatalog(
                () -> true, MacOsControlCatalogTest::granted,
                (pid, window, limits) -> List.of(
                        snapshot("0", Optional.empty(), ControlRole.BUTTON, "Save"),
                        snapshot("1", Optional.empty(), ControlRole.BUTTON, "Save")),
                () -> new MacOsControlActionSource() {
                    public void focus(int pid, int window, String windowAxIdentifier, String id, String axIdentifier) { }
                    public void invoke(int pid, int window, String windowAxIdentifier, String id, String axIdentifier) { calls.add(axIdentifier); }
                    public void setValue(int pid, int window, String windowAxIdentifier, String id, String axIdentifier, String value) { }
                });
        var descriptor = catalog.listControls(73, 0, MacOsAccessibilityTreeLimits.DEFAULT).getFirst();
        catalog.control(73, () -> 0, "window-ax", descriptor).invoke();

        assertThat(calls).containsExactly("ax:0");
    }

    @Test
    void controlsWithoutApplicationAxIdentifierCannotBeActedOn() {
        var catalog = new MacOsControlCatalog(
                () -> true, MacOsControlCatalogTest::granted,
                (pid, window, limits) -> List.of(new MacOsControlSnapshot(
                        "0", Optional.empty(), Optional.empty(), ControlRole.BUTTON, "Save",
                        Optional.empty(), true, true, false)),
                () -> { throw new AssertionError("action source must not be created"); });
        var descriptor = catalog.listControls(73, 0, MacOsAccessibilityTreeLimits.DEFAULT).getFirst();

        assertThatThrownBy(() -> catalog.control(73, 0, descriptor))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no application-provided AXIdentifier");
    }

    @Test
    void duplicateApplicationAxIdentifiersCannotBeActedOn() {
        var catalog = new MacOsControlCatalog(
                () -> true, MacOsControlCatalogTest::granted,
                (pid, window, limits) -> List.of(
                        new MacOsControlSnapshot("0", Optional.of("duplicate"), Optional.empty(),
                                ControlRole.BUTTON, "Save", Optional.empty(), true, true, false),
                        new MacOsControlSnapshot("1", Optional.of("duplicate"), Optional.empty(),
                                ControlRole.BUTTON, "Save", Optional.empty(), true, true, false)),
                () -> { throw new AssertionError("action source must not be created"); });
        var descriptor = catalog.listControls(73, 0, MacOsAccessibilityTreeLimits.DEFAULT).getFirst();

        assertThatThrownBy(() -> catalog.control(73, 0, descriptor))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("missing or ambiguous");
    }
    private static MacOsControlCatalog catalog(MacOsAccessibilityTreeSource source) {
        return new MacOsControlCatalog(() -> true, MacOsControlCatalogTest::granted, source);
    }

    private static MacOsControlSnapshot snapshot(
            String id, Optional<String> parent, ControlRole role, String name) {
        return new MacOsControlSnapshot(id, Optional.of("ax:" + id), parent, role, name, Optional.empty(), true, true, false);
    }

    private static AccessibilityPermissionReport granted() {
        return new AccessibilityPermissionReport(
                AccessibilityPermissionStatus.GRANTED,
                Instant.parse("2026-01-01T00:00:00Z"), Optional.empty());
    }
}
