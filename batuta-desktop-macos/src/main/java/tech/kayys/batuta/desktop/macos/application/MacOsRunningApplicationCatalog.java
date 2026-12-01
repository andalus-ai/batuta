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

    /**
     * Revalidates a previously discovered application instance before using its PID.
     * A PID alone is not durable because the operating system may reuse it.
     */
    public MacOsRunningApplication resolveRunningApplication(ApplicationDescriptor descriptor) {
        Objects.requireNonNull(descriptor, "descriptor");
        String value = descriptor.id().value();
        int separator = value.lastIndexOf(':');
        if (separator <= 0 || separator == value.length() - 1) {
            throw new IllegalStateException("Application identifier is not a valid instance identifier.");
        }
        final int pid;
        try {
            pid = Integer.parseInt(value.substring(separator + 1));
        } catch (NumberFormatException invalid) {
            throw new IllegalStateException("Application identifier contains an invalid process identifier.", invalid);
        }
        if (pid <= 0) throw new IllegalStateException("Application process identifier must be positive.");

        String expectedIdentity = value.substring(0, separator);
        List<MacOsRunningApplication> matches = source.listRunningApplications().stream()
                .filter(application -> application.processIdentifier() == pid)
                .toList();
        if (matches.size() != 1) {
            throw new IllegalStateException("The application instance is no longer uniquely running; rediscover it.");
        }
        MacOsRunningApplication current = matches.getFirst();
        String currentIdentity = current.bundleIdentifier()
                .filter(identity -> !identity.isBlank())
                .orElse("process");
        if (!expectedIdentity.equals(currentIdentity)) {
            throw new IllegalStateException("The process identifier now belongs to a different application instance.");
        }
        if (descriptor.executable().isPresent()
                && !descriptor.executable().equals(current.executablePath())) {
            throw new IllegalStateException("The application executable identity changed; rediscover it before acting.");
        }
        return current;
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
