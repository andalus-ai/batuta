package tech.kayys.batuta.api.error;

import java.time.Duration;

/**
 * Raised when an action or navigation does not complete within its
 * configured timeout. Always {@link #retryable()} {@code true} by
 * default since timeouts are frequently transient (slow network, slow
 * page), but callers with a bounded retry budget should still respect
 * {@code RetryPolicy.maxAttempts}.
 */
public final class BrowserTimeoutException extends BrowserException {

    private static final long serialVersionUID = 1L;

    private final Duration timeout;

    private BrowserTimeoutException(BrowserErrorCode code, Duration timeout, String message) {
        super(code, message, true, null);
        this.timeout = timeout;
    }

    public Duration timeout() {
        return timeout;
    }

    public static BrowserTimeoutException navigation(String url, Duration timeout) {
        return new BrowserTimeoutException(
                BrowserErrorCode.NAVIGATION_TIMEOUT,
                timeout,
                "Navigation to " + url + " timed out after " + timeout);
    }

    public static BrowserTimeoutException action(String actionDescription, Duration timeout) {
        return new BrowserTimeoutException(
                BrowserErrorCode.ACTION_TIMEOUT,
                timeout,
                "Action timed out after " + timeout + ": " + actionDescription);
    }
}
