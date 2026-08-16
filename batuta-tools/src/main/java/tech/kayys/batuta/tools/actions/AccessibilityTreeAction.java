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
 * Returns a compact accessibility tree of the current page.
 * Backs the {@code browser.tree} MCP tool.
 *
 * <p>This class exists <em>only</em> to provide {@link ActionMetadata} for MCP
 * tool schema generation. Actual execution is handled by {@code EmbeddedMcpClient}.
 */
public final class AccessibilityTreeAction implements BrowserAction<String> {

    public static final ActionMetadata METADATA = new ActionMetadata(
            ActionType.ACCESSIBILITY_TREE,
            "Return a compact accessibility tree of the page. Returns only interactable nodes"
                    + " (buttons, inputs, links, headings). Far more token-efficient than"
                    + " browser.content for AI agents.",
            List.of(
                    new ActionParameter("maxDepth", ParameterType.NUMBER, false,
                            "Maximum tree depth to return. -1 returns the full tree. Default: -1.")),
            Duration.ofSeconds(30),
            null,
            "browser.tree");

    @Override
    public ActionType type() {
        return ActionType.ACCESSIBILITY_TREE;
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
    public ActionResult<String> execute(ActionContext context) {
        throw new UnsupportedOperationException("use EmbeddedMcpClient directly");
    }
}
