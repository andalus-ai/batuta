package tech.kayys.batuta.api.error;

/**
 * Raised when navigating to a URL fails (DNS failure, connection refused,
 * non-2xx response the caller asked to treat as fatal, navigation aborted).
 * Timeouts specifically use {@link BrowserTimeoutException} instead.
 */
public final class BrowserNavigationException extends BrowserException {

    private static final long serialVersionUID = 1L;

    private final String url;

    private BrowserNavigationException(String url, String message, boolean retryable, Throwable cause) {
        super(BrowserErrorCode.NAVIGATION_FAILED, message, retryable, cause);
        this.url = url;
    }

    public String url() {
        return url;
    }

    public static BrowserNavigationException of(String url, String reason, Throwable cause) {
        return new BrowserNavigationException(url, "Navigation to " + url + " failed: " + reason, true, cause);
    }
}
