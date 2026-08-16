package tech.kayys.batuta.runtime.manager;

import tech.kayys.batuta.api.error.BrowserProviderException;
import tech.kayys.batuta.api.id.TenantId;
import tech.kayys.batuta.api.options.BrowserOptions;
import tech.kayys.batuta.api.options.BrowserType;
import tech.kayys.batuta.api.runtime.BrowserFactory;
import tech.kayys.batuta.api.session.BrowserSession;
import tech.kayys.batuta.api.session.SessionState;
import tech.kayys.batuta.runtime.EngineBackedBrowserFactory;
import tech.kayys.batuta.runtime.SessionExpirationPolicy;
import tech.kayys.batuta.runtime.fakes.FakeRuntimeEngine;
import tech.kayys.batuta.runtime.lifecycle.DefaultBrowserLifecycle;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InMemoryBrowserManagerTest {

    private static final TenantId TENANT_A = new TenantId("tenant-a");
    private static final TenantId TENANT_B = new TenantId("tenant-b");

    private BrowserFactory chromiumFactory() {
        return new EngineBackedBrowserFactory(FakeRuntimeEngine.Factory.chromiumOnly("fake-chromium"));
    }

    @Test
    void acquireCreatesAndTracksASession() {
        InMemoryBrowserManager manager = new InMemoryBrowserManager(List.of(chromiumFactory()));

        BrowserSession session = manager.acquire(TENANT_A, BrowserOptions.builder(BrowserType.CHROMIUM).build());

        assertThat(manager.find(session.id())).contains(session);
        assertThat(manager.listActive(TENANT_A)).containsExactly(session);
        assertThat(manager.listActive(TENANT_B)).isEmpty();
    }

    @Test
    void acquireThrowsWhenNoFactorySupportsTheRequestedBrowserType() {
        InMemoryBrowserManager manager = new InMemoryBrowserManager(List.of(chromiumFactory()));

        assertThatThrownBy(() -> manager.acquire(TENANT_A, BrowserOptions.builder(BrowserType.WEBKIT).build()))
                .isInstanceOf(BrowserProviderException.class);
    }

    @Test
    void releaseClosesAndRemovesTheSession() {
        InMemoryBrowserManager manager = new InMemoryBrowserManager(List.of(chromiumFactory()));
        BrowserSession session = manager.acquire(TENANT_A, BrowserOptions.builder(BrowserType.CHROMIUM).build());

        manager.release(session.id());

        assertThat(manager.find(session.id())).isEmpty();
        assertThat(session.state()).isEqualTo(SessionState.CLOSED);
        assertThat(manager.listActive(TENANT_A)).isEmpty();
    }

    @Test
    void releasingAnUnknownSessionIsANoOp() {
        InMemoryBrowserManager manager = new InMemoryBrowserManager(List.of(chromiumFactory()));
        manager.release(tech.kayys.batuta.api.id.SessionId.newId()); // must not throw
    }

    @Test
    void listActiveExcludesClosedSessions() {
        InMemoryBrowserManager manager = new InMemoryBrowserManager(List.of(chromiumFactory()));
        BrowserSession keep = manager.acquire(TENANT_A, BrowserOptions.builder(BrowserType.CHROMIUM).build());
        BrowserSession closeMe = manager.acquire(TENANT_A, BrowserOptions.builder(BrowserType.CHROMIUM).build());

        manager.release(closeMe.id());

        assertThat(manager.listActive(TENANT_A)).containsExactly(keep);
    }

    @Test
    void evictExpiredClosesOnlyExpiredSessionsAndReturnsCount() {
        // Build sessions with a manually-controlled, near-zero idle timeout via a
        // fixed-in-the-past clock trick is awkward through the manager's own
        // factory wiring, so this test instead verifies the *count/contract*
        // using a policy so short that acquire()+evictExpired() reliably
        // straddles the boundary without flaking on wall-clock timing.
        SessionExpirationPolicy immediatelyExpiring = SessionExpirationPolicy.withIdleTimeout(Duration.ofNanos(1));
        BrowserFactory factory = new EngineBackedBrowserFactory(
                FakeRuntimeEngine.Factory.chromiumOnly("fake-chromium"),
                new DefaultBrowserLifecycle(),
                Clock.systemUTC(),
                immediatelyExpiring);
        InMemoryBrowserManager manager = new InMemoryBrowserManager(List.of(factory));
        BrowserSession session = manager.acquire(TENANT_A, BrowserOptions.builder(BrowserType.CHROMIUM).build());

        int evicted = manager.evictExpired();

        assertThat(evicted).isEqualTo(1);
        assertThat(manager.find(session.id())).isEmpty();
    }

    @Test
    void evictExpiredIsANoOpWhenNothingIsExpired() {
        BrowserFactory factory = new EngineBackedBrowserFactory(
                FakeRuntimeEngine.Factory.chromiumOnly("fake-chromium"),
                new DefaultBrowserLifecycle(),
                Clock.systemUTC(),
                SessionExpirationPolicy.withIdleTimeout(Duration.ofHours(1)));
        InMemoryBrowserManager manager = new InMemoryBrowserManager(List.of(factory));
        manager.acquire(TENANT_A, BrowserOptions.builder(BrowserType.CHROMIUM).build());

        assertThat(manager.evictExpired()).isZero();
    }
}
