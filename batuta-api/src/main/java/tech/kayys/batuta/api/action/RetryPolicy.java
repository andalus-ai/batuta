package tech.kayys.batuta.api.action;

import tech.kayys.batuta.api.error.BrowserErrorCode;

import java.time.Duration;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * Retry behavior for a {@link BrowserAction}. The executor consults this
 * after catching a {@code BrowserException}: it retries only if the
 * exception's {@code errorCode} is in {@link #retryableErrorCodes()} (or
 * the set is empty, meaning "defer to the exception's own retryable
 * flag") and {@link #maxAttempts()} has not been exhausted.
 *
 * @param maxAttempts         total attempts including the first, must be &gt;=
 *                            1
 * @param initialBackoff      delay before the first retry
 * @param backoffMultiplier   multiplier applied to the backoff after each retry
 *                            (exponential backoff)
 * @param maxBackoff          upper bound on the computed backoff delay
 * @param retryableErrorCodes explicit set of error codes eligible for retry;
 *                            empty means "use the exception's own retryable()
 *                            flag"
 */
public record RetryPolicy(
        int maxAttempts,
        Duration initialBackoff,
        double backoffMultiplier,
        Duration maxBackoff,
        Set<BrowserErrorCode> retryableErrorCodes) {

    public static final RetryPolicy NONE = new RetryPolicy(1, Duration.ZERO, 1.0, Duration.ZERO, Set.of());

    public static final RetryPolicy DEFAULT = new RetryPolicy(3, Duration.ofMillis(250), 2.0, Duration.ofSeconds(5),
            Set.of());

    public RetryPolicy {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts must be >= 1, was " + maxAttempts);
        }
        Objects.requireNonNull(initialBackoff, "initialBackoff must not be null");
        Objects.requireNonNull(maxBackoff, "maxBackoff must not be null");
        if (backoffMultiplier < 1.0) {
            throw new IllegalArgumentException("backoffMultiplier must be >= 1.0, was " + backoffMultiplier);
        }
        retryableErrorCodes = retryableErrorCodes == null || retryableErrorCodes.isEmpty()
                ? Set.of()
                : EnumSet.copyOf(retryableErrorCodes);
    }

    /**
     * @return backoff duration to wait before the given retry attempt (1-based,
     *         i.e. the delay before attempt 2)
     */
    public Duration backoffFor(int attemptNumber) {
        if (attemptNumber <= 1) {
            return Duration.ZERO;
        }
        double factor = Math.pow(backoffMultiplier, attemptNumber - 2);
        long millis = Math.min((long) (initialBackoff.toMillis() * factor), maxBackoff.toMillis());
        return Duration.ofMillis(millis);
    }
}
