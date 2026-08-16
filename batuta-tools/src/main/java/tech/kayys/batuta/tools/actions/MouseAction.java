package tech.kayys.batuta.tools.actions;

import tech.kayys.batuta.api.action.ActionContext;
import tech.kayys.batuta.api.action.ActionMetadata;
import tech.kayys.batuta.api.action.ActionParameter;
import tech.kayys.batuta.api.action.ActionResult;
import tech.kayys.batuta.api.action.ActionType;
import tech.kayys.batuta.api.action.BrowserAction;
import tech.kayys.batuta.api.action.ParameterType;
import tech.kayys.batuta.api.error.BrowserActionException;

import java.time.Duration;
import java.util.List;

/**
 * Raw coordinate-level mouse control (move/click at an {@code (x, y)}
 * viewport position, as opposed to selector-based {@link ClickAction}).
 *
 * <p>
 * <b>Not yet implemented.</b> {@code BrowserPage} exposes only
 * selector-based interaction today (see that interface's javadoc); no
 * provider's {@code PageEngine} implementation has a coordinate-level
 * mouse method wired up (see {@code batuta-rustwright}'s
 * PROTOCOL.md, "Not yet implemented"). This class exists so the
 * {@link ActionType#MOUSE} slot in the action inventory is represented
 * and its MCP tool descriptor can still be generated/discovered, but
 * {@link #execute} always fails with a clear, structured error rather
 * than silently degrading to a selector-based click.
 */
public final class MouseAction implements BrowserAction<Void> {

    public static final ActionMetadata METADATA = new ActionMetadata(
            ActionType.MOUSE,
            "Move or click the mouse at raw viewport coordinates. Not yet implemented by any provider.",
            List.of(
                    new ActionParameter("x", ParameterType.NUMBER, true, "Viewport X coordinate."),
                    new ActionParameter("y", ParameterType.NUMBER, true, "Viewport Y coordinate.")),
            Duration.ofSeconds(30),
            null,
            "browser.mouse");

    private final double x;
    private final double y;

    public MouseAction(double x, double y) {
        this.x = x;
        this.y = y;
    }

    @Override
    public ActionType type() {
        return ActionType.MOUSE;
    }

    @Override
    public ActionMetadata metadata() {
        return METADATA;
    }

    @Override
    public void validate(ActionContext context) {
        // no parameter validation needed beyond what the constructor already guarantees
    }

    @Override
    public ActionResult<Void> execute(ActionContext context) {
        throw BrowserActionException.notSupported(ActionType.MOUSE,
                "no provider currently implements coordinate-level mouse control "
                        + "(requested position: " + x + "," + y
                        + "); use ClickAction/HoverAction with a selector instead");
    }
}
