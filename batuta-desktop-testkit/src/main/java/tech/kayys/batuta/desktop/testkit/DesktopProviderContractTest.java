package tech.kayys.batuta.desktop.testkit;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Objects;
import org.junit.jupiter.api.Test;
import tech.kayys.batuta.desktop.api.DesktopProvider;
import tech.kayys.batuta.desktop.api.capability.DesktopFeature;
import tech.kayys.batuta.desktop.api.session.DesktopSession;
import tech.kayys.batuta.desktop.api.session.DesktopSessionOptions;

/**
 * Inherit this contract suite in each platform provider's test source set.
 * Implement {@link #provider()} to supply the provider under test.
 */
public abstract class DesktopProviderContractTest {
    protected abstract DesktopProvider provider();

    protected DesktopSessionOptions sessionOptions() {
        return DesktopSessionOptions.defaults();
    }

    @Test
    final void providerMetadataIsStableAndUsable() {
        DesktopProvider provider = Objects.requireNonNull(provider(), "provider");
        assertNotNull(provider.id(), "provider id");
        assertFalse(provider.id().isBlank(), "provider id must not be blank");
        assertNotNull(provider.displayName(), "provider display name");
        assertFalse(provider.displayName().isBlank(), "provider display name must not be blank");
        assertNotNull(provider.capabilities(), "provider capabilities");
    }

    @Test
    final void opensAWellFormedSessionWithinDeclaredCapabilities() {
        DesktopProvider provider = Objects.requireNonNull(provider(), "provider");
        try (DesktopSession session = Objects.requireNonNull(
                provider.openSession(sessionOptions()), "provider returned null session")) {
            assertNotNull(session.id(), "session id");
            assertNotNull(session.capabilities(), "session capabilities");
            assertTrue(provider.capabilities().features().containsAll(session.capabilities().features()),
                    "session capabilities must be a subset of provider capabilities");
            assertNotNull(session.applications(), "applications");
            assertNotNull(session.windows(), "windows");
            assertNotNull(session.observe(), "observation");
        }
    }

    @Test
    final void optionalOperationsAreConsistentWithAdvertisedCapabilities() {
        DesktopProvider provider = Objects.requireNonNull(provider(), "provider");
        try (DesktopSession session = Objects.requireNonNull(
                provider.openSession(sessionOptions()), "provider returned null session")) {
            var features = session.capabilities().features();
            if (session.applicationLauncher().isPresent()) {
                assertTrue(features.contains(DesktopFeature.APPLICATION_LAUNCH),
                        "application launcher requires APPLICATION_LAUNCH");
            }
            if (session.pointerInput().isPresent()) {
                assertTrue(features.contains(DesktopFeature.POINTER_INPUT),
                        "pointer input requires POINTER_INPUT");
            }
            if (session.keyboardInput().isPresent()) {
                assertTrue(features.contains(DesktopFeature.KEYBOARD_INPUT),
                        "keyboard input requires KEYBOARD_INPUT");
            }
            if (session.clipboard().isPresent()) {
                assertTrue(features.contains(DesktopFeature.CLIPBOARD_READ)
                                || features.contains(DesktopFeature.CLIPBOARD_WRITE),
                        "clipboard access requires a clipboard capability");
            }
        }
    }
}
