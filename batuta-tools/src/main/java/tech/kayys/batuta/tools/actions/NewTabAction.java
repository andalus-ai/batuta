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
 * Opens a new browser tab.
 * Backs the {@code browser.newTab} MCP tool.
 *
 * <p>This class exists <em>only</em> to provide {@link ActionMetadata} for MCP
 * tool schema generation. Actual execution is handled by {@code EmbeddedMcpClient}.
 */
public final class NewTabAction implements BrowserAction<Void> {

    public static final ActionMetadata METADATA = new ActionMetadata(
            ActionType.NEW_TAB,
            "Open a new browser tab. Returns the targetId of the new tab, which can be used"
                    + " with browser.switchTab.",
            List.of(
                    new ActionParameter("url", ParameterType.STRING, false,
                            "The URL to open in the new tab. Defaults to about:blank.")),
            Duration.ofSeconds(15),
            null,
            "browser.newTab");

    @Override
    public ActionType type() {
        return ActionType.NEW_TAB;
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
