package tech.kayys.batuta.desktop.runtime;

import tech.kayys.batuta.desktop.api.DesktopProvider;
import tech.kayys.batuta.desktop.api.session.DesktopSession;
import tech.kayys.batuta.desktop.api.session.DesktopSessionOptions;
import java.util.Collection;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Coordinates desktop provider selection and owns sessions opened through it.
 * It contains no platform-specific interaction code.
 */
public final class DesktopRuntime implements AutoCloseable {
    private final DesktopProviderRegistry registry;
    private final Set<ManagedDesktopSession> sessions = ConcurrentHashMap.newKeySet();
    private final AtomicBoolean closed = new AtomicBoolean();

    public DesktopRuntime(Collection<? extends DesktopProvider> providers) {
        this(new DesktopProviderRegistry(providers));
    }

    public DesktopRuntime(DesktopProviderRegistry registry) {
        this.registry = Objects.requireNonNull(registry, "registry");
    }

    public DesktopProviderRegistry providers() {
        ensureOpen();
        return registry;
    }

    public DesktopSession openSession(String providerId, DesktopSessionOptions options) {
        ensureOpen();
        Objects.requireNonNull(options, "options");
        DesktopProvider provider = registry.find(providerId)
                .orElseThrow(() -> new DesktopProviderNotFoundException(providerId));
        DesktopSession delegate = Objects.requireNonNull(provider.openSession(options),
                "desktop provider returned a null session");
        if (!provider.capabilities().features().containsAll(delegate.capabilities().features())) {
            try {
                delegate.close();
            } finally {
                throw new IllegalStateException("Session advertises capabilities not declared by provider: " + providerId);
            }
        }
        ManagedDesktopSession managed = new ManagedDesktopSession(delegate, () -> sessions.removeIf(s -> s == null || s.delegate() == delegate));
        if (closed.get()) {
            managed.close();
            throw new IllegalStateException("desktop runtime is closed");
        }
        sessions.add(managed);
        if (closed.get() && sessions.remove(managed)) {
            managed.close();
            throw new IllegalStateException("desktop runtime is closed");
        }
        return managed;
    }

    private void ensureOpen() {
        if (closed.get()) throw new IllegalStateException("desktop runtime is closed");
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) return;
        for (ManagedDesktopSession session : sessions.toArray(ManagedDesktopSession[]::new)) {
            session.close();
        }
        sessions.clear();
    }
}