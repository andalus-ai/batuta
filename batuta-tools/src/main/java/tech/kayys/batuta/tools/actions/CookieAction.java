package tech.kayys.batuta.tools.actions;

import tech.kayys.batuta.api.action.ActionContext;
import tech.kayys.batuta.api.action.ActionMetadata;
import tech.kayys.batuta.api.action.ActionParameter;
import tech.kayys.batuta.api.action.ActionResult;
import tech.kayys.batuta.api.action.ActionType;
import tech.kayys.batuta.api.action.BrowserAction;
import tech.kayys.batuta.api.action.ParameterType;
import tech.kayys.batuta.api.error.BrowserActionException;
import tech.kayys.batuta.api.session.CookieData;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Reads, adds, or clears cookies in the session's browsing context. Backs
 * the {@code browser.cookies} MCP tool. One class covers all three
 * operations (rather than three separate action classes) because they
 * share the same target (the context's cookie jar) and the same trivial
 * result shape (the jar's contents after the operation) -- splitting
 * them would mean three near-empty wrapper classes around one
 * {@code BrowserContext} call each.
 */
public final class CookieAction implements BrowserAction<List<CookieData>> {

    /** Which cookie-jar operation to perform. */
    public enum Operation {
        GET, ADD, CLEAR
    }

    public static final ActionMetadata METADATA = new ActionMetadata(
            ActionType.COOKIE,
            "Read, add, or clear cookies in the current browsing context.",
            List.of(
                    new ActionParameter("operation", ParameterType.STRING, true,
                            "One of \"GET\", \"ADD\", \"CLEAR\"."),
                    new ActionParameter("cookies", ParameterType.ARRAY, false,
                            "Cookies to add. Required when operation is \"ADD\".")),
            Duration.ofSeconds(10),
            null,
            "browser.cookies");

    private final Operation operation;
    private final List<CookieData> cookiesToAdd;

    public static CookieAction get() {
        return new CookieAction(Operation.GET, List.of());
    }

    public static CookieAction add(List<CookieData> cookies) {
        return new CookieAction(Operation.ADD, cookies);
    }

    public static CookieAction clear() {
        return new CookieAction(Operation.CLEAR, List.of());
    }

    private CookieAction(Operation operation, List<CookieData> cookiesToAdd) {
        this.operation = Objects.requireNonNull(operation, "operation must not be null");
        this.cookiesToAdd = List.copyOf(Objects.requireNonNull(cookiesToAdd, "cookiesToAdd must not be null"));
    }

    @Override
    public ActionType type() {
        return ActionType.COOKIE;
    }

    @Override
    public ActionMetadata metadata() {
        return METADATA;
    }

    @Override
    public void validate(ActionContext context) {
        if (operation == Operation.ADD && cookiesToAdd.isEmpty()) {
            throw BrowserActionException.validationFailed(ActionType.COOKIE, "ADD requires at least one cookie");
        }
    }

    @Override
    public ActionResult<List<CookieData>> execute(ActionContext context) {
        Instant startedAt = Instant.now();
        var contextEngine = context.session().context();
        switch (operation) {
            case ADD -> contextEngine.addCookies(cookiesToAdd);
            case CLEAR -> contextEngine.clearCookies();
            case GET -> { /* no mutation */ }
        }
        List<CookieData> cookies = contextEngine.cookies();
        return ActionResult.success(cookies, startedAt, Instant.now(), 1);
    }
}
