package tech.kayys.batuta.api.action;

import tech.kayys.batuta.api.id.ActionId;
import tech.kayys.batuta.api.id.TenantId;
import tech.kayys.batuta.api.session.BrowserPage;
import tech.kayys.batuta.api.session.BrowserSession;

import java.util.Map;

/**
 * Everything a {@link BrowserAction} needs to validate and execute
 * itself, threaded through by the executor. Deliberately does not
 * expose the raw provider (e.g. Playwright) API — actions interact with
 * the browser only through {@link BrowserSession} / {@link BrowserPage}.
 */
public interface ActionContext {

    /**
     * @return a correlation id unique to this single action invocation, used for
     *         audit logging, metrics, and tracing.
     */
    ActionId actionId();

    /**
     * @return the tenant on whose behalf this action executes; used for security
     *         and audit checks.
     */
    TenantId tenantId();

    /** @return the session this action executes against. */
    BrowserSession session();

    /**
     * @return the page this action should target. Usually
     *         {@code session().currentPage()}, but may differ for actions
     *         that operate on a specific, non-foreground tab.
     */
    BrowserPage page();

    /**
     * @return mutable, execution-scoped variables shared across the
     *         action sequence within one executor run (e.g. a value
     *         extracted by one action and consumed by a later one).
     *         Distinct from {@code BrowserSession.variables()}, which
     *         persists for the whole session rather than one run.
     */
    Map<String, Object> variables();
}
