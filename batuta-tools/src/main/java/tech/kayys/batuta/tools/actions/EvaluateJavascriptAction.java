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
 * Evaluates arbitrary JavaScript in the page context and returns the
 * result coerced to a string. Backs the {@code browser.javascript} MCP
 * tool.
 */
public final class EvaluateJavascriptAction implements BrowserAction<String> {

    public static final ActionMetadata METADATA = new ActionMetadata(
            ActionType.EVALUATE_JAVASCRIPT,
            "Evaluate a JavaScript expression in the page context.",
            List.of(new ActionParameter("script", ParameterType.STRING, true,
                    "JavaScript expression or IIFE to evaluate.")),
            Duration.ofSeconds(30),
            null,
            "browser.javascript");

    private final String script;

    public EvaluateJavascriptAction(String script) {
        this.script = Objects.requireNonNull(script, "script must not be null");
    }

    @Override
    public ActionType type() {
        return ActionType.EVALUATE_JAVASCRIPT;
    }

    @Override
    public ActionMetadata metadata() {
        return METADATA;
    }

    @Override
    public void validate(ActionContext context) {
        if (script.isBlank()) {
            throw BrowserActionException.validationFailed(ActionType.EVALUATE_JAVASCRIPT, "script must not be blank");
        }
    }

    @Override
    public ActionResult<String> execute(ActionContext context) {
        Instant startedAt = Instant.now();
        String result = context.page().evaluate(script, String.class);
        return ActionResult.success(result, startedAt, Instant.now(), 1);
    }
}
