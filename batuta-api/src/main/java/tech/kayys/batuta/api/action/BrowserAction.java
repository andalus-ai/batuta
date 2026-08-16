package tech.kayys.batuta.api.action;

import tech.kayys.batuta.api.error.BrowserException;

import java.time.Duration;

/**
 * A single, self-contained browser operation (navigate, click, type,
 * extract, screenshot, ...). Implementations live in
 * {@code batuta-tools}, one per {@link ActionType}, and are
 * plain, stateless (or parameter-holding) classes — there is no
 * inheritance hierarchy beyond this interface, per the platform's
 * composition-over-inheritance rule.
 *
 * <h2>What this interface owns vs. what the executor owns</h2>
 * {@link #validate}, {@link #execute}, {@link #timeout}, {@link #retryPolicy},
 * and {@link #rollback} are the action's own responsibility. Audit
 * logging, metrics emission, and event publishing are cross-cutting
 * concerns applied uniformly by {@code BrowserExecutor} as a decorator
 * around every action, so individual actions do not implement them
 * directly — this keeps each action focused on one browser operation.
 *
 * @param <R> the type of value produced by a successful execution
 */
public interface BrowserAction<R> {

    /** @return the type of this action. */
    ActionType type();

    /**
     * @return the static descriptor (parameters, defaults, MCP tool name) for this
     *         action's type.
     */
    ActionMetadata metadata();

    /**
     * Validates that this action can legally run against the given
     * context (e.g. required parameters are present, selector syntax is
     * well-formed, the target domain is allow-listed) before any
     * browser interaction happens.
     *
     * @throws BrowserException a subtype such as
     *                          {@code BrowserActionException.validationFailed} if
     *                          validation fails
     */
    void validate(ActionContext context);

    /**
     * Executes this action against the given context. Implementations
     * should throw a {@link BrowserException} for failures rather than
     * returning a failed {@link ActionResult} directly — the executor is
     * responsible for catching the exception and constructing the
     * failed result, so that this path is identical for every action.
     *
     * @return the result of a successful execution
     * @throws BrowserException on failure
     */
    ActionResult<R> execute(ActionContext context);

    /**
     * @return the timeout applied to this specific invocation. Defaults
     *         to {@code metadata().defaultTimeout()}; actions may
     *         override to reflect a caller-supplied timeout.
     */
    default Duration timeout() {
        return metadata().defaultTimeout();
    }

    /**
     * @return the retry policy applied to this specific invocation.
     *         Defaults to {@code metadata().defaultRetryPolicy()}.
     */
    default RetryPolicy retryPolicy() {
        return metadata().defaultRetryPolicy();
    }

    /**
     * @return {@code true} if this action supports meaningful rollback
     *         (e.g. {@code CookieAction} clearing a cookie it set,
     *         {@code UploadAction} clearing a file input). Most browser
     *         actions (click, navigate) are not meaningfully reversible
     *         and leave this {@code false}.
     */
    default boolean supportsRollback() {
        return false;
    }

    /**
     * Attempts to undo the effect of a previously executed action. Only
     * called by the executor when {@link #supportsRollback()} is
     * {@code true} and a later action in the same sequence failed.
     * No-op by default.
     */
    default void rollback(ActionContext context) {
        // no-op: most browser actions are not meaningfully reversible
    }
}
