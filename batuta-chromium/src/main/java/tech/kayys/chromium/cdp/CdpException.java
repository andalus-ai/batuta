package tech.kayys.batuta.chromium.cdp;

/**
 * Raised when Chromium's DevTools endpoint answers a command with an
 * {@code "error"} object, e.g. {@code {"error":{"code":-32000,"message":
 * "No node found for given selector"}}}. Carries the raw CDP error code
 * and message so engine-layer code can classify failures (the JSON-RPC
 * style codes CDP uses are documented loosely and vary by domain, so
 * classification happens by method + message, not by code alone).
 */
public final class CdpException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String method;
    private final int code;

    public CdpException(String method, int code, String message) {
        super(method + " failed (code " + code + "): " + message);
        this.method = method;
        this.code = code;
    }

    public String method() {
        return method;
    }

    public int code() {
        return code;
    }
}
