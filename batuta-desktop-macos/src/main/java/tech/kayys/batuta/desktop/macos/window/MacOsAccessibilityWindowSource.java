package tech.kayys.batuta.desktop.macos.window;

import com.sun.jna.Library;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.PointerByReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Native AXUIElement adapter. All CoreFoundation objects are released in this scope. */
final class MacOsAccessibilityWindowSource implements MacOsWindowSource {
    private static final int AX_SUCCESS = 0;
    private static final int AX_ERROR_API_DISABLED = -25211;
    private static final int UTF8_ENCODING = 0x08000100;

    private final AccessibilityApi ax;
    private final CoreFoundation cf;

    MacOsAccessibilityWindowSource() {
        this(
                Native.load("/System/Library/Frameworks/ApplicationServices.framework/ApplicationServices",
                        AccessibilityApi.class),
                Native.load("/System/Library/Frameworks/CoreFoundation.framework/CoreFoundation",
                        CoreFoundation.class));
    }

    MacOsAccessibilityWindowSource(AccessibilityApi ax, CoreFoundation cf) {
        this.ax = ax;
        this.cf = cf;
    }

    @Override
    public List<MacOsWindowSnapshot> listWindows(int processIdentifier) {
        Pointer application = ax.AXUIElementCreateApplication(processIdentifier);
        if (application == null || Pointer.NULL.equals(application)) {
            throw new IllegalStateException("macOS could not create an Accessibility reference for the application.");
        }

        try {
            Pointer windows = copyAttribute(application, "AXWindows");
            if (windows == null || Pointer.NULL.equals(windows)) {
                return List.of();
            }
            try {
                Pointer focused = copyAttribute(application, "AXFocusedWindow");
                try {
                    long count = cf.CFArrayGetCount(windows);
                    List<MacOsWindowSnapshot> result = new ArrayList<>((int) Math.min(count, Integer.MAX_VALUE));
                    for (long index = 0; index < count; index++) {
                        Pointer window = cf.CFArrayGetValueAtIndex(windows, index);
                        result.add(readWindow(window, focused));
                    }
                    return List.copyOf(result);
                } finally {
                    release(focused);
                }
            } finally {
                release(windows);
            }
        } finally {
            release(application);
        }
    }

    private MacOsWindowSnapshot readWindow(Pointer window, Pointer focusedWindow) {
        String title = readStringAttribute(window, "AXTitle").orElse("");
        boolean minimized = readBooleanAttribute(window, "AXMinimized").orElse(false);
        boolean focused = window != null && focusedWindow != null
                && !Pointer.NULL.equals(focusedWindow)
                && Pointer.nativeValue(window) == Pointer.nativeValue(focusedWindow);
        return new MacOsWindowSnapshot(title, focused, minimized, Optional.empty());
    }

    private Pointer copyAttribute(Pointer element, String attributeName) {
        Pointer attribute = cf.CFStringCreateWithCString(Pointer.NULL, attributeName, UTF8_ENCODING);
        if (attribute == null || Pointer.NULL.equals(attribute)) {
            throw new IllegalStateException("macOS could not create an Accessibility attribute key.");
        }
        try {
            PointerByReference value = new PointerByReference();
            int result = ax.AXUIElementCopyAttributeValue(element, attribute, value);
            if (result == AX_SUCCESS) {
                return value.getValue();
            }
            if (result == AX_ERROR_API_DISABLED) {
                throw new IllegalStateException(
                        "macOS Accessibility access is disabled. Review Privacy & Security > Accessibility.");
            }
            if (result == -25212) {
                return Pointer.NULL;
            }
            throw new IllegalStateException("macOS could not read an Accessibility window attribute.");
        } finally {
            release(attribute);
        }
    }

    private Optional<String> readStringAttribute(Pointer element, String attributeName) {
        Pointer value = copyAttribute(element, attributeName);
        if (value == null || Pointer.NULL.equals(value)) return Optional.empty();
        try {
            byte[] buffer = new byte[4096];
            if (cf.CFStringGetCString(value, buffer, buffer.length, UTF8_ENCODING) == 0) {
                return Optional.empty();
            }
            int length = 0;
            while (length < buffer.length && buffer[length] != 0) length++;
            return Optional.of(new String(buffer, 0, length, java.nio.charset.StandardCharsets.UTF_8));
        } finally {
            release(value);
        }
    }

    private Optional<Boolean> readBooleanAttribute(Pointer element, String attributeName) {
        Pointer value = copyAttribute(element, attributeName);
        if (value == null || Pointer.NULL.equals(value)) return Optional.empty();
        try {
            if (cf.CFGetTypeID(value) != cf.CFBooleanGetTypeID()) return Optional.empty();
            return Optional.of(cf.CFBooleanGetValue(value) != 0);
        } finally {
            release(value);
        }
    }

    private void release(Pointer value) {
        if (value != null && !Pointer.NULL.equals(value)) cf.CFRelease(value);
    }

    interface AccessibilityApi extends Library {
        Pointer AXUIElementCreateApplication(int processIdentifier);
        int AXUIElementCopyAttributeValue(Pointer element, Pointer attribute, PointerByReference value);
    }

    interface CoreFoundation extends Library {
        Pointer CFStringCreateWithCString(Pointer allocator, String value, int encoding);
        byte CFStringGetCString(Pointer value, byte[] buffer, long bufferSize, int encoding);
        long CFArrayGetCount(Pointer array);
        Pointer CFArrayGetValueAtIndex(Pointer array, long index);
        long CFGetTypeID(Pointer value);
        long CFBooleanGetTypeID();
        byte CFBooleanGetValue(Pointer value);
        void CFRelease(Pointer value);
    }
}
