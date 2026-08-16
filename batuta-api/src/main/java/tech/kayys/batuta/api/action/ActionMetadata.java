package tech.kayys.batuta.api.action;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

/**
 * Static, class-level descriptor of a {@link BrowserAction} implementation:
 * its type, human-readable description, parameter schema, and defaults.
 * {@code batuta-tools} uses this to generate MCP tool descriptors,
 * JSON schemas, and input/output DTOs without reflection.
 *
 * @param type               the action type this metadata describes
 * @param description        human-readable description, e.g. for an MCP tool
 *                           descriptor
 * @param parameters         ordered parameter schema
 * @param defaultTimeout     timeout applied when the caller does not override
 *                           it
 * @param defaultRetryPolicy retry policy applied when the caller does not
 *                           override it
 * @param mcpToolName        fully-qualified MCP tool name, e.g.
 *                           {@code "browser.click"}
 */
public record ActionMetadata(
        ActionType type,
        String description,
        List<ActionParameter> parameters,
        Duration defaultTimeout,
        RetryPolicy defaultRetryPolicy,
        String mcpToolName) {

    public ActionMetadata {
        Objects.requireNonNull(type, "type must not be null");
        description = description == null ? "" : description;
        parameters = parameters == null ? List.of() : List.copyOf(parameters);
        defaultTimeout = defaultTimeout == null ? Duration.ofSeconds(30) : defaultTimeout;
        defaultRetryPolicy = defaultRetryPolicy == null ? RetryPolicy.DEFAULT : defaultRetryPolicy;
        Objects.requireNonNull(mcpToolName, "mcpToolName must not be null");
        if (mcpToolName.isBlank()) {
            throw new IllegalArgumentException("mcpToolName must not be blank");
        }
    }
}
