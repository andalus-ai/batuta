package tech.kayys.batuta.desktop.macos.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.sun.jna.Pointer;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MacOsWorkspaceRunningApplicationSourceTest {
    @Test
    void treatsJavaNullAndZeroAddressAsNullPointers() {
        assertThat(MacOsWorkspaceRunningApplicationSource.isNullPointer(null)).isTrue();
        assertThat(MacOsWorkspaceRunningApplicationSource.isNullPointer(Pointer.NULL)).isTrue();
        assertThat(MacOsWorkspaceRunningApplicationSource.isNullPointer(Pointer.createConstant(0))).isTrue();
    }

    @Test
    void recognizesNonZeroNativePointers() {
        assertThat(MacOsWorkspaceRunningApplicationSource.isNullPointer(Pointer.createConstant(1))).isFalse();
    }

    @Test
    void failsClearlyWhenAutoreleasePoolAllocationReturnsNull() {
        FakeRuntime runtime = new FakeRuntime();
        runtime.failPoolAllocation = true;

        assertThatThrownBy(() ->
                new MacOsWorkspaceRunningApplicationSource(runtime).listRunningApplications())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("The macOS running-application catalog could not be queried.")
                .cause()
                .hasMessage("The macOS running-application autorelease pool could not be initialized()");
        assertThat(runtime.drainCalls).isZero();
    }

    @Test
    void failsClearlyWhenAutoreleasePoolInitializationReturnsNull() {
        FakeRuntime runtime = new FakeRuntime();
        runtime.failPoolInitialization = true;

        assertThatThrownBy(() ->
                new MacOsWorkspaceRunningApplicationSource(runtime).listRunningApplications())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("The macOS running-application catalog could not be queried.")
                .cause()
                .hasMessage("The macOS running-application autorelease pool could not be initialized.");
        assertThat(runtime.drainCalls).isZero();
    }

    @Test
    void drainsAutoreleasePoolAfterSuccessfulDiscovery() {
        FakeRuntime runtime = new FakeRuntime();

        var applications = new MacOsWorkspaceRunningApplicationSource(runtime)
                .listRunningApplications();

        assertThat(applications).containsExactly(new MacOsRunningApplication(
                4242, java.util.Optional.of("org.example.Editor"), "Editor",
                java.util.Optional.of("/Applications/Editor.app")));
        assertThat(runtime.drainCalls).isEqualTo(1);
    }

    @Test
    void drainsAutoreleasePoolAndPreservesDiscoveryCauseWhenEnumerationFails() {
        FakeRuntime runtime = new FakeRuntime();
        runtime.failEnumeration = true;

        assertThatThrownBy(() ->
                new MacOsWorkspaceRunningApplicationSource(runtime).listRunningApplications())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("The macOS running-application catalog could not be queried.")
                .hasCauseInstanceOf(IllegalStateException.class)
                .cause()
                .hasMessage("runningApplications failed");

        assertThat(runtime.drainCalls).isEqualTo(1);
    }

    @Test
    void suppressesPoolDrainFailureWhenDiscoveryAlreadyFailed() {
        FakeRuntime runtime = new FakeRuntime();
        runtime.failEnumeration = true;
        runtime.failDrain = true;

        Throwable failure = catchThrowable(() ->
                new MacOsWorkspaceRunningApplicationSource(runtime).listRunningApplications());

        assertThat(failure)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("The macOS running-application catalog could not be queried.")
                .hasCauseInstanceOf(IllegalStateException.class);
        assertThat(failure.getSuppressed()).hasSize(1);
        assertThat(failure.getSuppressed()[0])
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("drain failed");
        assertThat(runtime.drainCalls).isEqualTo(1);
    }

    @Test
    void reportsPoolDrainFailureAfterSuccessfulDiscovery() {
        FakeRuntime runtime = new FakeRuntime();
        runtime.failDrain = true;

        assertThatThrownBy(() ->
                new MacOsWorkspaceRunningApplicationSource(runtime).listRunningApplications())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("The macOS running-application autorelease pool could not be drained.")
                .hasCauseInstanceOf(IllegalStateException.class)
                .cause()
                .hasMessage("drain failed");
    }

    private static final class FakeRuntime
            implements MacOsWorkspaceRunningApplicationSource.ObjectiveCRuntime {
        private static final long POOL_CLASS = 1;
        private static final long WORKSPACE_CLASS = 2;
        private static final long POOL = 3;
        private static final long WORKSPACE = 4;
        private static final long APPLICATIONS = 5;
        private static final long APPLICATION = 6;
        private static final long BUNDLE_ID = 7;
        private static final long NAME = 8;
        private static final long URL = 9;
        private static final long PATH = 10;

        private final Map<Long, String> selectors = new HashMap<>();
        private final Map<Long, String> strings = Map.of(
                BUNDLE_ID, "org.example.Editor",
                NAME, "Editor",
                PATH, "/Applications/Editor.app");
        private long nextSelector = 100;
        private int drainCalls;
        private boolean failEnumeration;
        private boolean failDrain;
        private boolean failPoolAllocation;
        private boolean failPoolInitialization;

        @Override
        public Pointer classForName(String name) {
            return pointer("NSAutoreleasePool".equals(name) ? POOL_CLASS : WORKSPACE_CLASS);
        }

        @Override
        public Pointer selector(String name) {
            long address = nextSelector++;
            selectors.put(address, name);
            return pointer(address);
        }

        @Override
        public Pointer sendPointer(Pointer receiver, Pointer selector) {
            long target = address(receiver);
            String method = selectors.get(address(selector));
            if (target == POOL_CLASS && "alloc".equals(method)) {
                return failPoolAllocation ? Pointer.NULL : pointer(POOL);
            }
            if (target == POOL && "init".equals(method)) {
                return failPoolInitialization ? Pointer.NULL : pointer(POOL);
            }
            if (target == POOL && "drain".equals(method)) {
                drainCalls++;
                if (failDrain) throw new IllegalStateException("drain failed");
                return Pointer.NULL;
            }
            if (target == WORKSPACE_CLASS && "sharedWorkspace".equals(method)) return pointer(WORKSPACE);
            if (target == WORKSPACE && "runningApplications".equals(method)) {
                if (failEnumeration) throw new IllegalStateException("runningApplications failed");
                return pointer(APPLICATIONS);
            }
            if (target == APPLICATION && "bundleIdentifier".equals(method)) return pointer(BUNDLE_ID);
            if (target == APPLICATION && "localizedName".equals(method)) return pointer(NAME);
            if (target == APPLICATION && "executableURL".equals(method)) return pointer(URL);
            if (target == URL && "path".equals(method)) return pointer(PATH);
            if ((target == BUNDLE_ID || target == NAME || target == PATH)
                    && "UTF8String".equals(method)) return pointer(target);
            throw new AssertionError("Unexpected Objective-C message: " + target + " " + method);
        }

        @Override
        public Pointer sendPointer(Pointer receiver, Pointer selector, long argument) {
            if (address(receiver) == APPLICATIONS
                    && "objectAtIndex:".equals(selectors.get(address(selector)))
                    && argument == 0) return pointer(APPLICATION);
            throw new AssertionError("Unexpected indexed Objective-C message");
        }

        @Override
        public long sendLong(Pointer receiver, Pointer selector) {
            assertThat(selectors.get(address(selector))).isEqualTo("count");
            return 1;
        }

        @Override
        public int sendInt(Pointer receiver, Pointer selector) {
            assertThat(selectors.get(address(selector))).isEqualTo("processIdentifier");
            return 4242;
        }

        @Override
        public String readCString(Pointer pointer) {
            return strings.get(address(pointer));
        }

        private static Pointer pointer(long address) {
            return Pointer.createConstant(address);
        }

        private static long address(Pointer pointer) {
            return Pointer.nativeValue(pointer);
        }
    }
}
