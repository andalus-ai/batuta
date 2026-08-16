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
import java.util.Objects;

/**
 * Focuses the element matching {@link #selector} and presses {@link #key}
 * (e.g. {@code "Enter"}, {@code "Control+A"}). Backs the {@code browser.keyboard} MCP tool.
 */
public final class KeyboardAction implements BrowserAction<Void> {

    public static final ActionMetadata METADATA = new ActionMetadata(
            ActionType.KEYBOARD,
            "Press a key or key combination on a focused element.",
            List.of(
                    new ActionParameter("selector", ParameterType.STRING, true,
                            "CSS selector of the element to focus before pressing the key."),
                    new ActionParameter("key", ParameterType.STRING, true,
                            "Key or key combination, e.g. \"Enter\" or \"Control+A\"."),
                    new ActionParameter("timeoutMs", ParameterType.NUMBER, false,
                            "Maximum time to wait for the element to become actionable, in milliseconds.")),
            Duration.ofSeconds(30),
            null,
            "browser.keyboard");

    private final String selector;
    private final String key;
    private final Duration timeout;

    public KeyboardAction(String selector, String key, Duration timeout) {
        this.selector = Objects.requireNonNull(selector, "selector must not be null");
        this.key = Objects.requireNonNull(key, "key must not be null");
        this.timeout = timeout == null ? METADATA.defaultTimeout() : timeout;
    }

    @Override
    public ActionType type() {
        return ActionType.KEYBOARD;
    }

    @Override
    public ActionMetadata metadata() {
        return METADATA;
    }

    @Override
    public void validate(ActionContext context) {
        if (selector.isBlank()) {
            throw BrowserActionException.validationFailed(ActionType.KEYBOARD, "selector must not be blank");
        }
        if (key.isBlank()) {
            throw BrowserActionException.validationFailed(ActionType.KEYBOARD, "key must not be blank");
        }
    }

    @Override
    public ActionResult<Void> execute(ActionContext context) {
        Instant startedAt = Instant.now();
        context.page().pressKey(selector, key, timeout);
        return ActionResult.success(null, startedAt, Instant.now(), 1);
    }

    @Override
    public Duration timeout() {
        return timeout;
    }
}
