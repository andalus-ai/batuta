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
 * Scrolls the first element matching {@link #selector} into view. Backs the {@code browser.scroll} MCP tool.
 */
public final class ScrollAction implements BrowserAction<Void> {

    public static final ActionMetadata METADATA = new ActionMetadata(
            ActionType.SCROLL,
            "Scroll the first element matching a CSS selector into view.",
            List.of(
                    new ActionParameter("selector", ParameterType.STRING, true,
                            "CSS selector of the target element."),
                    new ActionParameter("timeoutMs", ParameterType.NUMBER, false,
                            "Maximum time to wait for the element to become actionable, in milliseconds.")),
            Duration.ofSeconds(30),
            null,
            "browser.scroll");

    private final String selector;
    private final Duration timeout;

    public ScrollAction(String selector, Duration timeout) {
        this.selector = Objects.requireNonNull(selector, "selector must not be null");
        this.timeout = timeout == null ? METADATA.defaultTimeout() : timeout;
    }

    @Override
    public ActionType type() {
        return ActionType.SCROLL;
    }

    @Override
    public ActionMetadata metadata() {
        return METADATA;
    }

    @Override
    public void validate(ActionContext context) {
        if (selector.isBlank()) {
            throw BrowserActionException.validationFailed(ActionType.SCROLL, "selector must not be blank");
        }
    }

    @Override
    public ActionResult<Void> execute(ActionContext context) {
        Instant startedAt = Instant.now();
        context.page().scrollIntoView(selector, timeout);
        return ActionResult.success(null, startedAt, Instant.now(), 1);
    }

    @Override
    public Duration timeout() {
        return timeout;
    }
}
