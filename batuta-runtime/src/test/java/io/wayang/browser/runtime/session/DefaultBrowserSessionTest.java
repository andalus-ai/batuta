package tech.kayys.batuta.runtime.session;

import tech.kayys.batuta.api.id.ContextId;
import tech.kayys.batuta.api.id.SessionId;
import tech.kayys.batuta.api.id.TenantId;
import tech.kayys.batuta.api.memory.SessionMemoryHandle;
import tech.kayys.batuta.api.options.BrowserType;
import tech.kayys.batuta.api.options.ViewportSize;
import tech.kayys.batuta.api.session.BrowserPage;
import tech.kayys.batuta.api.session.SessionState;
import tech.kayys.batuta.runtime.SessionExpirationPolicy;
import tech.kayys.batuta.runtime.fakes.FakeContextEngine;
import tech.kayys.batuta.runtime.lifecycle.DefaultBrowserLifecycle;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DefaultBrowserSessionTest {

    private static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration by) {
            now = now.plus(by);
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private DefaultBrowserSession newSession(MutableClock clock, SessionExpirationPolicy policy) {
        DefaultBrowserContext context = new DefaultBrowserContext(
                ContextId.newId(), new SessionId("s-1"), new FakeContextEngine(), ViewportSize.DEFAULT);
        context.newTab();
        return new DefaultBrowserSession(
                new SessionId("s-1"), new TenantId("tenant-a"), BrowserType.CHROMIUM, context,
                new SessionMemoryHandle("mem-1"), new DefaultBrowserLifecycle(), clock, policy);
    }

    @Test
    void currentPageDelegatesToActiveTab() {
        MutableClock clock = new MutableClock(Instant.parse("2026-07-16T10:00:00Z"));
        DefaultBrowserSession session = newSession(clock, SessionExpirationPolicy.DEFAULT);

        BrowserPage page = session.currentPage();
        page.navigate("https://example.com", Duration.ofSeconds(5));

        assertThat(session.currentUrl()).isEqualTo("https://example.com");
        assertThat(session.navigationHistory()).hasSize(1);
    }

    @Test
    void noActivePageThrowsSessionExceptionWithNoActivePageCode() {
        // a context with zero tabs (bypassing DefaultBrowserRuntime's invariant on purpose)
        DefaultBrowserContext context = new DefaultBrowserContext(
                ContextId.newId(), new SessionId("s-2"), new FakeContextEngine(), ViewportSize.DEFAULT);
        DefaultBrowserSession session = new DefaultBrowserSession(
                new SessionId("s-2"), new TenantId("tenant-a"), BrowserType.CHROMIUM, context,
                new SessionMemoryHandle("mem-2"), new DefaultBrowserLifecycle(),
                Clock.fixed(Instant.now(), ZoneOffset.UTC), SessionExpirationPolicy.DEFAULT);

        assertThatThrownBy(session::currentPage)
                .isInstanceOf(tech.kayys.batuta.api.error.BrowserSessionException.class)
                .extracting(e -> ((tech.kayys.batuta.api.error.BrowserSessionException) e).errorCode())
                .isEqualTo(tech.kayys.batuta.api.error.BrowserErrorCode.NO_ACTIVE_PAGE);
    }

    @Test
    void isExpiredBecomesTrueAfterIdleTimeoutElapses() {
        MutableClock clock = new MutableClock(Instant.parse("2026-07-16T10:00:00Z"));
        SessionExpirationPolicy policy = SessionExpirationPolicy.withIdleTimeout(Duration.ofMinutes(5));
        DefaultBrowserSession session = newSession(clock, policy);

        assertThat(session.isExpired()).isFalse();

        clock.advance(Duration.ofMinutes(4));
        assertThat(session.isExpired()).isFalse();

        clock.advance(Duration.ofMinutes(2)); // now 6 minutes since creation/last activity
        assertThat(session.isExpired()).isTrue();
    }

    @Test
    void touchResetsTheIdleClock() {
        MutableClock clock = new MutableClock(Instant.parse("2026-07-16T10:00:00Z"));
        SessionExpirationPolicy policy = SessionExpirationPolicy.withIdleTimeout(Duration.ofMinutes(5));
        DefaultBrowserSession session = newSession(clock, policy);

        clock.advance(Duration.ofMinutes(4));
        session.touch();
        clock.advance(Duration.ofMinutes(4)); // 4 minutes since touch, well within timeout

        assertThat(session.isExpired()).isFalse();
    }

    @Test
    void maxLifetimeExpiresSessionEvenWithRecentActivity() {
        MutableClock clock = new MutableClock(Instant.parse("2026-07-16T10:00:00Z"));
        SessionExpirationPolicy policy = new SessionExpirationPolicy(
                Duration.ofHours(1), java.util.Optional.of(Duration.ofMinutes(10)));
        DefaultBrowserSession session = newSession(clock, policy);

        clock.advance(Duration.ofMinutes(5));
        session.touch();
        clock.advance(Duration.ofMinutes(6)); // 11 minutes since creation, past maxLifetime

        assertThat(session.isExpired()).isTrue();
    }

    @Test
    void closeDelegatesToLifecycleAndContext() {
        MutableClock clock = new MutableClock(Instant.now());
        DefaultBrowserLifecycle lifecycle = new DefaultBrowserLifecycle();
        DefaultBrowserContext context = new DefaultBrowserContext(
                ContextId.newId(), new SessionId("s-3"), new FakeContextEngine(), ViewportSize.DEFAULT);
        context.newTab();
        SessionId sessionId = new SessionId("s-3");
        lifecycle.activate(sessionId);
        DefaultBrowserSession session = new DefaultBrowserSession(
                sessionId, new TenantId("tenant-a"), BrowserType.CHROMIUM, context,
                new SessionMemoryHandle("mem-3"), lifecycle, clock, SessionExpirationPolicy.DEFAULT);

        session.close();

        assertThat(lifecycle.status(sessionId)).isEqualTo(SessionState.CLOSED);
        assertThat(context.isClosed()).isTrue();
    }
}
