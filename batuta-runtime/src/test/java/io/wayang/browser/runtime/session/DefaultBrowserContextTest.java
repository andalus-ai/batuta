package tech.kayys.batuta.runtime.session;

import tech.kayys.batuta.api.id.ContextId;
import tech.kayys.batuta.api.id.SessionId;
import tech.kayys.batuta.api.options.ViewportSize;
import tech.kayys.batuta.api.session.BrowserTab;
import tech.kayys.batuta.runtime.fakes.FakeContextEngine;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultBrowserContextTest {

    private DefaultBrowserContext newContext() {
        return new DefaultBrowserContext(
                ContextId.newId(), new SessionId("s-1"), new FakeContextEngine(), ViewportSize.DEFAULT);
    }

    @Test
    void newTabBecomesTheOnlyActiveTab() {
        DefaultBrowserContext context = newContext();

        BrowserTab tab1 = context.newTab();
        assertThat(tab1.active()).isTrue();
        assertThat(tab1.index()).isEqualTo(0);

        BrowserTab tab2 = context.newTab();
        assertThat(tab2.active()).isTrue();
        assertThat(tab1.active()).isFalse();
        assertThat(tab2.index()).isEqualTo(1);

        assertThat(context.tabs()).containsExactly(tab1, tab2);
    }

    @Test
    void activatingATabDeactivatesSiblings() {
        DefaultBrowserContext context = newContext();
        BrowserTab tab1 = context.newTab();
        BrowserTab tab2 = context.newTab();
        BrowserTab tab3 = context.newTab();

        tab1.activate();

        assertThat(tab1.active()).isTrue();
        assertThat(tab2.active()).isFalse();
        assertThat(tab3.active()).isFalse();
    }

    @Test
    void closingActiveTabActivatesLastRemainingTab() {
        DefaultBrowserContext context = newContext();
        BrowserTab tab1 = context.newTab();
        BrowserTab tab2 = context.newTab();

        tab2.close(); // tab2 was active

        assertThat(tab2.isClosed()).isTrue();
        assertThat(tab1.active()).isTrue();
        assertThat(context.tabs()).containsExactly(tab1);
    }

    @Test
    void closingATabReindexesRemainingTabs() {
        DefaultBrowserContext context = newContext();
        BrowserTab tab1 = context.newTab();
        BrowserTab tab2 = context.newTab();
        BrowserTab tab3 = context.newTab();

        tab1.close();

        List<BrowserTab> remaining = context.tabs();
        assertThat(remaining).containsExactly(tab2, tab3);
        assertThat(tab2.index()).isEqualTo(0);
        assertThat(tab3.index()).isEqualTo(1);
    }

    @Test
    void closingContextClosesEveryTabAndTheEngine() {
        FakeContextEngine engine = new FakeContextEngine();
        DefaultBrowserContext context = new DefaultBrowserContext(
                ContextId.newId(), new SessionId("s-1"), engine, ViewportSize.DEFAULT);
        BrowserTab tab1 = context.newTab();
        BrowserTab tab2 = context.newTab();

        context.close();

        assertThat(tab1.isClosed()).isTrue();
        assertThat(tab2.isClosed()).isTrue();
        assertThat(context.isClosed()).isTrue();
        assertThat(engine.isClosed()).isTrue();
    }

    @Test
    void closeIsIdempotent() {
        DefaultBrowserContext context = newContext();
        context.newTab();

        context.close();
        context.close(); // must not throw

        assertThat(context.isClosed()).isTrue();
    }
}
