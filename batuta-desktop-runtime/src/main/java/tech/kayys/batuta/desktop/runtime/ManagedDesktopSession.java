package tech.kayys.batuta.desktop.runtime;

import tech.kayys.batuta.desktop.api.application.DesktopApplication;
import tech.kayys.batuta.desktop.api.application.DesktopApplicationLauncher;
import tech.kayys.batuta.desktop.api.clipboard.DesktopClipboard;
import tech.kayys.batuta.desktop.api.capability.DesktopCapabilities;
import tech.kayys.batuta.desktop.api.input.KeyboardInput;
import tech.kayys.batuta.desktop.api.input.PointerInput;
import tech.kayys.batuta.desktop.api.observation.DesktopObservation;
import tech.kayys.batuta.desktop.api.session.DesktopSession;
import tech.kayys.batuta.desktop.api.session.DesktopSessionId;
import tech.kayys.batuta.desktop.api.window.DesktopWindow;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

/** Runtime-owned session wrapper enforcing close semantics. */
final class ManagedDesktopSession implements DesktopSession {
    private final DesktopSession delegate;
    private final Runnable onClose;
    private final AtomicBoolean closed = new AtomicBoolean();

    ManagedDesktopSession(DesktopSession delegate, Runnable onClose) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
        this.onClose = Objects.requireNonNull(onClose, "onClose");
    }

    DesktopSession delegate() { return delegate; }

    private void ensureOpen() {
        if (closed.get()) throw new IllegalStateException("desktop session is closed");
    }

    @Override public DesktopSessionId id() { ensureOpen(); return delegate.id(); }
    @Override public DesktopCapabilities capabilities() { ensureOpen(); return delegate.capabilities(); }
    @Override public List<DesktopApplication> applications() { ensureOpen(); return List.copyOf(delegate.applications()); }
    @Override public List<DesktopWindow> windows() { ensureOpen(); return List.copyOf(delegate.windows()); }
    @Override public DesktopObservation observe() { ensureOpen(); return delegate.observe(); }
    @Override public Optional<DesktopApplicationLauncher> applicationLauncher() { ensureOpen(); return delegate.applicationLauncher(); }
    @Override public Optional<DesktopClipboard> clipboard() { ensureOpen(); return delegate.clipboard(); }
    @Override public Optional<PointerInput> pointerInput() { ensureOpen(); return delegate.pointerInput(); }
    @Override public Optional<KeyboardInput> keyboardInput() { ensureOpen(); return delegate.keyboardInput(); }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) return;
        try {
            delegate.close();
        } finally {
            onClose.run();
        }
    }
}