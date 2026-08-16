package tech.kayys.batuta.api.error;

/**
 * Stable, machine-readable error codes surfaced on {@link BrowserException}.
 * Callers (planner, executor, MCP tool layer) should branch on this code
 * rather than on exception class or message text, since messages are
 * free-form and may change.
 */
public enum BrowserErrorCode {
    SESSION_NOT_FOUND,
    SESSION_EXPIRED,
    SESSION_CREATION_FAILED,
    CONTEXT_CLOSED,
    PAGE_CLOSED,
    NO_ACTIVE_PAGE,
    NAVIGATION_FAILED,
    NAVIGATION_TIMEOUT,
    SELECTOR_NOT_FOUND,
    SELECTOR_AMBIGUOUS,
    ACTION_TIMEOUT,
    ACTION_VALIDATION_FAILED,
    ACTION_EXECUTION_FAILED,
    ACTION_NOT_SUPPORTED,
    DOWNLOAD_FAILED,
    UPLOAD_FAILED,
    JAVASCRIPT_EVALUATION_FAILED,
    PROVIDER_UNAVAILABLE,
    PROVIDER_CAPABILITY_MISSING,
    DOMAIN_NOT_ALLOWED,
    PERMISSION_DENIED,
    TENANT_ISOLATION_VIOLATION,
    RATE_LIMITED,
    UNKNOWN
}
