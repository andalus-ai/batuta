package tech.kayys.batuta.tools.actions;

import tech.kayys.batuta.api.action.ActionContext;
import tech.kayys.batuta.api.action.ActionMetadata;
import tech.kayys.batuta.api.action.ActionResult;
import tech.kayys.batuta.api.action.ActionType;
import tech.kayys.batuta.api.action.BrowserAction;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Reads the session's serialized storage state (cookies + localStorage),
 * as an opaque, provider-defined blob suitable for persisting into a
 * {@code BrowserProfile} for reuse by a later session. Backs the
 * {@code browser.storage} MCP tool.
 *
 * <p>Read-only for now: {@code BrowserContext} doesn't expose a way to
 * *restore* storage state into a live context (only
 * {@code BrowserOptions.profileId()} at session-creation time can), so
 * there is no symmetrical "set" operation to offer here yet.
 */
public final class StorageAction implements BrowserAction<String> {

    public static final ActionMetadata METADATA = new ActionMetadata(
            ActionType.STORAGE,
            "Read the current browsing context's serialized storage state (cookies + localStorage).",
            List.of(),
            Duration.ofSeconds(10),
            null,
            "browser.storage");

    @Override
    public ActionType type() {
        return ActionType.STORAGE;
    }

    @Override
    public ActionMetadata metadata() {
        return METADATA;
    }

    @Override
    public void validate(ActionContext context) {
        // no parameters
    }

    @Override
    public ActionResult<String> execute(ActionContext context) {
        Instant startedAt = Instant.now();
        String state = context.session().context().storageState();
        return ActionResult.success(state, startedAt, Instant.now(), 1);
    }
}
