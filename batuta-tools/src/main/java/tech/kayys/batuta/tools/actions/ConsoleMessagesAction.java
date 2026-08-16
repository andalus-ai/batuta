package tech.kayys.batuta.tools.actions;

import tech.kayys.batuta.api.action.ActionContext;
import tech.kayys.batuta.api.action.ActionMetadata;
import tech.kayys.batuta.api.action.ActionResult;
import tech.kayys.batuta.api.action.ActionType;
import tech.kayys.batuta.api.action.BrowserAction;

import java.time.Duration;
import java.util.List;

public final class ConsoleMessagesAction implements BrowserAction<String> {

    public static final ActionMetadata METADATA = new ActionMetadata(
            ActionType.CONSOLE,
            "List all console messages and uncaught exceptions that have occurred in the current page since navigation. Returns a JSON array of message objects containing type, text, url, and line.",
            List.of(),
            Duration.ofSeconds(10),
            null,
            "browser.console");

    @Override
    public ActionType type() { return ActionType.CONSOLE; }

    @Override
    public ActionMetadata metadata() { return METADATA; }

    @Override
    public void validate(ActionContext context) {}

    @Override
    public ActionResult<String> execute(ActionContext context) {
        throw new UnsupportedOperationException("use EmbeddedMcpClient directly");
    }
}
