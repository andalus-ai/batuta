package tech.kayys.batuta.runtime;

import tech.kayys.batuta.api.options.BrowserCapabilities;
import tech.kayys.batuta.api.options.BrowserOptions;
import tech.kayys.batuta.api.runtime.BrowserFactory;
import tech.kayys.batuta.api.runtime.BrowserLifecycle;
import tech.kayys.batuta.api.runtime.BrowserRuntime;
import tech.kayys.batuta.runtime.lifecycle.DefaultBrowserLifecycle;
import tech.kayys.batuta.runtime.spi.BrowserEngineFactory;
import tech.kayys.batuta.runtime.spi.RuntimeEngine;

import java.time.Clock;
import java.util.Objects;

/**
 * Adapts a provider's small {@link BrowserEngineFactory} into the full
 * public {@link BrowserFactory} contract by pairing it with the generic
 * session/context/tab bookkeeping in {@code batuta-runtime}.
 * This is the class a provider wiring module (CDI producer, Spring
 * config, or plain {@code new}) constructs once per registered engine.
 *
 * <p>
 * Composition, not inheritance: this class delegates to an injected
 * {@link BrowserEngineFactory} and {@link BrowserLifecycle} rather than
 * extending either, per the platform's composition-over-inheritance rule.
 */
public final class EngineBackedBrowserFactory implements BrowserFactory {

    private final BrowserEngineFactory engineFactory;
    private final BrowserLifecycle lifecycle;
    private final Clock clock;
    private final SessionExpirationPolicy expirationPolicy;

    public EngineBackedBrowserFactory(BrowserEngineFactory engineFactory) {
        this(engineFactory, new DefaultBrowserLifecycle(), Clock.systemUTC(), SessionExpirationPolicy.DEFAULT);
    }

    public EngineBackedBrowserFactory(
            BrowserEngineFactory engineFactory,
            BrowserLifecycle lifecycle,
            Clock clock,
            SessionExpirationPolicy expirationPolicy) {
        this.engineFactory = Objects.requireNonNull(engineFactory, "engineFactory must not be null");
        this.lifecycle = Objects.requireNonNull(lifecycle, "lifecycle must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.expirationPolicy = Objects.requireNonNull(expirationPolicy, "expirationPolicy must not be null");
    }

    @Override
    public String providerName() {
        return engineFactory.providerName();
    }

    @Override
    public BrowserCapabilities capabilities() {
        return engineFactory.capabilities();
    }

    @Override
    public BrowserRuntime create(BrowserOptions options) {
        Objects.requireNonNull(options, "options must not be null");
        RuntimeEngine engine = engineFactory.launch(options);
        return new DefaultBrowserRuntime(
                engineFactory.providerName(), engineFactory.capabilities(), engine,
                lifecycle, clock, expirationPolicy);
    }
}
