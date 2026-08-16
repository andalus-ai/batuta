package tech.kayys.batuta.api.error;

import tech.kayys.batuta.api.id.SessionId;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BrowserExceptionTest {

    @Test
    void sessionNotFoundCarriesCorrectCodeAndIsNotRetryable() {
        BrowserSessionException ex = BrowserSessionException.notFound(new SessionId("s-1"));

        assertThat(ex.errorCode()).isEqualTo(BrowserErrorCode.SESSION_NOT_FOUND);
        assertThat(ex.retryable()).isFalse();
        assertThat(ex.getMessage()).contains("s-1");
    }

    @Test
    void sessionCreationFailedIsRetryableAndCarriesCause() {
        Throwable cause = new RuntimeException("connection refused");
        BrowserSessionException ex = BrowserSessionException.creationFailed("launch failed", cause);

        assertThat(ex.retryable()).isTrue();
        assertThat(ex.getCause()).isSameAs(cause);
    }

    @Test
    void toErrorDetailRoundTripsCodeMessageAndRetryable() {
        BrowserSessionException ex = BrowserSessionException.expired(new SessionId("s-2"));
        BrowserErrorDetail detail = ex.toErrorDetail();

        assertThat(detail.code()).isEqualTo(BrowserErrorCode.SESSION_EXPIRED);
        assertThat(detail.retryable()).isEqualTo(ex.retryable());
        assertThat(detail.message()).isEqualTo(ex.getMessage());
    }

    @Test
    void securityExceptionsAreNeverRetryable() {
        assertThat(BrowserSecurityException.domainNotAllowed("evil.example").retryable()).isFalse();
        assertThat(BrowserSecurityException.permissionDenied("geolocation").retryable()).isFalse();
        assertThat(BrowserSecurityException.tenantIsolationViolation("cross-tenant access").retryable()).isFalse();
    }

    @Test
    void selectorAmbiguousReportsMatchCount() {
        SelectorNotFoundException ex = SelectorNotFoundException.ambiguous("button.submit", 3);

        assertThat(ex.errorCode()).isEqualTo(BrowserErrorCode.SELECTOR_AMBIGUOUS);
        assertThat(ex.matchCount()).isEqualTo(3);
        assertThat(ex.selector()).isEqualTo("button.submit");
    }

    /**
     * Compile-time proof that {@link BrowserException} is sealed and
     * exhaustively handled: this switch has no default branch, so if a
     * new subtype is ever added without a corresponding case here, the
     * module fails to compile instead of silently falling through.
     */
    @Test
    void exhaustiveSwitchOverAllSubtypesCompilesAndRuns() {
        BrowserException ex = BrowserSessionException.notFound(new SessionId("s-3"));

        BrowserErrorCode code = switch (ex) {
            case BrowserSessionException e -> e.errorCode();
            case BrowserActionException e -> e.errorCode();
            case BrowserNavigationException e -> e.errorCode();
            case SelectorNotFoundException e -> e.errorCode();
            case BrowserTimeoutException e -> e.errorCode();
            case BrowserSecurityException e -> e.errorCode();
            case BrowserProviderException e -> e.errorCode();
        };

        assertThat(code).isEqualTo(BrowserErrorCode.SESSION_NOT_FOUND);
    }
}
