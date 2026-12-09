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

/** Verifies copied AXValue ownership when geometry decoding fails. */
class MacOsAccessibilityWindowGeometryCleanupTest {
    private static final long APPLICATION = 1;
    private static final long WINDOWS = 2;
    private static final long WINDOW = 3;
    private static final long POSITION = 4;

    @Test
    void releasesCopiedPositionWhenValueTypeReadThrows() {
        FakeNative nativeApi = new FakeNative(Failure.TYPE);
        var source = new MacOsAccessibilityWindowSource(nativeApi, nativeApi);

        assertThatThrownBy(() -> source.listWindows(42))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("AXValueGetType failed");

        assertThat(nativeApi.released).contains(APPLICATION, WINDOWS, POSITION);
        assertThat(nativeApi.released).doesNotContain(WINDOW);
        assertThat(nativeApi.released).containsExactlyInAnyOrderElementsOf(nativeApi.createdOwnedValues());
    }

    @Test
    void releasesCopiedPositionWhenValueReadThrows() {
        FakeNative nativeApi = new FakeNative(Failure.VALUE);
        var source = new MacOsAccessibilityWindowSource(nativeApi, nativeApi);

        assertThatThrownBy(() -> source.listWindows(42))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("AXValueGetValue failed");

        assertThat(nativeApi.released).contains(APPLICATION, WINDOWS, POSITION);
        assertThat(nativeApi.released).doesNotContain(WINDOW);
        assertThat(nativeApi.released).containsExactlyInAnyOrderElementsOf(nativeApi.createdOwnedValues());
    }

    private enum Failure { TYPE, VALUE }

    private static final class FakeNative implements
            MacOsAccessibilityWindowSource.AccessibilityApi,
            MacOsAccessibilityWindowSource.CoreFoundation {
        private final Failure failure;
        private final Map<Long, String> attributes = new HashMap<>();
        private final List<Long> released = new ArrayList<>();
        private final List<Long> keys = new ArrayList<>();
        private long nextKey = 10;

        private FakeNative(Failure failure) {
            this.failure = failure;
        }

        private List<Long> createdOwnedValues() {
            List<Long> owned = new ArrayList<>(keys);
            owned.add(APPLICATION);
            owned.add(WINDOWS);
            owned.add(POSITION);
            return owned;
        }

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
            if ("AXFocusedWindow".equals(name) || "AXTitle".equals(name)
                    || "AXIdentifier".equals(name) || "AXMinimized".equals(name)) {
                return -25212;
            }
            if ("AXPosition".equals(name)) {
                value.setValue(pointer(POSITION));
                return 0;
            }
            throw new AssertionError("Unexpected attribute: " + name);
        }

        @Override
        public int AXValueGetType(Pointer value) {
            if (failure == Failure.TYPE) throw new IllegalStateException("AXValueGetType failed");
            return 1;
        }

        @Override
        public byte AXValueGetValue(Pointer value, int type, Structure output) {
            if (failure == Failure.VALUE) throw new IllegalStateException("AXValueGetValue failed");
            return 1;
        }

        @Override
        public Pointer CFStringCreateWithCString(Pointer allocator, String value, int encoding) {
            long address = nextKey++;
            attributes.put(address, value);
            keys.add(address);
            return pointer(address);
        }

        @Override public byte CFStringGetCString(Pointer value, byte[] buffer, long bufferSize, int encoding) {
            throw new AssertionError("No string value should be copied");
        }
        @Override public long CFArrayGetCount(Pointer array) { return 1; }
        @Override public Pointer CFArrayGetValueAtIndex(Pointer array, long index) { return pointer(WINDOW); }
        @Override public long CFGetTypeID(Pointer value) { return 0; }
        @Override public long CFBooleanGetTypeID() { return 0; }
        @Override public byte CFBooleanGetValue(Pointer value) { return 0; }
        @Override public void CFRelease(Pointer value) { released.add(address(value)); }

        private static Pointer pointer(long address) { return Pointer.createConstant(address); }
        private static long address(Pointer pointer) { return Pointer.nativeValue(pointer); }
    }
}
