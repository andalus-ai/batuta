package tech.kayys.batuta.desktop.macos.application;

import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.PointerByReference;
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

    @Override
    public List<MacOsRunningApplication> listRunningApplications() {
        NativeLibrary.getInstance(APPKIT);
        NativeLibrary runtime = NativeLibrary.getInstance(OBJC_RUNTIME);
        Function msgSend = runtime.getFunction("objc_msgSend");
        Pointer pool = null;
        try {
            Pointer poolClass = runtime.getFunction("objc_getClass")
                    .invokePointer(new Object[] {"NSAutoreleasePool"});
            pool = sendPointer(msgSend, poolClass, selector(runtime, "alloc"));
            pool = sendPointer(msgSend, pool, selector(runtime, "init"));

            Pointer workspaceClass = runtime.getFunction("objc_getClass")
                    .invokePointer(new Object[] {"NSWorkspace"});
            Pointer workspace = sendPointer(
                    msgSend, workspaceClass, selector(runtime, "sharedWorkspace"));
            Pointer applications = sendPointer(
                    msgSend, workspace, selector(runtime, "runningApplications"));
            long count = sendLong(msgSend, applications, selector(runtime, "count"));

            List<MacOsRunningApplication> result = new ArrayList<>((int) Math.min(count, Integer.MAX_VALUE));
            for (long index = 0; index < count; index++) {
                Pointer application = msgSend.invokePointer(new Object[] {
                    applications, selector(runtime, "objectAtIndex:"), new com.sun.jna.NativeLong(index)
                });
                int pid = sendInt(msgSend, application, selector(runtime, "processIdentifier"));
                Optional<String> bundleId = readString(
                        msgSend, runtime, application, "bundleIdentifier");
                String name = readString(msgSend, runtime, application, "localizedName")
                        .orElse("Process " + pid);
                Optional<String> executable = readPath(msgSend, runtime, application);
                result.add(new MacOsRunningApplication(pid, bundleId, name, executable));
            }
            return List.copyOf(result);
        } catch (LinkageError | RuntimeException failure) {
            throw new IllegalStateException(
                    "The macOS running-application catalog could not be queried.");
        } finally {
            if (!isNullPointer(pool)) {
                try {
                    sendPointer(msgSend, pool, selector(runtime, "drain"));
                } catch (RuntimeException ignored) {
                    // Pool cleanup must not hide the original discovery result.
                }
            }
        }
    }

    private static Optional<String> readPath(
            Function msgSend, NativeLibrary runtime, Pointer application) {
        Pointer url = sendPointer(msgSend, application, selector(runtime, "executableURL"));
        if (isNullPointer(url)) return Optional.empty();
        Pointer path = sendPointer(msgSend, url, selector(runtime, "path"));
        return stringValue(msgSend, runtime, path);
    }

    private static Optional<String> readString(
            Function msgSend, NativeLibrary runtime, Pointer receiver, String method) {
        return stringValue(msgSend, runtime, sendPointer(msgSend, receiver, selector(runtime, method)));
    }

    private static Optional<String> stringValue(
            Function msgSend, NativeLibrary runtime, Pointer stringObject) {
        if (isNullPointer(stringObject)) return Optional.empty();
        Pointer utf8 = sendPointer(msgSend, stringObject, selector(runtime, "UTF8String"));
        if (isNullPointer(utf8)) return Optional.empty();
        String value = utf8.getString(0, StandardCharsets.UTF_8.name());
        return value.isBlank() ? Optional.empty() : Optional.of(value);
    }

    static boolean isNullPointer(Pointer pointer) {
        return pointer == null || Pointer.nativeValue(pointer) == 0L;
    }

    private static Pointer selector(NativeLibrary runtime, String name) {
        Memory selectorName = new Memory(name.getBytes(StandardCharsets.UTF_8).length + 1L);
        selectorName.setString(0, name, StandardCharsets.UTF_8.name());
        return runtime.getFunction("sel_registerName").invokePointer(new Object[] {selectorName});
    }

    private static Pointer sendPointer(Function msgSend, Pointer receiver, Pointer selector) {
        return msgSend.invokePointer(new Object[] {receiver, selector});
    }

    private static long sendLong(Function msgSend, Pointer receiver, Pointer selector) {
        return msgSend.invokeLong(new Object[] {receiver, selector});
    }

    private static int sendInt(Function msgSend, Pointer receiver, Pointer selector) {
        return msgSend.invokeInt(new Object[] {receiver, selector});
    }
}
