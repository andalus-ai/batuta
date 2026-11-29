package tech.kayys.batuta.desktop.macos.application;

import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import tech.kayys.batuta.desktop.api.application.ApplicationDescriptor;
import tech.kayys.batuta.desktop.api.id.ApplicationId;

/**
 * Lists running macOS applications without inspecting their windows or UI trees.
 * Accessibility trust is required by later window/control discovery operations,
 * not by this NSWorkspace metadata query.
 */
public final class MacOsRunningApplicationCatalog {
    private final BooleanSupplier macOs;
    private final MacOsRunningApplicationSource source;

    public MacOsRunningApplicationCatalog() {
        this(() -> System.getProperty("os.name", "").toLowerCase().contains("mac"),
                new MacOsWorkspaceRunningApplicationSource());
    }

    MacOsRunningApplicationCatalog(BooleanSupplier macOs, MacOsRunningApplicationSource source) {
        this.macOs = Objects.requireNonNull(macOs, "macOs");
        this.source = Objects.requireNonNull(source, "source");
    }

    public List<ApplicationDescriptor> listRunningApplications() {
        if (!macOs.getAsBoolean()) {
            throw new UnsupportedOperationException("Running application discovery is available only on macOS.");
        }
        return source.listRunningApplications().stream()
                .map(MacOsRunningApplicationCatalog::toDescriptor)
                .toList();
    }

    private static ApplicationDescriptor toDescriptor(MacOsRunningApplication application) {
        String identity = application.bundleIdentifier()
                .filter(value -> !value.isBlank())
                .orElse("process");
        String id = identity + ":" + application.processIdentifier();
        return new ApplicationDescriptor(
                new ApplicationId(id),
                application.localizedName(),
                application.executablePath());
    }
}
