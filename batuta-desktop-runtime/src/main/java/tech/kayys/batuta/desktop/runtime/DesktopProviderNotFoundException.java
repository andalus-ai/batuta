package tech.kayys.batuta.desktop.runtime;

/** Raised when a requested desktop provider is not registered. */
public final class DesktopProviderNotFoundException extends RuntimeException {
    public DesktopProviderNotFoundException(String providerId) {
        super("No desktop provider registered with id: " + providerId);
    }
}