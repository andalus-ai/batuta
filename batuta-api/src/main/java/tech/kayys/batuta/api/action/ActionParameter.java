package tech.kayys.batuta.api.action;

import java.util.Objects;

/**
 * Describes a single input parameter of a {@link BrowserAction}, used to
 * generate MCP tool JSON schemas and input DTOs.
 *
 * @param name        parameter name, e.g. {@code "selector"}
 * @param type        JSON-schema-compatible type
 * @param required    whether the parameter must be supplied
 * @param description human-readable description shown to the planner/LLM
 */
public record ActionParameter(String name, ParameterType type, boolean required, String description) {

    public ActionParameter {
        Objects.requireNonNull(name, "name must not be null");
        if (name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        Objects.requireNonNull(type, "type must not be null");
        description = description == null ? "" : description;
    }
}
