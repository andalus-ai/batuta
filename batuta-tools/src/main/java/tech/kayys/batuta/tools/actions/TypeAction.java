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
 * Fills the form control matching {@link #selector} with {@link #text},
 * clearing any existing value first. Backs the {@code browser.type} MCP tool.
 */
public final class TypeAction implements BrowserAction<Void> {

    public static final ActionMetadata METADATA = new ActionMetadata(
            ActionType.TYPE,
            "Type text into a form control, replacing its current value.",
            List.of(
                    new ActionParameter("selector", ParameterType.STRING, true,
                            "CSS selector of the target form control."),
                    new ActionParameter("text", ParameterType.STRING, true, "The text to type."),
                    new ActionParameter("timeoutMs", ParameterType.NUMBER, false,
                            "Maximum time to wait for the element to become actionable, in milliseconds.")),
            Duration.ofSeconds(30),
            null,
            "browser.type");

    private final String selector;
    private final String text;
    private final Duration timeout;

    public TypeAction(String selector, String text, Duration timeout) {
        this.selector = Objects.requireNonNull(selector, "selector must not be null");
        this.text = Objects.requireNonNull(text, "text must not be null");
        this.timeout = timeout == null ? METADATA.defaultTimeout() : timeout;
    }

    @Override
    public ActionType type() {
        return ActionType.TYPE;
    }

    @Override
    public ActionMetadata metadata() {
        return METADATA;
    }

    @Override
    public void validate(ActionContext context) {
        if (selector.isBlank()) {
            throw BrowserActionException.validationFailed(ActionType.TYPE, "selector must not be blank");
        }
    }

    @Override
    public ActionResult<Void> execute(ActionContext context) {
        Instant startedAt = Instant.now();
        context.page().fill(selector, text, timeout);
        return ActionResult.success(null, startedAt, Instant.now(), 1);
    }

    @Override
    public Duration timeout() {
        return timeout;
    }
}
