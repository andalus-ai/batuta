package tech.kayys.batuta.desktop.macos.window;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.jna.Pointer;
import com.sun.jna.Structure;
import com.sun.jna.ptr.PointerByReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Verifies that a later geometry failure does not leak an earlier copied value. */
class MacOsAccessibilityPartialGeometryCleanupTest {
    private static final long APPLICATION = 1;
    private static final long WINDOWS = 2;
    private static final long BORROWED_WINDOW = 3;
    private static final long POSITION = 4;
    private static final long SIZE = 5;

    @Test
    void releasesPositionAndSizeWhenSizeDecodingThrows() {
        FakeNative nativeApi = new FakeNative();
        var source = new MacOsAccessibilityWindowSource(nativeApi, nativeApi);

        assertThatThrownBy(() -> source.listWindows(42))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("AXValueGetValue failed for size");

        List<Long> expectedOwned = new ArrayList<>(nativeApi.attributeKeys);
        expectedOwned.addAll(List.of(APPLICATION, WINDOWS, POSITION, SIZE));
        assertThat(nativeApi.released).containsExactlyInAnyOrderElementsOf(expectedOwned);
        assertThat(nativeApi.released).doesNotContain(BORROWED_WINDOW);
    }

    private static final class FakeNative implements
            MacOsAccessibilityWindowSource.AccessibilityApi,
            MacOsAccessibilityWindowSource.CoreFoundation {
        private final Map<Long, String> attributes = new HashMap<>();
        private final List<Long> attributeKeys = new ArrayList<>();
        private final List<Long> released = new ArrayList<>();
        private long nextKey = 10;
        private int valueReads;

        @Override
        public Pointer AXUIElementCreateApplication(int processIdentifier) {
            return pointer(APPLICATION);
        }

        @Override
        public int AXUIElementCopyAttributeValue(Pointer element, Pointer attribute, PointerByReference value) {
            String name = attributes.get(address(attribute));
            if ("AXWindows".equals(name)) {
                value.setValue(pointer(WINDOWS));
                return 0;
            }
            if ("AXPosition".equals(name)) {
                value.setValue(pointer(POSITION));
                return 0;
            }
            if ("AXSize".equals(name)) {
                value.setValue(pointer(SIZE));
                return 0;
            }
            if ("AXFocusedWindow".equals(name) || "AXTitle".equals(name)
                    || "AXIdentifier".equals(name) || "AXMinimized".equals(name)) {
                return -25212;
            }
            throw new AssertionError("Unexpected attribute: " + name);
        }

        @Override
        public int AXValueGetType(Pointer value) {
            return address(value) == POSITION ? 1 : 2;
        }

        @Override
        public byte AXValueGetValue(Pointer value, int type, Structure output) {
            valueReads++;
            if (valueReads == 2) {
                throw new IllegalStateException("AXValueGetValue failed for size");
            }
            return 1;
        }

        @Override
        public Pointer CFStringCreateWithCString(Pointer allocator, String value, int encoding) {
            long address = nextKey++;
            attributes.put(address, value);
            attributeKeys.add(address);
            return pointer(address);
        }

        @Override public byte CFStringGetCString(Pointer value, byte[] buffer, long bufferSize, int encoding) {
            throw new AssertionError("No string value should be copied");
        }
        @Override public long CFArrayGetCount(Pointer array) { return 1; }
        @Override public Pointer CFArrayGetValueAtIndex(Pointer array, long index) {
            return pointer(BORROWED_WINDOW);
        }
        @Override public long CFGetTypeID(Pointer value) { return 0; }
        @Override public long CFBooleanGetTypeID() { return 0; }
        @Override public byte CFBooleanGetValue(Pointer value) { return 0; }
        @Override public void CFRelease(Pointer value) { released.add(address(value)); }

        private static Pointer pointer(long address) { return Pointer.createConstant(address); }
        private static long address(Pointer pointer) { return Pointer.nativeValue(pointer); }
    }
}
