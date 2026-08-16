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
import java.util.Map;

/**
 * Captures a PNG screenshot of the current page. Backs the
 * {@code browser.screenshot} MCP tool.
 *
 * <p>Returns raw PNG bytes. Turning those into a persisted
 * {@code ArtifactRef} in {@code Wayang Artifact Storage} is the
 * executor's responsibility, not this action's.
 */
public final class ScreenshotAction implements BrowserAction<byte[]> {

    public static final ActionMetadata METADATA = new ActionMetadata(
            ActionType.SCREENSHOT,
            "Capture a PNG screenshot of the current page.",
            List.of(
                    new ActionParameter("fullPage", ParameterType.BOOLEAN, false,
                            "Capture the full scrollable page rather than just the viewport. Defaults to false.")),
            Duration.ofSeconds(30),
            null,
            "browser.screenshot");

    private final boolean fullPage;

    public ScreenshotAction(boolean fullPage) {
        this.fullPage = fullPage;
    }

    @Override
    public ActionType type() {
        return ActionType.SCREENSHOT;
    }

    @Override
    public ActionMetadata metadata() {
        return METADATA;
    }

    @Override
    public void validate(ActionContext context) {
        // no parameters to validate beyond the primitive boolean
    }

    @Override
    public ActionResult<byte[]> execute(ActionContext context) {
        Instant startedAt = Instant.now();
        byte[] png = context.page().screenshot(fullPage);
        return ActionResult.success(png, startedAt, Instant.now(), 1, Map.<String, Object>of("bytes", (long) png.length));
    }
}
