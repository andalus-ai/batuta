package tech.kayys.batuta.runtime;

import tech.kayys.batuta.api.error.BrowserProviderException;
import tech.kayys.batuta.api.error.BrowserSessionException;
import tech.kayys.batuta.api.options.BrowserOptions;
import tech.kayys.batuta.api.options.BrowserType;
import tech.kayys.batuta.api.runtime.BrowserRuntime;
import tech.kayys.batuta.api.session.BrowserSession;
import tech.kayys.batuta.api.session.SessionState;
import tech.kayys.batuta.runtime.fakes.FakeRuntimeEngine;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EngineBackedBrowserFactoryTest {

    @Test
    void createDelegatesToEngineFactoryAndExposesItsMetadata() {
        FakeRuntimeEngine.Factory engineFactory = FakeRuntimeEngine.Factory.chromiumOnly("fake-provider");
        EngineBackedBrowserFactory factory = new EngineBackedBrowserFactory(engineFactory);

        assertThat(factory.providerName()).isEqualTo("fake-provider");
        assertThat(factory.capabilities().supports(BrowserType.CHROMIUM)).isTrue();

        BrowserRuntime runtime = factory.create(BrowserOptions.builder(BrowserType.CHROMIUM).build());

        assertThat(runtime.providerName()).isEqualTo("fake-provider");
        assertThat(engineFactory.launched).hasSize(1);
    }

    @Test
    void newSessionRejectsUnsupportedBrowserType() {
        FakeRuntimeEngine.Factory engineFactory = FakeRuntimeEngine.Factory.chromiumOnly("fake-provider");
        EngineBackedBrowserFactory factory = new EngineBackedBrowserFactory(engineFactory);
        BrowserRuntime runtime = factory.create(BrowserOptions.builder(BrowserType.CHROMIUM).build());

        assertThatThrownBy(() -> runtime.newSession(
                new tech.kayys.batuta.api.id.TenantId("tenant-a"),
                BrowserOptions.builder(BrowserType.WEBKIT).build()))
                .isInstanceOf(BrowserProviderException.class);
    }

    @Test
    void newSessionEstablishesOneActiveInitialTab() {
        FakeRuntimeEngine.Factory engineFactory = FakeRuntimeEngine.Factory.chromiumOnly("fake-provider");
        EngineBackedBrowserFactory factory = new EngineBackedBrowserFactory(engineFactory);
        BrowserRuntime runtime = factory.create(BrowserOptions.builder(BrowserType.CHROMIUM).build());

        BrowserSession session = runtime.newSession(
                new tech.kayys.batuta.api.id.TenantId("tenant-a"),
                BrowserOptions.builder(BrowserType.CHROMIUM).build());

        assertThat(session.tabs()).hasSize(1);
        assertThat(session.tabs().get(0).active()).isTrue();
        assertThat(session.state()).isEqualTo(SessionState.ACTIVE);
        assertThat(session.currentPage()).isNotNull();
    }

    @Test
    void engineFailureDuringNewContextIsWrappedAsSessionCreationFailed() {
        FakeRuntimeEngine.Factory engineFactory = FakeRuntimeEngine.Factory.chromiumOnly("fake-provider");
        EngineBackedBrowserFactory factory = new EngineBackedBrowserFactory(engineFactory);
        BrowserRuntime runtime = factory.create(BrowserOptions.builder(BrowserType.CHROMIUM).build());
        engineFactory.launched.get(0).throwOnNextNewContext = true;

        assertThatThrownBy(() -> runtime.newSession(
                new tech.kayys.batuta.api.id.TenantId("tenant-a"),
                BrowserOptions.builder(BrowserType.CHROMIUM).build()))
                .isInstanceOf(BrowserSessionException.class)
                .extracting(e -> ((BrowserSessionException) e).errorCode())
                .isEqualTo(tech.kayys.batuta.api.error.BrowserErrorCode.SESSION_CREATION_FAILED);
    }
}
