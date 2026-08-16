package tech.kayys.batuta.api.error;

import tech.kayys.batuta.api.action.ActionType;

/**
 * Raised when a {@code BrowserAction} fails validation or execution for
 * reasons not covered by a more specific exception (navigation, timeout,
 * selector, security, provider).
 */
public final class BrowserActionException extends BrowserException {

    private static final long serialVersionUID = 1L;

    private final ActionType actionType;

    private BrowserActionException(BrowserErrorCode errorCode, ActionType actionType, String message,
            boolean retryable, Throwable cause) {
        super(errorCode, message, retryable, cause);
        this.actionType = actionType;
    }

    public ActionType actionType() {
        return actionType;
    }

    public static BrowserActionException validationFailed(ActionType actionType, String reason) {
        return new BrowserActionException(
                BrowserErrorCode.ACTION_VALIDATION_FAILED,
                actionType,
                "Validation failed for action " + actionType + ": " + reason,
                false,
                null);
    }

    public static BrowserActionException executionFailed(ActionType actionType, String reason, Throwable cause) {
        return new BrowserActionException(
                BrowserErrorCode.ACTION_EXECUTION_FAILED,
                actionType,
                "Execution failed for action " + actionType + ": " + reason,
                true,
                cause);
    }

    public static BrowserActionException notSupported(ActionType actionType, String providerName) {
        return new BrowserActionException(
                BrowserErrorCode.ACTION_NOT_SUPPORTED,
                actionType,
                "Action " + actionType + " is not supported by provider: " + providerName,
                false,
                null);
    }
}
