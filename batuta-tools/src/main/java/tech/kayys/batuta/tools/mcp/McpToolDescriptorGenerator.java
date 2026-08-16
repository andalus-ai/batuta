package tech.kayys.batuta.tools.mcp;

import tech.kayys.batuta.api.action.ActionMetadata;
import tech.kayys.batuta.api.action.ActionParameter;
import tech.kayys.batuta.api.action.ParameterType;

import java.util.List;
import java.util.Objects;

/**
 * Builds {@link McpToolDescriptor}s (name, description, JSON Schema) from
 * a {@code BrowserAction}'s static {@link ActionMetadata}. This is the
 * "Generate MCP Tool descriptors. Generate JSON schemas." deliverable
 * from the platform's original design brief: every action class already
 * carries everything needed (see e.g. {@code ClickAction.METADATA}) and
 * this class does the mechanical translation to the wire format, once,
 * rather than each action hand-writing its own schema.
 */
public final class McpToolDescriptorGenerator {

    private McpToolDescriptorGenerator() {
    }

    public static McpToolDescriptor generate(ActionMetadata metadata) {
        Objects.requireNonNull(metadata, "metadata must not be null");
        return new McpToolDescriptor(metadata.mcpToolName(), metadata.description(), buildInputSchema(metadata.parameters()));
    }

    public static List<McpToolDescriptor> generateAll(List<ActionMetadata> allMetadata) {
        Objects.requireNonNull(allMetadata, "allMetadata must not be null");
        return allMetadata.stream().map(McpToolDescriptorGenerator::generate).toList();
    }

    private static String buildInputSchema(List<ActionParameter> parameters) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"type\":\"object\",\"properties\":{");

        boolean first = true;
        for (ActionParameter param : parameters) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            sb.append(JsonWriter.quoted(param.name())).append(':').append(propertySchema(param));
        }
        sb.append("}");

        List<String> required = parameters.stream().filter(ActionParameter::required).map(ActionParameter::name).toList();
        if (!required.isEmpty()) {
            sb.append(",\"required\":[");
            for (int i = 0; i < required.size(); i++) {
                if (i > 0) {
                    sb.append(',');
                }
                sb.append(JsonWriter.quoted(required.get(i)));
            }
            sb.append(']');
        }

        sb.append('}');
        return sb.toString();
    }

    private static String propertySchema(ActionParameter param) {
        return "{\"type\":" + JsonWriter.quoted(jsonSchemaType(param.type()))
                + ",\"description\":" + JsonWriter.quoted(param.description()) + "}";
    }

    private static String jsonSchemaType(ParameterType type) {
        return switch (type) {
            case STRING -> "string";
            case NUMBER -> "number";
            case BOOLEAN -> "boolean";
            case OBJECT -> "object";
            case ARRAY -> "array";
        };
    }
}
