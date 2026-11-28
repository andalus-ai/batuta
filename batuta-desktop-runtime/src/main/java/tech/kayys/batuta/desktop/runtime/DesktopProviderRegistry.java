package tech.kayys.batuta.desktop.runtime;

import tech.kayys.batuta.desktop.api.DesktopProvider;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.ServiceLoader;

/** Immutable registry of desktop providers. */
public final class DesktopProviderRegistry {
    private final Map<String, DesktopProvider> providers;

    public DesktopProviderRegistry(Collection<? extends DesktopProvider> providers) {
        Objects.requireNonNull(providers, "providers");
        Map<String, DesktopProvider> indexed = new LinkedHashMap<>();
        for (DesktopProvider provider : providers) {
            Objects.requireNonNull(provider, "provider");
            String id = Objects.requireNonNull(provider.id(), "provider id");
            if (id.isBlank()) throw new IllegalArgumentException("provider id must not be blank");
            if (indexed.putIfAbsent(id, provider) != null) {
                throw new IllegalArgumentException("duplicate desktop provider id: " + id);
            }
            Objects.requireNonNull(provider.displayName(), "provider display name");
            Objects.requireNonNull(provider.capabilities(), "provider capabilities");
        }
        this.providers = Map.copyOf(indexed);
    }

    public static DesktopProviderRegistry load() {
        return new DesktopProviderRegistry(ServiceLoader.load(DesktopProvider.class).stream()
                .map(ServiceLoader.Provider::get).toList());
    }

    public Optional<DesktopProvider> find(String providerId) {
        return Optional.ofNullable(providers.get(Objects.requireNonNull(providerId, "providerId")));
    }

    public List<DesktopProvider> providers() {
        return List.copyOf(providers.values());
    }

    public int size() {
        return providers.size();
    }
}