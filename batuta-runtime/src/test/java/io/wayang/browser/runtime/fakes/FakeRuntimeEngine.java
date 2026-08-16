package tech.kayys.batuta.runtime.fakes;

import tech.kayys.batuta.api.options.BrowserCapabilities;
import tech.kayys.batuta.api.options.BrowserOptions;
import tech.kayys.batuta.api.options.BrowserType;
import tech.kayys.batuta.runtime.spi.BrowserEngineFactory;
import tech.kayys.batuta.runtime.spi.ContextEngine;
import tech.kayys.batuta.runtime.spi.RuntimeEngine;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Purely in-memory fakes of {@link RuntimeEngine} and
 * {@link BrowserEngineFactory}, standing in for a real provider (e.g. a
 * future Rustwright-backed one) in runtime-module tests.
 */
public final class FakeRuntimeEngine implements RuntimeEngine {

    public final List<FakeContextEngine> contexts = new CopyOnWriteArrayList<>();
    private volatile boolean running = true;
    public volatile boolean throwOnNextNewContext;

    @Override
    public ContextEngine newContext(BrowserOptions options) {
        if (throwOnNextNewContext) {
            throwOnNextNewContext = false;
            throw new RuntimeException("engine boom");
        }
        FakeContextEngine context = new FakeContextEngine();
        contexts.add(context);
        return context;
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public void shutdown() {
        running = false;
        contexts.forEach(FakeContextEngine::close);
    }

    public static final class Factory implements BrowserEngineFactory {

        private final String providerName;
        private final Set<BrowserType> supportedTypes;
        public final List<FakeRuntimeEngine> launched = new CopyOnWriteArrayList<>();

        public Factory(String providerName, Set<BrowserType> supportedTypes) {
            this.providerName = providerName;
            this.supportedTypes = supportedTypes;
        }

        public static Factory chromiumOnly(String providerName) {
            return new Factory(providerName, Set.of(BrowserType.CHROMIUM));
        }

        @Override
        public String providerName() {
            return providerName;
        }

        @Override
        public BrowserCapabilities capabilities() {
            return new BrowserCapabilities(
                    providerName, supportedTypes,
                    true, true, false,
                    true, true, false, false, false, false, false,
                    -1);
        }

        @Override
        public RuntimeEngine launch(BrowserOptions options) {
            FakeRuntimeEngine engine = new FakeRuntimeEngine();
            launched.add(engine);
            return engine;
        }
    }
}
