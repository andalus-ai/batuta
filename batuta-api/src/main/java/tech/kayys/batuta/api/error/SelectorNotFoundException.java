package tech.kayys.batuta.api.error;

/**
 * Raised when an action's target selector matches zero elements
 * ({@link BrowserErrorCode#SELECTOR_NOT_FOUND}) or more elements than
 * expected ({@link BrowserErrorCode#SELECTOR_AMBIGUOUS}). The planner
 * typically reacts to this by attempting selector repair or replanning
 * rather than blindly retrying.
 */
public final class SelectorNotFoundException extends BrowserException {

    private static final long serialVersionUID = 1L;

    private final String selector;
    private final int matchCount;

    private SelectorNotFoundException(BrowserErrorCode code, String selector, int matchCount, String message) {
        super(code, message, false, null);
        this.selector = selector;
        this.matchCount = matchCount;
    }

    public String selector() {
        return selector;
    }

    /**
     * @return number of elements the selector actually matched (0 for not-found).
     */
    public int matchCount() {
        return matchCount;
    }

    public static SelectorNotFoundException notFound(String selector) {
        return new SelectorNotFoundException(
                BrowserErrorCode.SELECTOR_NOT_FOUND,
                selector,
                0,
                "No element matched selector: " + selector);
    }

    public static SelectorNotFoundException ambiguous(String selector, int matchCount) {
        return new SelectorNotFoundException(
                BrowserErrorCode.SELECTOR_AMBIGUOUS,
                selector,
                matchCount,
                "Selector matched " + matchCount + " elements, expected exactly one: " + selector);
    }
}
