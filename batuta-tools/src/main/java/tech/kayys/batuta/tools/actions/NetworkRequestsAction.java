package tech.kayys.batuta.tools.actions;

import tech.kayys.batuta.api.action.ActionContext;
import tech.kayys.batuta.api.action.ActionMetadata;
import tech.kayys.batuta.api.action.ActionResult;
import tech.kayys.batuta.api.action.ActionType;
import tech.kayys.batuta.api.action.BrowserAction;

import java.time.Duration;
import java.util.List;

public final class NetworkRequestsAction implements BrowserAction<String> {

    public static final ActionMetadata METADATA = new ActionMetadata(
            ActionType.NETWORK,
            "List all network requests made by the page since navigation. Returns a JSON array of request objects containing method, url, status, and type. Useful for verifying API calls or identifying failed resources.",
            List.of(),
            Duration.ofSeconds(10),
            null,
            "browser.network");

    @Override
    public ActionType type() { return ActionType.NETWORK; }

    @Override
    public ActionMetadata metadata() { return METADATA; }

    @Override
    public void validate(ActionContext context) {}

    @Override
    public ActionResult<String> execute(ActionContext context) {
        throw new UnsupportedOperationException("use EmbeddedMcpClient directly");
    }
}
