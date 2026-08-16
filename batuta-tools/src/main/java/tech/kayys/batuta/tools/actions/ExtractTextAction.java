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
 * Reads the rendered text content (not raw HTML) of the first element
 * matching {@link #selector}. Backs the {@code browser.extract} MCP tool.
 */
public final class ExtractTextAction implements BrowserAction<String> {

    public static final ActionMetadata METADATA = new ActionMetadata(
            ActionType.EXTRACT_TEXT,
            "Read the rendered text content of an element.",
            List.of(
                    new ActionParameter("selector", ParameterType.STRING, true,
                            "CSS selector of the target element."),
                    new ActionParameter("timeoutMs", ParameterType.NUMBER, false,
                            "Maximum time to wait for the element to appear, in milliseconds.")),
            Duration.ofSeconds(30),
            null,
            "browser.extract");

    private final String selector;
    private final Duration timeout;

    public ExtractTextAction(String selector, Duration timeout) {
        this.selector = Objects.requireNonNull(selector, "selector must not be null");
        this.timeout = timeout == null ? METADATA.defaultTimeout() : timeout;
    }

    @Override
    public ActionType type() {
        return ActionType.EXTRACT_TEXT;
    }

    @Override
    public ActionMetadata metadata() {
        return METADATA;
    }

    @Override
    public void validate(ActionContext context) {
        if (selector.isBlank()) {
            throw BrowserActionException.validationFailed(ActionType.EXTRACT_TEXT, "selector must not be blank");
        }
    }

    @Override
    public ActionResult<String> execute(ActionContext context) {
        Instant startedAt = Instant.now();
        String text = context.page().textContent(selector, timeout);
        return ActionResult.success(text, startedAt, Instant.now(), 1);
    }

    @Override
    public Duration timeout() {
        return timeout;
    }
}
