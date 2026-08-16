package tech.kayys.batuta.tools.actions;

import tech.kayys.batuta.api.action.ActionContext;
import tech.kayys.batuta.api.action.ActionMetadata;
import tech.kayys.batuta.api.action.ActionParameter;
import tech.kayys.batuta.api.action.ActionResult;
import tech.kayys.batuta.api.action.ActionType;
import tech.kayys.batuta.api.action.BrowserAction;
import tech.kayys.batuta.api.action.ParameterType;
import tech.kayys.batuta.api.error.BrowserActionException;
import tech.kayys.batuta.api.id.TabId;
import tech.kayys.batuta.api.session.BrowserTab;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Closes the tab identified by {@link #tabId}. Backs the
 * {@code browser.closeTab} MCP tool.
 */
public final class CloseTabAction implements BrowserAction<Void> {

    public static final ActionMetadata METADATA = new ActionMetadata(
            ActionType.CLOSE_TAB,
            "Close a specific browser tab.",
            List.of(new ActionParameter("tabId", ParameterType.STRING, true, "Id of the tab to close.")),
            Duration.ofSeconds(10),
            null,
            "browser.closeTab");

    private final TabId tabId;

    public CloseTabAction(TabId tabId) {
        this.tabId = Objects.requireNonNull(tabId, "tabId must not be null");
    }

    @Override
    public ActionType type() {
        return ActionType.CLOSE_TAB;
    }

    @Override
    public ActionMetadata metadata() {
        return METADATA;
    }

    @Override
    public void validate(ActionContext context) {
        // existence is checked at execute time against the live tab list
    }

    @Override
    public ActionResult<Void> execute(ActionContext context) {
        Instant startedAt = Instant.now();
        BrowserTab tab = findTab(context);
        tab.close();
        return ActionResult.success(null, startedAt, Instant.now(), 1);
    }

    private BrowserTab findTab(ActionContext context) {
        return context.session().tabs().stream()
                .filter(t -> t.id().equals(tabId))
                .findFirst()
                .orElseThrow(() -> BrowserActionException.validationFailed(
                        ActionType.CLOSE_TAB, "no such tab: " + tabId));
    }
}
