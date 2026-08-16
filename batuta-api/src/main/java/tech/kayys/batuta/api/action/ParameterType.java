package tech.kayys.batuta.api.action;

/**
 * JSON-schema-compatible primitive type of an {@link ActionParameter},
 * used when generating MCP tool descriptors and input DTOs in
 * {@code batuta-tools}.
 */
public enum ParameterType {
    STRING,
    NUMBER,
    BOOLEAN,
    OBJECT,
    ARRAY
}
