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

/** Verifies semantic action traversal releases retained path elements after a later lookup fails. */
class MacOsAccessibilityActionPathTraversalCleanupTest {
    private static final long APPLICATION = 1;
    private static final long WINDOWS = 2;
    private static final long WINDOW = 3;
    private static final long FIRST_CHILDREN = 4;
    private static final long INTERMEDIATE = 5;
    private static final long SECOND_CHILDREN = 6;

    @Test
    void releasesPreviouslyRetainedPathElementsWhenLaterChildEnumerationThrows() {
        FakeNative nativeApi = new FakeNative();
        var source = new MacOsAccessibilityControlActionSource(nativeApi, nativeApi);

        assertThatThrownBy(() -> source.invoke(
                42, 0, "window-42", "0.0.0", "target-control"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("second-level child enumeration failure");

        assertThat(nativeApi.retained).contains(WINDOW, INTERMEDIATE);
        assertThat(nativeApi.released).contains(
                APPLICATION, WINDOWS, WINDOW, FIRST_CHILDREN, INTERMEDIATE, SECOND_CHILDREN);
        assertThat(nativeApi.released).doesNotHaveDuplicates();
        assertThat(nativeApi.actionDispatched).isFalse();
    }

    private static final class FakeNative implements
            MacOsAccessibilityControlActionSource.AccessibilityApi,
            MacOsAccessibilityControlActionSource.CoreFoundation {
        private final Map<Long, String> strings = new HashMap<>();
        private final List<Long> retained = new ArrayList<>();
        private final List<Long> released = new ArrayList<>();
        private long nextPointer = 100;
        private boolean actionDispatched;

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
            if (target == WINDOW && name.equals("AXIdentifier")) {
                value.setValue(createString("window-42"));
                return 0;
            }
            if (target == WINDOW && name.equals("AXChildren")) {
                value.setValue(pointer(FIRST_CHILDREN));
                return 0;
            }
            if (target == INTERMEDIATE && name.equals("AXChildren")) {
                value.setValue(pointer(SECOND_CHILDREN));
                return 0;
            }
            return 1;
        }

        @Override
        public int AXUIElementSetAttributeValue(Pointer element, Pointer attribute, Pointer value) {
            return 0;
        }

        @Override
        public int AXUIElementPerformAction(Pointer element, Pointer action) {
            actionDispatched = true;
            return 0;
        }

        @Override
        public Pointer CFStringCreateWithCString(Pointer allocator, String value, int encoding) {
            return createString(value);
        }

        @Override
        public Pointer CFBooleanCreate(Pointer allocator, byte value) {
            return pointer(nextPointer++);
        }

        @Override public long CFGetTypeID(Pointer value) { return CFStringGetTypeID(); }
        @Override public long CFStringGetTypeID() { return 1; }

        @Override
        public byte CFStringGetCString(Pointer value, byte[] buffer, long bufferSize, int encoding) {
            byte[] bytes = string(value).getBytes(StandardCharsets.UTF_8);
            if (bytes.length + 1 > buffer.length || bytes.length + 1 > bufferSize) return 0;
            System.arraycopy(bytes, 0, buffer, 0, bytes.length);
            buffer[bytes.length] = 0;
            return 1;
        }

        @Override
        public long CFArrayGetCount(Pointer array) {
            if (address(array) == WINDOWS || address(array) == FIRST_CHILDREN) return 1;
            if (address(array) == SECOND_CHILDREN) {
                throw new IllegalStateException("second-level child enumeration failure");
            }
            return 0;
        }

        @Override
        public Pointer CFArrayGetValueAtIndex(Pointer array, long index) {
            if (index != 0) return Pointer.NULL;
            if (address(array) == WINDOWS) return pointer(WINDOW);
            if (address(array) == FIRST_CHILDREN) return pointer(INTERMEDIATE);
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
