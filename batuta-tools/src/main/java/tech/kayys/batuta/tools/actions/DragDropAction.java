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
 * Drags the element matching {@link #sourceSelector} onto the element
 * matching {@link #targetSelector}. Backs the {@code browser.dragDrop} MCP tool.
 */
public final class DragDropAction implements BrowserAction<Void> {

    public static final ActionMetadata METADATA = new ActionMetadata(
            ActionType.DRAG_DROP,
            "Drag one element onto another.",
            List.of(
                    new ActionParameter("sourceSelector", ParameterType.STRING, true,
                            "CSS selector of the element to drag."),
                    new ActionParameter("targetSelector", ParameterType.STRING, true,
                            "CSS selector of the drop target."),
                    new ActionParameter("timeoutMs", ParameterType.NUMBER, false,
                            "Maximum time to wait for both elements to become actionable, in milliseconds.")),
            Duration.ofSeconds(30),
            null,
            "browser.dragDrop");

    private final String sourceSelector;
    private final String targetSelector;
    private final Duration timeout;

    public DragDropAction(String sourceSelector, String targetSelector, Duration timeout) {
        this.sourceSelector = Objects.requireNonNull(sourceSelector, "sourceSelector must not be null");
        this.targetSelector = Objects.requireNonNull(targetSelector, "targetSelector must not be null");
        this.timeout = timeout == null ? METADATA.defaultTimeout() : timeout;
    }

    @Override
    public ActionType type() {
        return ActionType.DRAG_DROP;
    }

    @Override
    public ActionMetadata metadata() {
        return METADATA;
    }

    @Override
    public void validate(ActionContext context) {
        if (sourceSelector.isBlank() || targetSelector.isBlank()) {
            throw BrowserActionException.validationFailed(ActionType.DRAG_DROP,
                    "sourceSelector and targetSelector must not be blank");
        }
    }

    @Override
    public ActionResult<Void> execute(ActionContext context) {
        Instant startedAt = Instant.now();
        context.page().dragAndDrop(sourceSelector, targetSelector, timeout);
        return ActionResult.success(null, startedAt, Instant.now(), 1);
    }

    @Override
    public Duration timeout() {
        return timeout;
    }
}
