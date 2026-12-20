package tech.kayys.batuta.desktop.macos.application;

import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.NativeLibrary;
import com.sun.jna.NativeLong;
import com.sun.jna.Pointer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Reads running application metadata from NSWorkspace. This does not inspect
 * windows or accessibility elements and therefore does not require AX trust.
 */
final class MacOsWorkspaceRunningApplicationSource implements MacOsRunningApplicationSource {
    private static final String APPKIT =
            "/System/Library/Frameworks/AppKit.framework/AppKit";
    private static final String OBJC_RUNTIME = "/usr/lib/libobjc.A.dylib";

    private final ObjectiveCRuntime injectedRuntime;
    private volatile ObjectiveCRuntime nativeRuntime;

    MacOsWorkspaceRunningApplicationSource() {
        this.injectedRuntime = null;
    }

    MacOsWorkspaceRunningApplicationSource(ObjectiveCRuntime runtime) {
        this.injectedRuntime = runtime;
    }

    @Override
    public List<MacOsRunningApplication> listRunningApplications() {
        ObjectiveCRuntime runtime = null;
        Pointer pool = null;
        Throwable discoveryFailure = null;
        try {
            runtime = runtime();
            Pointer poolClass = runtime.classForName("NSAutoreleasePool");
            pool = runtime.sendPointer(poolClass, runtime.selector("alloc"));
            if (isNullPointer(pool)) {
                throw new IllegalStateException("The macOS running-application autorelease pool could not be allocated.");
            }
            pool = runtime.sendPointer(pool, runtime.selector("init"));
            if (isNullPointer(pool)) {
                throw new IllegalStateException("The macOS running-application autorelease pool could not be initialized.");
            }

            Pointer workspaceClass = runtime.classForName("NSWorkspace");
            Pointer workspace = runtime.sendPointer(
                    workspaceClass, runtime.selector("sharedWorkspace"));
            Pointer applications = runtime.sendPointer(
                    workspace, runtime.selector("runningApplications"));
            long count = runtime.sendLong(applications, runtime.selector("count"));

            List<MacOsRunningApplication> result =
                    new ArrayList<>((int) Math.min(count, Integer.MAX_VALUE));
            for (long index = 0; index < count; index++) {
                Pointer application = runtime.sendPointer(
                        applications, runtime.selector("objectAtIndex:"), index);
                int pid = runtime.sendInt(application, runtime.selector("processIdentifier"));
                Optional<String> bundleId = readString(
                        runtime, application, "bundleIdentifier");
                String name = readString(runtime, application, "localizedName")
                        .orElse("Process " + pid);
                Optional<String> executable = readPath(runtime, application);
                result.add(new MacOsRunningApplication(pid, bundleId, name, executable));
            }
            return List.copyOf(result);
        } catch (LinkageError | RuntimeException failure) {
            IllegalStateException wrapped = new IllegalStateException(
                    "The macOS running-application catalog could not be queried.", failure);
            discoveryFailure = wrapped;
            throw wrapped;
        } finally {
            if (runtime != null && !isNullPointer(pool)) {
                try {
                    runtime.sendPointer(pool, runtime.selector("drain"));
                } catch (LinkageError | RuntimeException cleanupFailure) {
                    if (discoveryFailure != null) {
                        discoveryFailure.addSuppressed(cleanupFailure);
                    } else {
                        throw new IllegalStateException(
                                "The macOS running-application autorelease pool could not be drained.",
                                cleanupFailure);
                    }
                }
            }
        }
    }

    private ObjectiveCRuntime runtime() {
        if (injectedRuntime != null) return injectedRuntime;
        ObjectiveCRuntime current = nativeRuntime;
        if (current != null) return current;
        synchronized (this) {
            current = nativeRuntime;
            if (current == null) {
                current = new JnaObjectiveCRuntime();
                nativeRuntime = current;
            }
            return current;
        }
    }

    private static Optional<String> readPath(
            ObjectiveCRuntime runtime, Pointer application) {
        Pointer url = runtime.sendPointer(application, runtime.selector("executableURL"));
        if (isNullPointer(url)) return Optional.empty();
        Pointer path = runtime.sendPointer(url, runtime.selector("path"));
        return stringValue(runtime, path);
    }

    private static Optional<String> readString(
            ObjectiveCRuntime runtime, Pointer receiver, String method) {
        return stringValue(runtime, runtime.sendPointer(receiver, runtime.selector(method)));
    }

    private static Optional<String> stringValue(
            ObjectiveCRuntime runtime, Pointer stringObject) {
        if (isNullPointer(stringObject)) return Optional.empty();
        Pointer utf8 = runtime.sendPointer(stringObject, runtime.selector("UTF8String"));
        if (isNullPointer(utf8)) return Optional.empty();
        String value = runtime.readCString(utf8);
        return value.isBlank() ? Optional.empty() : Optional.of(value);
    }

    static boolean isNullPointer(Pointer pointer) {
        return pointer == null || Pointer.nativeValue(pointer) == 0L;
    }

    interface ObjectiveCRuntime {
        Pointer classForName(String name);
        Pointer selector(String name);
        Pointer sendPointer(Pointer receiver, Pointer selector);
        Pointer sendPointer(Pointer receiver, Pointer selector, long argument);
        long sendLong(Pointer receiver, Pointer selector);
        int sendInt(Pointer receiver, Pointer selector);
        String readCString(Pointer pointer);
    }

    private static final class JnaObjectiveCRuntime implements ObjectiveCRuntime {
        private final NativeLibrary runtime;
        private final Function messageSend;

        private JnaObjectiveCRuntime() {
            NativeLibrary.getInstance(APPKIT);
            runtime = NativeLibrary.getInstance(OBJC_RUNTIME);
            messageSend = runtime.getFunction("objc_msgSend");
        }

        @Override
        public Pointer classForName(String name) {
            return runtime.getFunction("objc_getClass")
                    .invokePointer(new Object[] {name});
        }

        @Override
        public Pointer selector(String name) {
            Memory selectorName = new Memory(
                    name.getBytes(StandardCharsets.UTF_8).length + 1L);
            selectorName.setString(0, name, StandardCharsets.UTF_8.name());
            return runtime.getFunction("sel_registerName")
                    .invokePointer(new Object[] {selectorName});
        }

        @Override
        public Pointer sendPointer(Pointer receiver, Pointer selector) {
            return messageSend.invokePointer(new Object[] {receiver, selector});
        }

        @Override
        public Pointer sendPointer(Pointer receiver, Pointer selector, long argument) {
            return messageSend.invokePointer(new Object[] {
                receiver, selector, new NativeLong(argument)
            });
        }

        @Override
        public long sendLong(Pointer receiver, Pointer selector) {
            return messageSend.invokeLong(new Object[] {receiver, selector});
        }

        @Override
        public int sendInt(Pointer receiver, Pointer selector) {
            return messageSend.invokeInt(new Object[] {receiver, selector});
        }

        @Override
        public String readCString(Pointer pointer) {
            return pointer.getString(0, StandardCharsets.UTF_8.name());
        }
    }
}
