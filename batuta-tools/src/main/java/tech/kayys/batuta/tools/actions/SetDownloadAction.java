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

/**
 * Configures the browser download directory for subsequent downloads.
 * Backs the {@code browser.setDownload} MCP tool.
 *
 * <p>This class exists <em>only</em> to provide {@link ActionMetadata} for MCP
 * tool schema generation. Actual execution is handled by {@code EmbeddedMcpClient}.
 */
public final class SetDownloadAction implements BrowserAction<Void> {

    public static final ActionMetadata METADATA = new ActionMetadata(
            ActionType.DOWNLOAD,
            "Configure the browser to save all subsequent downloads to a directory. After"
                    + " calling this, trigger the download (e.g. click a link), and the file"
                    + " will be saved to the specified directory.",
            List.of(
                    new ActionParameter("dir", ParameterType.STRING, true,
                            "Absolute path to the directory where downloaded files will be saved.")),
            Duration.ofSeconds(10),
            null,
            "browser.setDownload");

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
        // no-op — schema-only class
    }

    @Override
    public ActionResult<Void> execute(ActionContext context) {
        throw new UnsupportedOperationException("use EmbeddedMcpClient directly");
    }
}
