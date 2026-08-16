package tech.kayys.batuta.api.error;

/**
 * Raised when the underlying browser provider/plugin (Playwright,
 * Selenium, a remote provider, ...) is unavailable, or when the selected
 * provider does not declare a capability the request requires.
 */
public final class BrowserProviderException extends BrowserException {

    private static final long serialVersionUID = 1L;

    private final String providerName;

    private BrowserProviderException(BrowserErrorCode code, String providerName, String message,
            boolean retryable, Throwable cause) {
        super(code, message, retryable, cause);
        this.providerName = providerName;
    }

    public String providerName() {
        return providerName;
    }

    public static BrowserProviderException unavailable(String providerName, Throwable cause) {
        return new BrowserProviderException(
                BrowserErrorCode.PROVIDER_UNAVAILABLE,
                providerName,
                "Browser provider is unavailable: " + providerName,
                true,
                cause);
    }

    public static BrowserProviderException unavailable(String providerName, String message) {
        return new BrowserProviderException(
                BrowserErrorCode.PROVIDER_UNAVAILABLE,
                providerName,
                message,
                true,
                null);
    }

    public static BrowserProviderException unavailable(String providerName, String message, Throwable cause) {
        return new BrowserProviderException(
                BrowserErrorCode.PROVIDER_UNAVAILABLE,
                providerName,
                message,
                true,
                cause);
    }

    public static BrowserProviderException capabilityMissing(String providerName, String capability) {
        return new BrowserProviderException(
                BrowserErrorCode.PROVIDER_CAPABILITY_MISSING,
                providerName,
                "Provider " + providerName + " does not support required capability: " + capability,
                false,
                null);
    }
}
