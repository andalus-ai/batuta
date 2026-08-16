package tech.kayys.batuta.tools.actions;

import tech.kayys.batuta.api.action.ActionContext;
import tech.kayys.batuta.api.action.ActionMetadata;
import tech.kayys.batuta.api.action.ActionResult;
import tech.kayys.batuta.api.action.ActionType;
import tech.kayys.batuta.api.action.BrowserAction;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Renders the current page as a PDF. Backs the {@code browser.pdf} MCP tool.
 *
 * <p>Returns raw PDF bytes; persisting to {@code Wayang Artifact Storage}
 * is the executor's responsibility.
 */
public final class PdfAction implements BrowserAction<byte[]> {

    public static final ActionMetadata METADATA = new ActionMetadata(
            ActionType.PDF,
            "Render the current page as a PDF.",
            List.of(),
            Duration.ofSeconds(30),
            null,
            "browser.pdf");

    @Override
    public ActionType type() {
        return ActionType.PDF;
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
    public ActionResult<byte[]> execute(ActionContext context) {
        Instant startedAt = Instant.now();
        byte[] pdf = context.page().pdf();
        return ActionResult.success(pdf, startedAt, Instant.now(), 1, Map.<String, Object>of("bytes", (long) pdf.length));
    }
}
