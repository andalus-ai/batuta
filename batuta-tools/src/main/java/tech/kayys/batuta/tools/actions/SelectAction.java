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
 * Selects the given option value(s) in the {@code <select>} matching
 * {@link #selector}. Backs the {@code browser.select} MCP tool.
 */
public final class SelectAction implements BrowserAction<Void> {

    public static final ActionMetadata METADATA = new ActionMetadata(
            ActionType.SELECT,
            "Select one or more options in a <select> element.",
            List.of(
                    new ActionParameter("selector", ParameterType.STRING, true,
                            "CSS selector of the target <select> element."),
                    new ActionParameter("values", ParameterType.ARRAY, true,
                            "Option value(s) to select."),
                    new ActionParameter("timeoutMs", ParameterType.NUMBER, false,
                            "Maximum time to wait for the element to become actionable, in milliseconds.")),
            Duration.ofSeconds(30),
            null,
            "browser.select");

    private final String selector;
    private final List<String> values;
    private final Duration timeout;

    public SelectAction(String selector, List<String> values, Duration timeout) {
        this.selector = Objects.requireNonNull(selector, "selector must not be null");
        this.values = List.copyOf(Objects.requireNonNull(values, "values must not be null"));
        this.timeout = timeout == null ? METADATA.defaultTimeout() : timeout;
    }

    @Override
    public ActionType type() {
        return ActionType.SELECT;
    }

    @Override
    public ActionMetadata metadata() {
        return METADATA;
    }

    @Override
    public void validate(ActionContext context) {
        if (selector.isBlank()) {
            throw BrowserActionException.validationFailed(ActionType.SELECT, "selector must not be blank");
        }
        if (values.isEmpty()) {
            throw BrowserActionException.validationFailed(ActionType.SELECT, "values must not be empty");
        }
    }

    @Override
    public ActionResult<Void> execute(ActionContext context) {
        Instant startedAt = Instant.now();
        context.page().selectOption(selector, values, timeout);
        return ActionResult.success(null, startedAt, Instant.now(), 1);
    }

    @Override
    public Duration timeout() {
        return timeout;
    }
}
