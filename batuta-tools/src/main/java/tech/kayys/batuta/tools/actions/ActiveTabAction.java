package tech.kayys.batuta.tools.actions;

import tech.kayys.batuta.api.action.ActionContext;
import tech.kayys.batuta.api.action.ActionMetadata;
import tech.kayys.batuta.api.action.ActionParameter;
import tech.kayys.batuta.api.action.ActionResult;
import tech.kayys.batuta.api.action.ActionType;
import tech.kayys.batuta.api.action.BrowserAction;
import tech.kayys.batuta.api.action.ParameterType;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Returns the targetId of the currently active browser tab.
 * Backs the {@code browser.activeTab} MCP tool.
 *
 * <p>This class exists <em>only</em> to provide {@link ActionMetadata} for MCP
 * tool schema generation. Actual execution is handled by {@code EmbeddedMcpClient}.
 */
public final class ActiveTabAction implements BrowserAction<Void> {

    public static final ActionMetadata METADATA = new ActionMetadata(
            ActionType.LIST_TABS,
            "Get the targetId of the currently active browser tab.",
            List.of(),
            Duration.ofSeconds(5),
            null,
            "browser.activeTab");

    @Override
    public ActionType type() {
        return ActionType.LIST_TABS;
    }

    @Override
    public ActionMetadata metadata() {
        return METADATA;
    }

    @Override
    public void validate(ActionContext context) {
        // no-op — schema-only class
    }

    @Override
    public ActionResult<Void> execute(ActionContext context) {
        throw new UnsupportedOperationException("use EmbeddedMcpClient directly");
    }
}
