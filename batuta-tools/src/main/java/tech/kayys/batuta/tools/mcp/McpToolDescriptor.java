package tech.kayys.batuta.tools.mcp;

import java.util.Objects;

/**
 * A generated MCP tool descriptor: the shape an MCP client needs to
 * discover and call one {@code BrowserAction} as a tool. {@code name}
 * and {@code description} come straight from the action's
 * {@code ActionMetadata}; {@code inputSchemaJson} is a JSON Schema
 * (draft-2020-12-shaped) object built from its {@code ActionParameter}s.
 *
 * @param name            the MCP tool name, e.g. {@code "browser.click"}
 * @param description     human-readable description shown to the calling model
 * @param inputSchemaJson a JSON Schema object (as a JSON string) describing the tool's parameters
 */
public record McpToolDescriptor(String name, String description, String inputSchemaJson) {

    public McpToolDescriptor {
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(description, "description must not be null");
        Objects.requireNonNull(inputSchemaJson, "inputSchemaJson must not be null");
    }
}
