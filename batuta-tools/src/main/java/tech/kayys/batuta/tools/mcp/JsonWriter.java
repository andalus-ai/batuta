package tech.kayys.batuta.tools.mcp;

/**
 * A tiny, write-only JSON string-escaping helper used only by
 * {@link McpToolDescriptorGenerator} to build JSON Schema text.
 *
 * <p>
 * This deliberately duplicates the handful of lines a full JSON writer
 * needs for string escaping rather than depending on
 * {@code batuta-rustwright}'s {@code Json} codec: {@code tools}
 * is a provider-agnostic module and must not depend on any specific
 * provider module. If a third module ends up needing the same handful of
 * lines, that's the signal to extract a shared micro-module rather than
 * duplicate a third time.
 */
final class JsonWriter {

    private JsonWriter() {
    }

    static String escape(String value) {
        StringBuilder sb = new StringBuilder(value.length() + 2);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }

    static String quoted(String value) {
        return "\"" + escape(value) + "\"";
    }
}
