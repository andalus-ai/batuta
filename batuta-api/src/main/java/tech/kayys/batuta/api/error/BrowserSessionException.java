package tech.kayys.batuta.api.error;

import tech.kayys.batuta.api.id.SessionId;

/**
 * Raised for failures related to acquiring, locating, or maintaining a
 * {@code BrowserSession}: not found, expired, or creation failure.
 */
public final class BrowserSessionException extends BrowserException {

    private static final long serialVersionUID = 1L;

    private BrowserSessionException(BrowserErrorCode errorCode, String message, boolean retryable, Throwable cause) {
        super(errorCode, message, retryable, cause);
    }

    public static BrowserSessionException notFound(SessionId sessionId) {
        return new BrowserSessionException(
                BrowserErrorCode.SESSION_NOT_FOUND,
                "No active session found for id: " + sessionId,
                false,
                null);
    }

    public static BrowserSessionException expired(SessionId sessionId) {
        return new BrowserSessionException(
                BrowserErrorCode.SESSION_EXPIRED,
                "Session expired: " + sessionId,
                false,
                null);
    }

    public static BrowserSessionException creationFailed(String reason, Throwable cause) {
        return new BrowserSessionException(
                BrowserErrorCode.SESSION_CREATION_FAILED,
                "Failed to create browser session: " + reason,
                true,
                cause);
    }

    public static BrowserSessionException noActivePage(SessionId sessionId) {
        return new BrowserSessionException(
                BrowserErrorCode.NO_ACTIVE_PAGE,
                "No active page found for session: " + sessionId,
                false,
                null);
    }

    public static BrowserSessionException contextClosed(tech.kayys.batuta.api.id.ContextId contextId, Throwable cause) {
        return new BrowserSessionException(
                BrowserErrorCode.CONTEXT_CLOSED,
                "Context closed: " + contextId.value(),
                false,
                cause);
    }

    public static BrowserSessionException pageClosed(tech.kayys.batuta.api.id.PageId pageId, Throwable cause) {
        return new BrowserSessionException(
                BrowserErrorCode.PAGE_CLOSED,
                "Page closed: " + pageId.value(),
                false,
                cause);
    }
}
