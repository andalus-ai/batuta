package tech.kayys.batuta.api.observation;

/**
 * The mode by which page state was captured. Multiple
 * {@link ObservationProvider}s may run per planner cycle; the planner
 * chooses which observation(s) to consult based on the task at hand.
 */
public enum ObservationType {
    DOM,
    ACCESSIBILITY_TREE,
    SCREENSHOT,
    VISION,
    OCR,
    MARKDOWN,
    NETWORK,
    CONSOLE
}
