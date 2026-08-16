package tech.kayys.batuta.api.action;

import tech.kayys.batuta.api.error.BrowserErrorDetail;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The structured outcome of executing a single {@link BrowserAction}.
 * Every action returns one of these rather than throwing for expected,
 * "the operation completed but did not succeed" outcomes; unexpected
 * failures still surface as a {@code BrowserException} which the
 * executor converts into a failed {@code ActionResult} via
 * {@link #failure}.
 *
 * @param <R>        the action's result payload type
 * @param success    whether the action completed successfully
 * @param value      the action's result payload, {@code null} on failure or for
 *                   actions with no payload
 * @param startedAt  when execution began
 * @param finishedAt when execution ended
 * @param attempt    which attempt (1-based) produced this result
 * @param error      structured error detail, present iff {@code success} is
 *                   {@code false}
 * @param metrics    free-form execution metrics (e.g. bytes transferred,
 *                   elements matched)
 */
public record ActionResult<R>(
        boolean success,
        R value,
        Instant startedAt,
        Instant finishedAt,
        int attempt,
        Optional<BrowserErrorDetail> error,
        Map<String, Object> metrics) {

    public ActionResult {
        Objects.requireNonNull(startedAt, "startedAt must not be null");
        Objects.requireNonNull(finishedAt, "finishedAt must not be null");
        if (attempt < 1) {
            throw new IllegalArgumentException("attempt must be >= 1, was " + attempt);
        }
        error = error == null ? Optional.empty() : error;
        metrics = metrics == null ? Map.of() : Map.copyOf(metrics);
        if (success && error.isPresent()) {
            throw new IllegalArgumentException("a successful result must not carry an error detail");
        }
        if (!success && error.isEmpty()) {
            throw new IllegalArgumentException("a failed result must carry an error detail");
        }
    }

    /** @return wall-clock duration of this attempt. */
    public Duration duration() {
        return Duration.between(startedAt, finishedAt);
    }

    public static <R> ActionResult<R> success(R value, Instant startedAt, Instant finishedAt, int attempt) {
        return new ActionResult<>(true, value, startedAt, finishedAt, attempt, Optional.empty(), Map.of());
    }

    public static <R> ActionResult<R> success(R value, Instant startedAt, Instant finishedAt, int attempt,
            Map<String, Object> metrics) {
        return new ActionResult<>(true, value, startedAt, finishedAt, attempt, Optional.empty(), metrics);
    }

    public static <R> ActionResult<R> failure(BrowserErrorDetail error, Instant startedAt, Instant finishedAt,
            int attempt) {
        return new ActionResult<>(false, null, startedAt, finishedAt, attempt, Optional.of(error), Map.of());
    }
}
