package tech.kayys.batuta.api.error;

/**
 * Raised when an operation is blocked by a security policy: a domain not
 * present on the tenant's allow list, a missing permission grant, or an
 * attempted cross-tenant access. Never retryable without an operator or
 * policy change, so always {@link #retryable()} {@code false}.
 */
public final class BrowserSecurityException extends BrowserException {

    private static final long serialVersionUID = 1L;

    private BrowserSecurityException(BrowserErrorCode code, String message) {
        super(code, message, false, null);
    }

    public static BrowserSecurityException domainNotAllowed(String domain) {
        return new BrowserSecurityException(
                BrowserErrorCode.DOMAIN_NOT_ALLOWED,
                "Domain is not on the tenant allow list: " + domain);
    }

    public static BrowserSecurityException permissionDenied(String operation) {
        return new BrowserSecurityException(
                BrowserErrorCode.PERMISSION_DENIED,
                "Permission denied for operation: " + operation);
    }

    public static BrowserSecurityException tenantIsolationViolation(String detail) {
        return new BrowserSecurityException(
                BrowserErrorCode.TENANT_ISOLATION_VIOLATION,
                "Tenant isolation violation: " + detail);
    }
}
