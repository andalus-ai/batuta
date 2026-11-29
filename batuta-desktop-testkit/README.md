# Batuta Desktop Testkit

Reusable provider contract tests and deterministic fixtures for desktop automation providers.

## Provider contract suite

Add the testkit as a test dependency and subclass `DesktopProviderContractTest` in the provider's test source set:

```java
class MacOsDesktopProviderContractTest extends DesktopProviderContractTest {
    private final DesktopProvider provider = new MacOsDesktopProvider();

    @Override
    protected DesktopProvider provider() {
        return provider;
    }

    @Override
    protected DesktopSessionOptions sessionOptions() {
        return new DesktopSessionOptions(Set.of("com.example.TestApp"), false);
    }
}
```

The inherited tests verify provider metadata, session creation, capability containment, observation shape and consistency between optional session operations and advertised capabilities.

Run platform-independent fake-provider tests on every CI worker. Keep native integration tests separately tagged and execute them only on supported, permission-configured operating systems.

## Fixtures

- `FakeDesktopSession`: empty, deterministic session with configurable capabilities and an optional close callback.

The fixture intentionally does not pretend to implement native desktop interaction. Extend it only when a test needs a specific behavior; prefer purpose-built fakes over a universal mock desktop.
