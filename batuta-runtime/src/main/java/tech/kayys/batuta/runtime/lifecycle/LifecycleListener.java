package tech.kayys.batuta.runtime.lifecycle;

import tech.kayys.batuta.api.id.SessionId;
import tech.kayys.batuta.api.session.SessionState;

/**
 * Notified by {@link DefaultBrowserLifecycle} whenever a session
 * transitions between states. Intended for the executor/event module to
 * bridge these transitions onto the Wayang Event Bus (e.g. publishing
 * {@code BrowserStarted}/{@code BrowserClosed}) without
 * {@code batuta-runtime} itself depending on the event bus.
 *
 * <p>
 * Implementations must not throw; {@link DefaultBrowserLifecycle}
 * does not catch exceptions from listeners, so a misbehaving listener
 * would corrupt the transition it is observing.
 */
@FunctionalInterface
public interface LifecycleListener {

    void onTransition(SessionId sessionId, SessionState from, SessionState to);
}
