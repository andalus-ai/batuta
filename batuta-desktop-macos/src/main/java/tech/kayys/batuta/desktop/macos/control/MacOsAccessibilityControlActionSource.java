package tech.kayys.batuta.desktop.macos.control;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.PointerByReference;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Optional;

/** Resolves snapshot-scoped tree paths afresh for each operation; native handles never escape. */
final class MacOsAccessibilityControlActionSource implements MacOsControlActionSource {
    private static final int AX_SUCCESS = 0;
    private static final int UTF8_ENCODING = 0x08000100;
    private final AccessibilityApi ax;
    private final CoreFoundation cf;

    MacOsAccessibilityControlActionSource() {
        this(
                Native.load("/System/Library/Frameworks/ApplicationServices.framework/ApplicationServices",
                        AccessibilityApi.class),
                Native.load("/System/Library/Frameworks/CoreFoundation.framework/CoreFoundation",
                        CoreFoundation.class));
    }

    MacOsAccessibilityControlActionSource(AccessibilityApi ax, CoreFoundation cf) {
        this.ax = Objects.requireNonNull(ax, "ax");
        this.cf = Objects.requireNonNull(cf, "cf");
    }

    @Override
    public void focus(int pid, int windowIndex, String expectedWindowAccessibilityIdentifier,
            String identifier, String expectedAccessibilityIdentifier) {
        withElement(pid, windowIndex, expectedWindowAccessibilityIdentifier,
                identifier, expectedAccessibilityIdentifier, element -> {
            Pointer key = string("AXFocused");
            try {
                Pointer value = cf.CFBooleanCreate(Pointer.NULL, (byte) 1);
                requirePointer(value, "Could not create the Accessibility focus value.");
                try {
                    requireSuccess(ax.AXUIElementSetAttributeValue(element, key, value), "focus");
                } finally {
                    release(value);
                }
            } finally {
                release(key);
            }
        });
    }

    @Override
    public void invoke(int pid, int windowIndex, String expectedWindowAccessibilityIdentifier,
            String identifier, String expectedAccessibilityIdentifier) {
        withElement(pid, windowIndex, expectedWindowAccessibilityIdentifier,
                identifier, expectedAccessibilityIdentifier, element -> {
            Pointer action = string("AXPress");
            try {
                requireSuccess(ax.AXUIElementPerformAction(element, action), "invoke");
            } finally {
                release(action);
            }
        });
    }

    @Override
    public void setValue(int pid, int windowIndex, String expectedWindowAccessibilityIdentifier,
            String identifier, String expectedAccessibilityIdentifier, String value) {
        Objects.requireNonNull(value, "value");
        withElement(pid, windowIndex, expectedWindowAccessibilityIdentifier,
                identifier, expectedAccessibilityIdentifier, element -> {
            Pointer key = string("AXValue");
            try {
                Pointer nativeValue = string(value);
                try {
                    requireSuccess(ax.AXUIElementSetAttributeValue(element, key, nativeValue), "set value");
                } finally {
                    release(nativeValue);
                }
            } finally {
                release(key);
            }
        });
    }

    private void withElement(int pid, int windowIndex, String expectedWindowAccessibilityIdentifier,
            String identifier, String expectedAccessibilityIdentifier, ElementOperation operation) {
        if (pid <= 0 || windowIndex < 0) throw new IllegalArgumentException("Invalid application or window index.");
        if (expectedWindowAccessibilityIdentifier == null || expectedWindowAccessibilityIdentifier.isBlank()) {
            throw new IllegalStateException("A unique application-provided window AXIdentifier is required.");
        }
        String[] path = Objects.requireNonNull(identifier, "identifier").split("\\.", -1);
        if (path.length == 0 || !path[0].equals("0")) {
            throw new IllegalArgumentException("Control identifier is not a valid accessibility-tree path.");
        }
        for (String segment : path) {
            if (segment.isBlank() || !segment.chars().allMatch(Character::isDigit)) {
                throw new IllegalArgumentException("Control identifier is not a valid accessibility-tree path.");
            }
        }

        Pointer application = ax.AXUIElementCreateApplication(pid);
        requirePointer(application, "Could not create an Accessibility reference for the application.");
        Pointer current = null;
        try {
            Pointer windows = copyAttribute(application, "AXWindows");
            try {
                long count = cf.CFArrayGetCount(windows);
                int matches = 0;
                for (long index = 0; index < count; index++) {
                    Pointer candidate = cf.CFArrayGetValueAtIndex(windows, index);
                    requirePointer(candidate, "macOS returned an invalid window reference.");
                    Optional<String> candidateIdentifier =
                            readOptionalStringAttribute(candidate, "AXIdentifier");
                    if (candidateIdentifier.filter(expectedWindowAccessibilityIdentifier::equals).isPresent()) {
                        matches++;
                        if (matches == 1) {
                            current = candidate;
                            cf.CFRetain(current);
                        }
                    }
                }
                if (matches != 1) {
                    release(current);
                    current = null;
                    throw new IllegalStateException(
                            "The requested window AXIdentifier is missing or ambiguous; rediscover the window.");
                }
            } finally {
                release(windows);
            }

            for (int index = 1; index < path.length; index++) {
                int childIndex;
                try {
                    childIndex = Integer.parseInt(path[index]);
                } catch (NumberFormatException invalid) {
                    throw new IllegalArgumentException("Control identifier contains an invalid child index.", invalid);
                }
                Pointer children = copyAttribute(current, "AXChildren");
                Pointer next = null;
                try {
                    if (childIndex >= cf.CFArrayGetCount(children)) {
                        throw new IllegalStateException("The control snapshot is stale; rediscover controls.");
                    }
                    next = cf.CFArrayGetValueAtIndex(children, childIndex);
                    requirePointer(next, "The requested control is no longer available.");
                    cf.CFRetain(next);
                } finally {
                    release(children);
                }
                release(current);
                current = next;
            }
            String actualIdentifier = readStringAttribute(current, "AXIdentifier");
            if (!actualIdentifier.equals(expectedAccessibilityIdentifier)) {
                throw new IllegalStateException(
                        "The accessibility control identifier changed; rediscover controls before acting.");
            }
            operation.apply(current);
        } finally {
            release(current);
            release(application);
        }
    }

    private Optional<String> readOptionalStringAttribute(Pointer element, String name) {
        Pointer key = string(name);
        try {
            PointerByReference result = new PointerByReference();
            int status = ax.AXUIElementCopyAttributeValue(element, key, result);
            if (status == -25212) return Optional.empty();
            requireSuccess(status, "read " + name);
            Pointer value = result.getValue();
            requirePointer(value, "macOS returned no value for Accessibility attribute " + name + ".");
            try {
                if (cf.CFGetTypeID(value) != cf.CFStringGetTypeID()) return Optional.empty();
                byte[] buffer = new byte[16_384];
                if (cf.CFStringGetCString(value, buffer, buffer.length, UTF8_ENCODING) == 0) {
                    return Optional.empty();
                }
                int length = 0;
                while (length < buffer.length && buffer[length] != 0) length++;
                String decoded = new String(buffer, 0, length, StandardCharsets.UTF_8);
                return decoded.isBlank() ? Optional.empty() : Optional.of(decoded);
            } finally {
                release(value);
            }
        } finally {
            release(key);
        }
    }

    private String readStringAttribute(Pointer element, String name) {
        Pointer value = copyAttribute(element, name);
        try {
            if (cf.CFGetTypeID(value) != cf.CFStringGetTypeID()) {
                throw new IllegalStateException("Accessibility attribute " + name + " is not a string.");
            }
            byte[] buffer = new byte[16_384];
            if (cf.CFStringGetCString(value, buffer, buffer.length, UTF8_ENCODING) == 0) {
                throw new IllegalStateException("Could not decode Accessibility attribute " + name + ".");
            }
            int length = 0;
            while (length < buffer.length && buffer[length] != 0) length++;
            String result = new String(buffer, 0, length, StandardCharsets.UTF_8);
            if (result.isBlank()) {
                throw new IllegalStateException("Accessibility attribute " + name + " is blank.");
            }
            return result;
        } finally {
            release(value);
        }
    }

    private Pointer copyAttribute(Pointer element, String name) {
        Pointer key = string(name);
        try {
            PointerByReference result = new PointerByReference();
            int status = ax.AXUIElementCopyAttributeValue(element, key, result);
            requireSuccess(status, "read " + name);
            Pointer value = result.getValue();
            requirePointer(value, "macOS returned no value for Accessibility attribute " + name + ".");
            return value;
        } finally {
            release(key);
        }
    }

    private String readStringAttribute(Pointer element, String name) {
        Pointer value = copyAttribute(element, name);
        try {
            if (cf.CFGetTypeID(value) != cf.CFStringGetTypeID()) {
                throw new IllegalStateException("Accessibility attribute " + name + " is not a string.");
            }
            byte[] buffer = new byte[16_384];
            if (cf.CFStringGetCString(value, buffer, buffer.length, UTF8_ENCODING) == 0) {
                throw new IllegalStateException("Could not decode Accessibility attribute " + name + ".");
            }
            int length = 0;
            while (length < buffer.length && buffer[length] != 0) length++;
            String result = new String(buffer, 0, length, StandardCharsets.UTF_8);
            if (result.isBlank()) {
                throw new IllegalStateException("Accessibility attribute " + name + " is blank.");
            }
            return result;
        } finally {
            release(value);
        }
    }

    private Pointer string(String value) {
        Pointer result = cf.CFStringCreateWithCString(Pointer.NULL, value, UTF8_ENCODING);
        requirePointer(result, "Could not allocate a CoreFoundation string.");
        return result;
    }

    private static void requireSuccess(int status, String operation) {
        if (status != AX_SUCCESS) {
            throw new IllegalStateException("macOS Accessibility " + operation + " failed with status " + status + ".");
        }
    }

    private static void requirePointer(Pointer pointer, String message) {
        if (isNull(pointer)) throw new IllegalStateException(message);
    }

    private void release(Pointer pointer) {
        if (!isNull(pointer)) cf.CFRelease(pointer);
    }

    private static boolean isNull(Pointer pointer) {
        return pointer == null || Pointer.nativeValue(pointer) == 0L;
    }

    @FunctionalInterface
    private interface ElementOperation {
        void apply(Pointer element);
    }

    interface AccessibilityApi extends Library {
        Pointer AXUIElementCreateApplication(int processIdentifier);
        int AXUIElementCopyAttributeValue(Pointer element, Pointer attribute, PointerByReference value);
        int AXUIElementSetAttributeValue(Pointer element, Pointer attribute, Pointer value);
        int AXUIElementPerformAction(Pointer element, Pointer action);
    }

    interface CoreFoundation extends Library {
        Pointer CFStringCreateWithCString(Pointer allocator, String value, int encoding);
        Pointer CFBooleanCreate(Pointer allocator, byte value);
        long CFGetTypeID(Pointer value);
        long CFStringGetTypeID();
        byte CFStringGetCString(Pointer value, byte[] buffer, long bufferSize, int encoding);
        long CFArrayGetCount(Pointer array);
        Pointer CFArrayGetValueAtIndex(Pointer array, long index);
        Pointer CFRetain(Pointer value);
        void CFRelease(Pointer value);
    }
}
