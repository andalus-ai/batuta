package tech.kayys.batuta.desktop.testkit;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import tech.kayys.batuta.desktop.api.capability.DesktopCapabilities;
import tech.kayys.batuta.desktop.api.capability.DesktopFeature;

class FakeDesktopSessionTest {
    @Test
    void exposesConfiguredCapabilitiesAndEmptyObservation() {
        var session = new FakeDesktopSession(
                new DesktopCapabilities(Set.of(DesktopFeature.SCREENSHOT)));

        assertTrue(session.capabilities().supports(DesktopFeature.SCREENSHOT));
        assertTrue(session.applications().isEmpty());
        assertTrue(session.windows().isEmpty());
        assertNotNull(session.observe());
        session.close();
    }

    @Test
    void invokesCloseActionOnlyOnceAndRejectsUseAfterClose() {
        var closeCount = new AtomicInteger();
        var session = new FakeDesktopSession(
                new DesktopCapabilities(Set.of()), closeCount::incrementAndGet);

        session.close();
        session.close();

        assertEquals(1, closeCount.get());
        assertTrue(session.isClosed());
        assertThrows(IllegalStateException.class, session::observe);
    }
}
