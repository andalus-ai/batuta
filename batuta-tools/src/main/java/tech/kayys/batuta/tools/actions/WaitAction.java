package tech.kayys.batuta.tools.actions;

import tech.kayys.batuta.api.action.ActionContext;
import tech.kayys.batuta.api.action.ActionMetadata;
import tech.kayys.batuta.api.action.ActionParameter;
import tech.kayys.batuta.api.action.ActionResult;
import tech.kayys.batuta.api.action.ActionType;
import tech.kayys.batuta.api.action.BrowserAction;
import tech.kayys.batuta.api.action.ParameterType;
import tech.kayys.batuta.api.error.BrowserActionException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Waits for an element to appear ({@link #selector} present), or simply
 * pauses for {@link #duration} when no selector is given. Backs the
 * {@code browser.wait} MCP tool.
 *
 * <p>The fixed-duration form parks the calling virtual thread via
 * {@link Thread#sleep(long)}, which is cheap under Project Loom (it
 * unmounts the virtual thread rather than blocking a platform thread),
 * consistent with the platform's virtual-threads-everywhere execution model.
 */
public final class WaitAction implements BrowserAction<Void> {

    public static final ActionMetadata METADATA = new ActionMetadata(
            ActionType.WAIT,
            "Wait for an element to appear, or pause for a fixed duration.",
            List.of(
                    new ActionParameter("selector", ParameterType.STRING, false,
                            "CSS selector to wait for. Omit to just pause for `durationMs`."),
                    new ActionParameter("durationMs", ParameterType.NUMBER, false,
                            "How long to pause when no selector is given, in milliseconds."),
                    new ActionParameter("timeoutMs", ParameterType.NUMBER, false,
                            "Maximum time to wait for the selector to appear, in milliseconds.")),
            Duration.ofSeconds(30),
            null,
            "browser.wait");

    private final Optional<String> selector;
    private final Duration duration;
    private final Duration timeout;

    /** Waits for {@code selector} to appear, up to {@code timeout}. */
    public static WaitAction forSelector(String selector, Duration timeout) {
        return new WaitAction(Optional.of(selector), null, timeout);
    }

    /** Pauses unconditionally for {@code duration}. */
    public static WaitAction forDuration(Duration duration) {
        return new WaitAction(Optional.empty(), duration, null);
    }

    private WaitAction(Optional<String> selector, Duration duration, Duration timeout) {
        this.selector = selector;
        this.duration = duration == null ? Duration.ofSeconds(1) : duration;
        this.timeout = timeout == null ? METADATA.defaultTimeout() : timeout;
    }

    @Override
    public ActionType type() {
        return ActionType.WAIT;
    }

    @Override
    public ActionMetadata metadata() {
        return METADATA;
    }

    @Override
    public void validate(ActionContext context) {
        if (selector.isPresent() && selector.get().isBlank()) {
            throw BrowserActionException.validationFailed(ActionType.WAIT, "selector must not be blank when present");
        }
        if (duration.isNegative()) {
            throw BrowserActionException.validationFailed(ActionType.WAIT, "duration must not be negative");
        }
    }

    @Override
    public ActionResult<Void> execute(ActionContext context) {
        Instant startedAt = Instant.now();
        if (selector.isPresent()) {
            context.page().waitForSelector(selector.get(), timeout);
        } else {
            try {
                Thread.sleep(duration.toMillis());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw BrowserActionException.executionFailed(ActionType.WAIT, "wait was interrupted", e);
            }
        }
        return ActionResult.success(null, startedAt, Instant.now(), 1);
    }

    @Override
    public Duration timeout() {
        return timeout;
    }
}
