package tech.kayys.batuta.desktop.macos.control;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.jna.Pointer;
import com.sun.jna.ptr.PointerByReference;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Verifies retained child references are released when array traversal fails partway through. */
class MacOsAccessibilityTreePartialTraversalCleanupTest {
    private static final long APPLICATION = 1;
    private static final long WINDOWS = 2;
    private static final long WINDOW = 3;
    private static final long CHILDREN = 4;
    private static final long FIRST_CHILD = 5;

    @Test
    void releasesAlreadyRetainedChildrenAndArraysWhenLaterChildLookupThrows() {
        FakeNative nativeApi = new FakeNative();
        var adapter = new MacOsAccessibilityTreeSourceAdapter(nativeApi, nativeApi);

        assertThatThrownBy(() -> adapter.readTree(
                42, 0, MacOsAccessibilityTreeLimits.DEFAULT))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("second child lookup failure");

        assertThat(nativeApi.retained).contains(FIRST_CHILD);
        assertThat(nativeApi.released).contains(
                FIRST_CHILD, CHILDREN, WINDOW, WINDOWS, APPLICATION);
        assertThat(nativeApi.released).doesNotHaveDuplicates();
    }

    private static final class FakeNative implements
            MacOsAccessibilityTreeSourceAdapter.AccessibilityApi,
            MacOsAccessibilityTreeSourceAdapter.CoreFoundation {
        private final Map<Long, String> strings = new HashMap<>();
        private final List<Long> retained = new ArrayList<>();
        private final List<Long> released = new ArrayList<>();
        private long nextPointer = 100;

        @Override
        public Pointer AXUIElementCreateApplication(int processIdentifier) {
            return pointer(APPLICATION);
        }

        @Override
        public int AXUIElementCopyAttributeValue(
                Pointer element, Pointer attribute, PointerByReference value) {
            String name = string(attribute);
            long target = address(element);
            if (target == APPLICATION && name.equals("AXWindows")) {
                value.setValue(pointer(WINDOWS));
                return 0;
            }
            if (target == WINDOW && name.equals("AXChildren")) {
                value.setValue(pointer(CHILDREN));
                return 0;
            }
            if (target == WINDOW && name.equals("AXRole")) {
                value.setValue(createString("AXWindow"));
                return 0;
            }
            if (target == WINDOW && name.equals("AXTitle")) {
                value.setValue(createString("Main window"));
                return 0;
            }
            return -25212;
        }

        @Override
        public Pointer CFStringCreateWithCString(Pointer allocator, String value, int encoding) {
            return createString(value);
        }

        @Override
        public byte CFStringGetCString(Pointer value, byte[] buffer, long bufferSize, int encoding) {
            byte[] bytes = string(value).getBytes(StandardCharsets.UTF_8);
            if (bytes.length + 1 > buffer.length || bytes.length + 1 > bufferSize) return 0;
            System.arraycopy(bytes, 0, buffer, 0, bytes.length);
            buffer[bytes.length] = 0;
            return 1;
        }

        @Override public long CFStringGetTypeID() { return 1; }
        @Override public long CFGetTypeID(Pointer value) { return 1; }
        @Override public long CFBooleanGetTypeID() { return 2; }
        @Override public byte CFBooleanGetValue(Pointer value) { return 0; }

        @Override
        public long CFArrayGetCount(Pointer array) {
            if (address(array) == WINDOWS) return 1;
            if (address(array) == CHILDREN) return 2;
            return 0;
        }

        @Override
        public Pointer CFArrayGetValueAtIndex(Pointer array, long index) {
            if (address(array) == WINDOWS && index == 0) return pointer(WINDOW);
            if (address(array) == CHILDREN && index == 0) return pointer(FIRST_CHILD);
            if (address(array) == CHILDREN && index == 1) {
                throw new IllegalStateException("second child lookup failure");
            }
            return Pointer.NULL;
        }

        @Override
        public Pointer CFRetain(Pointer value) {
            retained.add(address(value));
            return value;
        }

        @Override
        public void CFRelease(Pointer value) {
            released.add(address(value));
        }

        private Pointer createString(String value) {
            long address = nextPointer++;
            strings.put(address, value);
            return pointer(address);
        }

        private String string(Pointer value) {
            String result = strings.get(address(value));
            if (result == null) throw new AssertionError("Unknown fake CFString pointer: " + address(value));
            return result;
        }

        private static Pointer pointer(long address) { return Pointer.createConstant(address); }
        private static long address(Pointer pointer) { return Pointer.nativeValue(pointer); }
    }
}
