package tech.kayys.batuta.api.error;

import java.util.Objects;

/**
 * Root of the Browser Agent exception hierarchy. Sealed so that every
 * possible failure mode is enumerable at compile time by callers using
 * pattern-matching {@code switch}, and so that adding a new category is
 * a deliberate, reviewed decision rather than an accidental subclass
 * appearing in an unrelated module.
 *
 * <p>
 * Every subclass carries a stable {@link BrowserErrorCode} (for
 * programmatic handling) and a {@link #retryable()} flag (consulted by
 * {@code RetryPolicy} in the action framework).
 */
public sealed abstract class BrowserException extends RuntimeException permits
        BrowserSessionException,
        BrowserActionException,
        BrowserNavigationException,
        SelectorNotFoundException,
        BrowserTimeoutException,
        BrowserSecurityException,
        BrowserProviderException {

    private static final long serialVersionUID = 1L;

    private final BrowserErrorCode errorCode;
    private final boolean retryable;

    protected BrowserException(BrowserErrorCode errorCode, String message, boolean retryable) {
        this(errorCode, message, retryable, null);
    }

    protected BrowserException(BrowserErrorCode errorCode, String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.errorCode = Objects.requireNonNull(errorCode, "errorCode must not be null");
        this.retryable = retryable;
    }

    public final BrowserErrorCode errorCode() {
        return errorCode;
    }

    /**
     * @return {@code true} if the operation that raised this exception may
     *         succeed if retried unchanged (e.g. a transient timeout),
     *         {@code false} if retrying without changing something first
     *         (selector, credentials, permissions) is pointless.
     */
    public final boolean retryable() {
        return retryable;
    }

    /**
     * Converts this exception into a plain, serializable {@link BrowserErrorDetail}
     * suitable for inclusion in an {@code ActionResult} or MCP tool error payload.
     */
    public BrowserErrorDetail toErrorDetail() {
        return new BrowserErrorDetail(errorCode, getMessage(), retryable);
    }
}
