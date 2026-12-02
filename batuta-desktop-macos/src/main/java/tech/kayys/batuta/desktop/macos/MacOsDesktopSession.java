package tech.kayys.batuta.desktop.macos;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.IntStream;
import tech.kayys.batuta.desktop.api.application.ApplicationDescriptor;
import tech.kayys.batuta.desktop.api.application.DesktopApplication;
import tech.kayys.batuta.desktop.api.application.DesktopApplicationLauncher;
import tech.kayys.batuta.desktop.api.capability.DesktopCapabilities;
import tech.kayys.batuta.desktop.api.clipboard.DesktopClipboard;
import tech.kayys.batuta.desktop.api.control.ControlDescriptor;
import tech.kayys.batuta.desktop.api.control.DesktopControl;
import tech.kayys.batuta.desktop.api.evidence.DesktopEvidence;
import tech.kayys.batuta.desktop.api.id.ApplicationId;
import tech.kayys.batuta.desktop.api.id.ControlId;
import tech.kayys.batuta.desktop.api.input.KeyboardInput;
import tech.kayys.batuta.desktop.api.input.PointerInput;
import tech.kayys.batuta.desktop.api.observation.DesktopObservation;
import tech.kayys.batuta.desktop.api.session.DesktopSession;
import tech.kayys.batuta.desktop.api.session.DesktopSessionId;
import tech.kayys.batuta.desktop.api.session.DesktopSessionOptions;
import tech.kayys.batuta.desktop.api.window.DesktopWindow;
import tech.kayys.batuta.desktop.api.window.WindowDescriptor;
import tech.kayys.batuta.desktop.macos.application.MacOsRunningApplicationCatalog;
import tech.kayys.batuta.desktop.macos.control.MacOsAccessibilityTreeLimits;
import tech.kayys.batuta.desktop.macos.control.MacOsControlCatalog;
import tech.kayys.batuta.desktop.macos.window.MacOsWindowCatalog;

/** Session adapter applying an explicit application allowlist to macOS discovery. */
final class MacOsDesktopSession implements DesktopSession {
    private final DesktopSessionId id = DesktopSessionId.newId();
    private final DesktopSessionOptions options;
    private final MacOsRunningApplicationCatalog applications;
    private final MacOsWindowCatalog windows;
    private final MacOsControlCatalog controls;
    private final AtomicBoolean closed = new AtomicBoolean();

    MacOsDesktopSession(
            DesktopSessionOptions options,
            MacOsRunningApplicationCatalog applications,
            MacOsWindowCatalog windows,
            MacOsControlCatalog controls) {
        this.options = Objects.requireNonNull(options, "options");
        this.applications = Objects.requireNonNull(applications, "applications");
        this.windows = Objects.requireNonNull(windows, "windows");
        this.controls = Objects.requireNonNull(controls, "controls");
    }

    @Override public DesktopSessionId id() { ensureOpen(); return id; }
    @Override public DesktopCapabilities capabilities() {
        ensureOpen();
        return MacOsDesktopProvider.declaredCapabilities();
    }

    @Override
    public List<DesktopApplication> applications() {
        ensureOpen();
        return applications.listRunningApplications().stream()
                .filter(app -> isAllowedApplication(app.id(), options.allowedApplicationIds()))
                .map(this::application)
                .map(DesktopApplication.class::cast)
                .toList();
    }

    @Override
    public List<DesktopWindow> windows() {
        ensureOpen();
        return applications().stream().flatMap(app -> app.windows().stream()).toList();
    }

    @Override
    public DesktopObservation observe() {
        ensureOpen();
        List<WindowDescriptor> descriptors = windows().stream().map(DesktopWindow::descriptor).toList();
        return new DesktopObservation(Instant.now(), descriptors, Optional.empty());
    }

    @Override public Optional<DesktopApplicationLauncher> applicationLauncher() {
        ensureOpen();
        return Optional.empty();
    }
    @Override public Optional<DesktopClipboard> clipboard() { ensureOpen(); return Optional.empty(); }
    @Override public Optional<PointerInput> pointerInput() { ensureOpen(); return Optional.empty(); }
    @Override public Optional<KeyboardInput> keyboardInput() { ensureOpen(); return Optional.empty(); }

    private DesktopApplication application(ApplicationDescriptor descriptor) {
        int pid = processIdentifier(descriptor.id());
        return new DesktopApplication() {
            @Override public ApplicationDescriptor descriptor() { ensureOpen(); return descriptor; }

            @Override
            public List<DesktopWindow> windows() {
                ensureOpen();
                int verifiedPid = currentProcessIdentifier(descriptor);
                List<WindowDescriptor> found = MacOsDesktopSession.this.windows.listWindows(verifiedPid);
                return IntStream.range(0, found.size())
                        .mapToObj(index -> window(descriptor, verifiedPid, found.get(index)))
                        .map(DesktopWindow.class::cast)
                        .toList();
            }

            @Override public void activate() {
                ensureOpen();
                throw new UnsupportedOperationException("Application activation is not advertised by this provider.");
            }
        };
    }

    private DesktopWindow window(ApplicationDescriptor application, int pid, WindowDescriptor descriptor) {
        return new DesktopWindow() {
            @Override public WindowDescriptor descriptor() { ensureOpen(); return descriptor; }

            @Override
            public List<ControlDescriptor> controls() {
                ensureOpen();
                int verifiedPid = currentProcessIdentifier(application);
                int currentIndex = resolveWindowIndex(verifiedPid, descriptor);
                return MacOsDesktopSession.this.controls.listControls(
                        verifiedPid, currentIndex, windowAccessibilityIdentifier(verifiedPid, descriptor),
                        MacOsAccessibilityTreeLimits.DEFAULT);
            }

            @Override
            public Optional<DesktopControl> control(ControlId controlId) {
                ensureOpen();
                Objects.requireNonNull(controlId, "controlId");
                return controls().stream()
                        .filter(candidate -> candidate.id().equals(controlId))
                        .findFirst()
                        .map(candidate -> MacOsDesktopSession.this.controls.control(
                                pid, () -> {
                                    int verifiedPid = currentProcessIdentifier(application);
                                    if (verifiedPid != pid) {
                                        throw new IllegalStateException("The application process changed; rediscover before acting.");
                                    }
                                    return resolveWindowIndex(verifiedPid, descriptor);
                                }, windowAccessibilityIdentifier(pid, descriptor), candidate));
            }

            @Override public Optional<DesktopEvidence> screenshot() { ensureOpen(); return Optional.empty(); }

            @Override public void activate() {
                ensureOpen();
                throw new UnsupportedOperationException("Window activation is not advertised by this provider.");
            }
        };
    }

    private static String windowAccessibilityIdentifier(int processIdentifier, WindowDescriptor descriptor) {
        String prefix = processIdentifier + ":";
        String value = descriptor.id().value();
        if (!value.startsWith(prefix)) {
            throw new IllegalArgumentException("Window descriptor does not belong to the selected application.");
        }
        String identifier = value.substring(prefix.length());
        if (identifier.isBlank() || identifier.chars().allMatch(Character::isDigit)) {
            throw new IllegalStateException(
                    "The window has no unique application-provided AXIdentifier and cannot be acted on safely.");
        }
        return identifier;
    }

    private int currentProcessIdentifier(ApplicationDescriptor descriptor) {
        ensureOpen();
        return applications.resolveProcessIdentifier(descriptor);
    }

    private int resolveWindowIndex(int pid, WindowDescriptor descriptor) {
        ensureOpen();
        return windows.resolveWindowIndex(pid, descriptor);
    }

    static boolean isAllowedApplication(ApplicationId id, java.util.Set<String> allowlist) {
        String value = id.value();
        if (allowlist.contains(value)) return true;
        int separator = value.lastIndexOf(':');
        if (separator <= 0) return false;
        String bundleIdentifier = value.substring(0, separator);
        return !bundleIdentifier.equals("process") && allowlist.contains(bundleIdentifier);
    }

    private static int processIdentifier(ApplicationId id) {
        int separator = id.value().lastIndexOf(':');
        if (separator < 0 || separator == id.value().length() - 1) {
            throw new IllegalStateException("Application identifier does not contain a process identifier.");
        }
        try {
            return Integer.parseInt(id.value().substring(separator + 1));
        } catch (NumberFormatException invalid) {
            throw new IllegalStateException("Application identifier contains an invalid process identifier.", invalid);
        }
    }

    private void ensureOpen() {
        if (closed.get()) throw new IllegalStateException("desktop session is closed");
    }

    @Override public void close() { closed.set(true); }
}
