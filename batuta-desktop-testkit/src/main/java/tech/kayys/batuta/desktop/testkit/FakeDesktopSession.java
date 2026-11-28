package tech.kayys.batuta.desktop.testkit;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import tech.kayys.batuta.desktop.api.application.DesktopApplication;
import tech.kayys.batuta.desktop.api.application.DesktopApplicationLauncher;
import tech.kayys.batuta.desktop.api.capability.DesktopCapabilities;
import tech.kayys.batuta.desktop.api.clipboard.DesktopClipboard;
import tech.kayys.batuta.desktop.api.input.KeyboardInput;
import tech.kayys.batuta.desktop.api.input.PointerInput;
import tech.kayys.batuta.desktop.api.observation.DesktopObservation;
import tech.kayys.batuta.desktop.api.session.DesktopSession;
import tech.kayys.batuta.desktop.api.session.DesktopSessionId;
import tech.kayys.batuta.desktop.api.window.DesktopWindow;

/** Minimal deterministic session fixture for provider and runtime tests. */
public final class FakeDesktopSession implements DesktopSession {
    private final DesktopSessionId id;
    private final DesktopCapabilities capabilities;
    private final Runnable closeAction;
    private final AtomicBoolean closed = new AtomicBoolean();

    public FakeDesktopSession(DesktopCapabilities capabilities) {
        this(DesktopSessionId.newId(), capabilities, () -> { });
    }

    public FakeDesktopSession(DesktopCapabilities capabilities, Runnable closeAction) {
        this(DesktopSessionId.newId(), capabilities, closeAction);
    }

    public FakeDesktopSession(DesktopSessionId id, DesktopCapabilities capabilities, Runnable closeAction) {
        this.id = Objects.requireNonNull(id, "id");
        this.capabilities = Objects.requireNonNull(capabilities, "capabilities");
        this.closeAction = Objects.requireNonNull(closeAction, "closeAction");
    }

    @Override public DesktopSessionId id() { ensureOpen(); return id; }
    @Override public DesktopCapabilities capabilities() { ensureOpen(); return capabilities; }
    @Override public List<DesktopApplication> applications() { ensureOpen(); return List.of(); }
    @Override public List<DesktopWindow> windows() { ensureOpen(); return List.of(); }
    @Override public DesktopObservation observe() {
        ensureOpen();
        return new DesktopObservation(Instant.EPOCH, List.of(), Optional.empty());
    }
    @Override public Optional<DesktopApplicationLauncher> applicationLauncher() { ensureOpen(); return Optional.empty(); }
    @Override public Optional<DesktopClipboard> clipboard() { ensureOpen(); return Optional.empty(); }
    @Override public Optional<PointerInput> pointerInput() { ensureOpen(); return Optional.empty(); }
    @Override public Optional<KeyboardInput> keyboardInput() { ensureOpen(); return Optional.empty(); }

    public boolean isClosed() { return closed.get(); }

    private void ensureOpen() {
        if (closed.get()) throw new IllegalStateException("fake desktop session is closed");
    }

    @Override public void close() {
        if (closed.compareAndSet(false, true)) closeAction.run();
    }
}
