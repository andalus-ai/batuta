package tech.kayys.batuta.tools.actions;

import tech.kayys.batuta.api.action.ActionContext;
import tech.kayys.batuta.api.action.ActionMetadata;
import tech.kayys.batuta.api.action.ActionParameter;
import tech.kayys.batuta.api.action.ActionResult;
import tech.kayys.batuta.api.action.ActionType;
import tech.kayys.batuta.api.action.BrowserAction;
import tech.kayys.batuta.api.action.ParameterType;
import tech.kayys.batuta.api.error.BrowserActionException;
import tech.kayys.batuta.api.session.NavigationEntry;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Navigates the session's current page to {@link #url}. Backs the
 * {@code browser.goto} MCP tool.
 */
public final class NavigateAction implements BrowserAction<NavigationEntry> {

    public static final ActionMetadata METADATA = new ActionMetadata(
            ActionType.NAVIGATE,
            "Navigate the current page to a URL.",
            List.of(
                    new ActionParameter("url", ParameterType.STRING, true, "The absolute URL to navigate to."),
                    new ActionParameter("timeoutMs", ParameterType.NUMBER, false,
                            "Maximum time to wait for navigation to complete, in milliseconds.")),
            Duration.ofSeconds(30),
            null,
            "browser.goto");

    private final String url;
    private final Duration timeout;

    public NavigateAction(String url, Duration timeout) {
        this.url = Objects.requireNonNull(url, "url must not be null");
        this.timeout = timeout == null ? METADATA.defaultTimeout() : timeout;
    }

    @Override
    public ActionType type() {
        return ActionType.NAVIGATE;
    }

    @Override
    public ActionMetadata metadata() {
        return METADATA;
    }

    @Override
    public void validate(ActionContext context) {
        if (url.isBlank()) {
            throw BrowserActionException.validationFailed(ActionType.NAVIGATE, "url must not be blank");
        }
        try {
            URI parsed = new URI(url);
            if (parsed.getScheme() == null) {
                throw BrowserActionException.validationFailed(ActionType.NAVIGATE,
                        "url must be absolute (missing scheme): " + url);
            }
        } catch (URISyntaxException e) {
            throw BrowserActionException.validationFailed(ActionType.NAVIGATE, "malformed url: " + url);
        }
    }

    @Override
    public ActionResult<NavigationEntry> execute(ActionContext context) {
        Instant startedAt = Instant.now();
        NavigationEntry entry = context.page().navigate(url, timeout);
        return ActionResult.success(entry, startedAt, Instant.now(), 1);
    }

    @Override
    public Duration timeout() {
        return timeout;
    }
}
