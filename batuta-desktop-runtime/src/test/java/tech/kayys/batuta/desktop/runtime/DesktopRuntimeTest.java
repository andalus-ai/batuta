package tech.kayys.batuta.desktop.runtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tech.kayys.batuta.desktop.api.DesktopProvider;
import tech.kayys.batuta.desktop.api.capability.DesktopCapabilities;
import tech.kayys.batuta.desktop.api.capability.DesktopFeature;
import tech.kayys.batuta.desktop.api.session.DesktopSession;
import tech.kayys.batuta.desktop.api.session.DesktopSessionOptions;

class DesktopRuntimeTest {
    @Test
    void opensAndOwnsProviderSession() {
        DesktopProvider provider = mock(DesktopProvider.class);
        DesktopSession session = mock(DesktopSession.class);
        when(provider.id()).thenReturn("fake");
        when(provider.displayName()).thenReturn("Fake provider");
        when(provider.capabilities()).thenReturn(new DesktopCapabilities(Set.of(DesktopFeature.SCREENSHOT)));
        when(provider.openSession(any())).thenReturn(session);
        when(session.capabilities()).thenReturn(new DesktopCapabilities(Set.of(DesktopFeature.SCREENSHOT)));

        DesktopRuntime runtime = new DesktopRuntime(List.of(provider));
        DesktopSession opened = runtime.openSession("fake", DesktopSessionOptions.defaults());
        assertThat(opened).isNotSameAs(session);

        runtime.close();
        verify(session).close();
        assertThatThrownBy(opened::observe).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void sessionCloseIsIdempotent() {
        DesktopProvider provider = providerWithSession();
        DesktopSession delegate = sessionWithCapabilities(DesktopCapabilities.none());
        when(provider.openSession(any())).thenReturn(delegate);
        DesktopRuntime runtime = new DesktopRuntime(List.of(provider));

        DesktopSession opened = runtime.openSession("fake", DesktopSessionOptions.defaults());
        opened.close();
        opened.close();

        verify(delegate, times(1)).close();
        runtime.close();
    }

    @Test
    void rejectsUnknownProvider() {
        DesktopRuntime runtime = new DesktopRuntime(List.of());
        assertThatThrownBy(() -> runtime.openSession("missing", DesktopSessionOptions.defaults()))
                .isInstanceOf(DesktopProviderNotFoundException.class);
        runtime.close();
    }

    @Test
    void rejectsDuplicateProviderIds() {
        DesktopProvider first = providerWithSession();
        DesktopProvider second = providerWithSession();
        assertThatThrownBy(() -> new DesktopProviderRegistry(List.of(first, second)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("duplicate");
    }

    @Test
    void closesSessionWhenProviderOverstatesSessionCapabilities() {
        DesktopProvider provider = providerWithSession();
        DesktopSession delegate = sessionWithCapabilities(
                new DesktopCapabilities(Set.of(DesktopFeature.SCREENSHOT)));
        when(provider.capabilities()).thenReturn(DesktopCapabilities.none());
        when(provider.openSession(any())).thenReturn(delegate);
        DesktopRuntime runtime = new DesktopRuntime(List.of(provider));

        assertThatThrownBy(() -> runtime.openSession("fake", DesktopSessionOptions.defaults()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not declared");
        verify(delegate).close();
        runtime.close();
    }

    private DesktopProvider providerWithSession() {
        DesktopProvider provider = mock(DesktopProvider.class);
        when(provider.id()).thenReturn("fake");
        when(provider.displayName()).thenReturn("Fake provider");
        when(provider.capabilities()).thenReturn(DesktopCapabilities.none());
        return provider;
    }

    private DesktopSession sessionWithCapabilities(DesktopCapabilities capabilities) {
        DesktopSession session = mock(DesktopSession.class);
        when(session.capabilities()).thenReturn(capabilities);
        return session;
    }
}