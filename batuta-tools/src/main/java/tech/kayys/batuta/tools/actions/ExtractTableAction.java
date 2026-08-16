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
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Extracts the rows and cells of an HTML {@code <table>} matching
 * {@link #selector} as text, one {@code List<String>} per row. Backs the
 * {@code browser.extract} family alongside {@link ExtractTextAction} (a
 * distinct MCP tool, {@code browser.extractTable}, since the shapes of
 * their results differ).
 *
 * <p>Implemented via {@code BrowserPage.evaluate()} rather than a
 * dedicated engine method: table extraction is a DOM-structure query, not
 * an actionability-sensitive interaction like click/fill, so there is no
 * fidelity lost going through JavaScript here (unlike, say, dispatching
 * synthetic click events, which Rustwright's trusted-input design
 * specifically avoids).
 */
public final class ExtractTableAction implements BrowserAction<List<List<String>>> {

    public static final ActionMetadata METADATA = new ActionMetadata(
            ActionType.EXTRACT_TABLE,
            "Extract an HTML table's rows and cells as text.",
            List.of(new ActionParameter("selector", ParameterType.STRING, true,
                    "CSS selector of the target <table> element.")),
            Duration.ofSeconds(30),
            null,
            "browser.extractTable");

    private final String selector;

    public ExtractTableAction(String selector) {
        this.selector = Objects.requireNonNull(selector, "selector must not be null");
    }

    @Override
    public ActionType type() {
        return ActionType.EXTRACT_TABLE;
    }

    @Override
    public ActionMetadata metadata() {
        return METADATA;
    }

    @Override
    public void validate(ActionContext context) {
        if (selector.isBlank()) {
            throw BrowserActionException.validationFailed(ActionType.EXTRACT_TABLE, "selector must not be blank");
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public ActionResult<List<List<String>>> execute(ActionContext context) {
        Instant startedAt = Instant.now();
        String script = """
                (() => {
                  const table = document.querySelector(%s);
                  if (!table) return [];
                  return Array.from(table.querySelectorAll('tr')).map(row =>
                    Array.from(row.querySelectorAll('th,td')).map(cell => cell.innerText)
                  );
                })()
                """.formatted(jsStringLiteral(selector));

        Object rawRows = context.page().evaluate(script, List.class);
        List<List<String>> rows = ((List<?>) rawRows).stream()
                .map(row -> ((List<?>) row).stream().map(String::valueOf).toList())
                .toList();
        return ActionResult.success(rows, startedAt, Instant.now(), 1);
    }

    /**
     * Renders {@code value} as a JSON/JS string literal so it can be
     * safely embedded in the generated script above, regardless of what
     * quote characters or backslashes the selector itself contains.
     */
    private static String jsStringLiteral(String value) {
        StringBuilder sb = new StringBuilder(value.length() + 2);
        sb.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                default -> sb.append(c);
            }
        }
        sb.append('"');
        return sb.toString();
    }
}
