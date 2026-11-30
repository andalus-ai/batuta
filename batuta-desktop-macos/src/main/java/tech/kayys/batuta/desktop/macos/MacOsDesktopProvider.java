package tech.kayys.batuta.desktop.macos;

import java.util.Objects;
import java.util.Set;
import java.util.function.BooleanSupplier;
import tech.kayys.batuta.desktop.api.DesktopProvider;
import tech.kayys.batuta.desktop.api.capability.DesktopCapabilities;
import tech.kayys.batuta.desktop.api.capability.DesktopFeature;
import tech.kayys.batuta.desktop.api.session.DesktopSession;
import tech.kayys.batuta.desktop.api.session.DesktopSessionOptions;
import tech.kayys.batuta.desktop.macos.application.MacOsRunningApplicationCatalog;
import tech.kayys.batuta.desktop.macos.control.MacOsControlCatalog;
import tech.kayys.batuta.desktop.macos.window.MacOsWindowCatalog;

/** Provider entry point for permission-aware macOS desktop discovery and semantic controls. */
public final class MacOsDesktopProvider implements DesktopProvider {
    public static final String PROVIDER_ID = "macos";
    private static final DesktopCapabilities CAPABILITIES = new DesktopCapabilities(Set.of(
            DesktopFeature.APPLICATION_DISCOVERY,
            DesktopFeature.WINDOW_DISCOVERY,
            DesktopFeature.ACCESSIBILITY_TREE,
            DesktopFeature.SEMANTIC_CONTROL_ACTION,
            DesktopFeature.CONTROL_VALUE));

    private final BooleanSupplier macOs;
    private final MacOsRunningApplicationCatalog applications;
    private final MacOsWindowCatalog windows;
    private final MacOsControlCatalog controls;

    public MacOsDesktopProvider() {
        this(
                () -> System.getProperty("os.name", "").toLowerCase().contains("mac"),
                new MacOsRunningApplicationCatalog(),
                new MacOsWindowCatalog(),
                new MacOsControlCatalog());
    }

    MacOsDesktopProvider(
            BooleanSupplier macOs,
            MacOsRunningApplicationCatalog applications,
            MacOsWindowCatalog windows,
            MacOsControlCatalog controls) {
        this.macOs = Objects.requireNonNull(macOs, "macOs");
        this.applications = Objects.requireNonNull(applications, "applications");
        this.windows = Objects.requireNonNull(windows, "windows");
        this.controls = Objects.requireNonNull(controls, "controls");
    }

    static DesktopCapabilities declaredCapabilities() { return CAPABILITIES; }

    @Override public String id() { return PROVIDER_ID; }
    @Override public String displayName() { return "macOS Accessibility"; }
    @Override public DesktopCapabilities capabilities() { return CAPABILITIES; }

    @Override
    public DesktopSession openSession(DesktopSessionOptions options) {
        Objects.requireNonNull(options, "options");
        if (!macOs.getAsBoolean()) {
            throw new UnsupportedOperationException("The macOS desktop provider is available only on macOS.");
        }
        if (options.allowedApplicationIds().isEmpty()) {
            throw new IllegalArgumentException(
                    "At least one allowed application ID is required for a macOS desktop session.");
        }
        return new MacOsDesktopSession(options, applications, windows, controls);
    }
}
