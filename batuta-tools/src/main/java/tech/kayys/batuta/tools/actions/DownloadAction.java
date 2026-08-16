package tech.kayys.batuta.tools.actions;

import tech.kayys.batuta.api.action.ActionContext;
import tech.kayys.batuta.api.action.ActionMetadata;
import tech.kayys.batuta.api.action.ActionParameter;
import tech.kayys.batuta.api.action.ActionResult;
import tech.kayys.batuta.api.action.ActionType;
import tech.kayys.batuta.api.action.BrowserAction;
import tech.kayys.batuta.api.action.ParameterType;
import tech.kayys.batuta.api.error.BrowserActionException;
import tech.kayys.batuta.api.session.DownloadInfo;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

/**
 * Clicks {@link #triggerSelector} and captures the resulting browser
 * download. Backs the {@code browser.download} MCP tool.
 *
 * <p>
 * <b>Not yet implemented.</b> Capturing a download needs an
 * event/context-manager-shaped call on the provider side (Rustwright's
 * {@code page.expect_download()}), which isn't wired into the sidecar
 * protocol yet -- see {@code batuta-rustwright}'s PROTOCOL.md,
 * "Not yet implemented". This class exists so {@link ActionType#DOWNLOAD}
 * is represented in the action inventory and its MCP tool descriptor can
 * be generated/discovered, but {@link #execute} always fails with a
 * clear, structured error until that wiring lands.
 */
public final class DownloadAction implements BrowserAction<DownloadInfo> {

    public static final ActionMetadata METADATA = new ActionMetadata(
            ActionType.DOWNLOAD,
            "Click an element and capture the resulting file download. Not yet implemented by any provider.",
            List.of(
                    new ActionParameter("triggerSelector", ParameterType.STRING, true,
                            "CSS selector of the element whose click triggers the download."),
                    new ActionParameter("timeoutMs", ParameterType.NUMBER, false,
                            "Maximum time to wait for the download to start, in milliseconds.")),
            Duration.ofSeconds(30),
            null,
            "browser.download");

    private final String triggerSelector;
    private final Duration timeout;

    public DownloadAction(String triggerSelector, Duration timeout) {
        this.triggerSelector = Objects.requireNonNull(triggerSelector, "triggerSelector must not be null");
        this.timeout = timeout == null ? METADATA.defaultTimeout() : timeout;
    }

    @Override
    public ActionType type() {
        return ActionType.DOWNLOAD;
    }

    @Override
    public ActionMetadata metadata() {
        return METADATA;
    }

    @Override
    public void validate(ActionContext context) {
        if (triggerSelector.isBlank()) {
            throw BrowserActionException.validationFailed(ActionType.DOWNLOAD, "triggerSelector must not be blank");
        }
    }

    @Override
    public ActionResult<DownloadInfo> execute(ActionContext context) {
        throw BrowserActionException.notSupported(ActionType.DOWNLOAD,
                "no provider currently implements download capture (trigger selector: " + triggerSelector + ")");
    }

    @Override
    public Duration timeout() {
        return timeout;
    }
}
