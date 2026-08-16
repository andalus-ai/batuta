package tech.kayys.batuta.tools.fakes;

import tech.kayys.batuta.api.action.ActionContext;
import tech.kayys.batuta.api.id.ActionId;
import tech.kayys.batuta.api.id.TenantId;
import tech.kayys.batuta.api.session.BrowserPage;
import tech.kayys.batuta.api.session.BrowserSession;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory fake {@link ActionContext} test double, backed by a
 * {@link FakeBrowserSession}.
 */
public final class FakeActionContext implements ActionContext {

    private final ActionId actionId = ActionId.newId();
    private final FakeBrowserSession session;
    private final Map<String, Object> variables = new ConcurrentHashMap<>();

    public FakeActionContext() {
        this(new FakeBrowserSession());
    }

    public FakeActionContext(FakeBrowserSession session) {
        this.session = session;
    }

    @Override
    public ActionId actionId() {
        return actionId;
    }

    @Override
    public TenantId tenantId() {
        return session.tenantId();
    }

    @Override
    public BrowserSession session() {
        return session;
    }

    @Override
    public BrowserPage page() {
        return session.currentPage();
    }

    @Override
    public Map<String, Object> variables() {
        return variables;
    }

    public FakeBrowserPage fakePage() {
        return (FakeBrowserPage) page();
    }
}
