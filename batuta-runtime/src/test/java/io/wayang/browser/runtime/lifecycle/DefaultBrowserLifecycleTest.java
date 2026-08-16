package tech.kayys.batuta.runtime.lifecycle;

import tech.kayys.batuta.api.error.BrowserSessionException;
import tech.kayys.batuta.api.id.SessionId;
import tech.kayys.batuta.api.session.SessionState;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DefaultBrowserLifecycleTest {

    private final SessionId sessionId = new SessionId("s-1");

    @Test
    void unseenSessionReportsInitializing() {
        DefaultBrowserLifecycle lifecycle = new DefaultBrowserLifecycle();
        assertThat(lifecycle.status(sessionId)).isEqualTo(SessionState.INITIALIZING);
    }

    @Test
    void happyPathTransitionsSucceed() {
        DefaultBrowserLifecycle lifecycle = new DefaultBrowserLifecycle();

        lifecycle.activate(sessionId);
        assertThat(lifecycle.status(sessionId)).isEqualTo(SessionState.ACTIVE);

        lifecycle.idle(sessionId);
        assertThat(lifecycle.status(sessionId)).isEqualTo(SessionState.IDLE);

        lifecycle.activate(sessionId);
        assertThat(lifecycle.status(sessionId)).isEqualTo(SessionState.ACTIVE);

        lifecycle.suspend(sessionId);
        assertThat(lifecycle.status(sessionId)).isEqualTo(SessionState.SUSPENDED);

        lifecycle.resume(sessionId);
        assertThat(lifecycle.status(sessionId)).isEqualTo(SessionState.ACTIVE);

        lifecycle.close(sessionId);
        assertThat(lifecycle.status(sessionId)).isEqualTo(SessionState.CLOSED);
    }

    @Test
    void closingAnAlreadyClosedSessionIsANoOp() {
        DefaultBrowserLifecycle lifecycle = new DefaultBrowserLifecycle();
        lifecycle.activate(sessionId);
        lifecycle.close(sessionId);

        lifecycle.close(sessionId); // must not throw

        assertThat(lifecycle.status(sessionId)).isEqualTo(SessionState.CLOSED);
    }

    @Test
    void illegalTransitionFromTerminalStateThrows() {
        DefaultBrowserLifecycle lifecycle = new DefaultBrowserLifecycle();
        lifecycle.activate(sessionId);
        lifecycle.close(sessionId);

        assertThatThrownBy(() -> lifecycle.activate(sessionId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("CLOSED")
                .hasMessageContaining("ACTIVE");
    }

    @Test
    void expiredSessionCanOnlyClose() {
        DefaultBrowserLifecycle lifecycle = new DefaultBrowserLifecycle();
        lifecycle.activate(sessionId);
        lifecycle.idle(sessionId);
        lifecycle.expire(sessionId);

        assertThatThrownBy(() -> lifecycle.activate(sessionId))
                .isInstanceOf(IllegalStateException.class);

        lifecycle.close(sessionId); // legal
        assertThat(lifecycle.status(sessionId)).isEqualTo(SessionState.CLOSED);
    }

    @Test
    void failRecordsCauseAndTransitionsToFailed() {
        DefaultBrowserLifecycle lifecycle = new DefaultBrowserLifecycle();
        lifecycle.activate(sessionId);
        BrowserSessionException cause = BrowserSessionException.creationFailed("boom", null);

        lifecycle.fail(sessionId, cause);

        assertThat(lifecycle.status(sessionId)).isEqualTo(SessionState.FAILED);
        assertThat(lifecycle.lastFailure(sessionId)).contains(cause);
    }

    @Test
    void listenersAreNotifiedOnRealTransitionsOnly() {
        List<SessionState> observedTargets = new ArrayList<>();
        DefaultBrowserLifecycle lifecycle = new DefaultBrowserLifecycle(
                List.of((id, from, to) -> observedTargets.add(to)));

        lifecycle.activate(sessionId);
        lifecycle.activate(sessionId); // already ACTIVE: must not notify again
        lifecycle.close(sessionId);
        lifecycle.close(sessionId); // already CLOSED: must not notify again

        assertThat(observedTargets).containsExactly(SessionState.ACTIVE, SessionState.CLOSED);
    }
}
