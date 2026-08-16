package tech.kayys.batuta.chromium.cdp.json;

/**
 * Raised by {@link Json} on malformed input. Distinct from
 * {@link tech.kayys.batuta.api.error.BrowserException} since this is a
 * protocol/framing bug (should never happen against a correctly-behaving
 * Chromium DevTools endpoint), not a browser-domain failure.
 */
public final class JsonException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public JsonException(String message) {
        super(message);
    }
}
