package tech.kayys.batuta.api.observation;

import tech.kayys.batuta.api.session.BrowserPage;

/**
 * A single, pluggable source of page observations (DOM, accessibility
 * tree, screenshot, vision model, OCR, markdown export, network,
 * console). Implementations live in {@code batuta-observation};
 * multiple providers of different types (or even the same type from
 * different backends) can be registered simultaneously and are selected
 * by {@link #type()} at the call site or by the planner.
 *
 * @param <T> the payload type this provider produces, matching
 *            {@code Observation<T>}
 */
public interface ObservationProvider<T> {

    /** @return which observation mode this provider implements. */
    ObservationType type();

    /**
     * @return {@code true} if this provider is able to observe the given
     *         page right now (e.g. a vision provider might report
     *         {@code false} if no vision model is configured for the tenant).
     */
    boolean supports(BrowserPage page);

    /**
     * Captures a single observation of the given page.
     *
     * @throws tech.kayys.batuta.api.error.BrowserException if capture fails
     */
    Observation<T> observe(BrowserPage page);
}
