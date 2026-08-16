package tech.kayys.batuta.tools.actions;

import tech.kayys.batuta.api.action.ActionContext;
import tech.kayys.batuta.api.action.ActionMetadata;
import tech.kayys.batuta.api.action.ActionParameter;
import tech.kayys.batuta.api.action.ActionResult;
import tech.kayys.batuta.api.action.ActionType;
import tech.kayys.batuta.api.action.BrowserAction;
import tech.kayys.batuta.api.action.ParameterType;
import tech.kayys.batuta.api.error.BrowserActionException;
import tech.kayys.batuta.api.id.UploadId;
import tech.kayys.batuta.api.session.UploadInfo;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Sets the file(s) for the file input matching {@link #selector}. Backs
 * the {@code browser.upload} MCP tool.
 *
 * <p>
 * Returns one {@link UploadInfo} per file. Persisting these into
 * {@code BrowserSession.uploads()} is the executor's responsibility (see
 * {@code batuta-executor}'s design), not this action's -- actions
 * compute values, the executor is what mutates session-level history.
 */
public final class UploadAction implements BrowserAction<List<UploadInfo>> {

    public static final ActionMetadata METADATA = new ActionMetadata(
            ActionType.UPLOAD,
            "Set one or more files on a file input.",
            List.of(
                    new ActionParameter("selector", ParameterType.STRING, true,
                            "CSS selector of the target file input."),
                    new ActionParameter("filePaths", ParameterType.ARRAY, true,
                            "Absolute local paths of the file(s) to upload."),
                    new ActionParameter("timeoutMs", ParameterType.NUMBER, false,
                            "Maximum time to wait for the element to become actionable, in milliseconds.")),
            Duration.ofSeconds(30),
            null,
            "browser.upload");

    private final String selector;
    private final List<Path> filePaths;
    private final Duration timeout;

    public UploadAction(String selector, List<Path> filePaths, Duration timeout) {
        this.selector = Objects.requireNonNull(selector, "selector must not be null");
        this.filePaths = List.copyOf(Objects.requireNonNull(filePaths, "filePaths must not be null"));
        this.timeout = timeout == null ? METADATA.defaultTimeout() : timeout;
    }

    @Override
    public ActionType type() {
        return ActionType.UPLOAD;
    }

    @Override
    public ActionMetadata metadata() {
        return METADATA;
    }

    @Override
    public void validate(ActionContext context) {
        if (selector.isBlank()) {
            throw BrowserActionException.validationFailed(ActionType.UPLOAD, "selector must not be blank");
        }
        if (filePaths.isEmpty()) {
            throw BrowserActionException.validationFailed(ActionType.UPLOAD, "filePaths must not be empty");
        }
    }

    @Override
    public ActionResult<List<UploadInfo>> execute(ActionContext context) {
        Instant startedAt = Instant.now();
        context.page().setInputFiles(selector, filePaths, timeout);
        Instant uploadedAt = Instant.now();
        List<UploadInfo> uploads = filePaths.stream()
                .map(path -> new UploadInfo(UploadId.newId(), path, selector, uploadedAt))
                .toList();
        return ActionResult.success(uploads, startedAt, Instant.now(), 1);
    }

    @Override
    public Duration timeout() {
        return timeout;
    }
}
