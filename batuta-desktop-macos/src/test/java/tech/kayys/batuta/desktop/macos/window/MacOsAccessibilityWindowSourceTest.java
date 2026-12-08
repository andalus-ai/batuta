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

/** Verifies native output ownership without loading macOS frameworks. */
class MacOsAccessibilityWindowSourceTest {
    private static final long APPLICATION = 1;
    private static final long WINDOWS = 2;
    private static final long UNEXPECTED_OUTPUT = 77;

    @Test
    void releasesUnexpectedOutputWhenAttributeCopyReturnsFailure() {
        FakeNative nativeApi = new FakeNative();
        nativeApi.copyMode = CopyMode.FAIL_AFTER_OUTPUT;
        var source = new MacOsAccessibilityWindowSource(nativeApi, nativeApi);

        assertThatThrownBy(() -> source.listWindows(42))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("could not read");

        assertThat(nativeApi.released).containsExactlyInAnyOrder(
                APPLICATION, nativeApi.attributeKeys.get(0), UNEXPECTED_OUTPUT);
    }

    @Test
    void releasesUnexpectedOutputWhenAttributeCopyThrowsAfterPopulatingIt() {
        FakeNative nativeApi = new FakeNative();
        nativeApi.copyMode = CopyMode.THROW_AFTER_OUTPUT;
        var source = new MacOsAccessibilityWindowSource(nativeApi, nativeApi);

        assertThatThrownBy(() -> source.listWindows(42))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("copy exception");

        assertThat(nativeApi.released).containsExactlyInAnyOrder(
                APPLICATION, nativeApi.attributeKeys.get(0), UNEXPECTED_OUTPUT);
    }

    @Test
    void releasesUnexpectedFocusedWindowOutputAndPriorWindowsWhenCopyFails() {
        FakeNative nativeApi = new FakeNative();
        nativeApi.copyMode = CopyMode.FOCUSED_FAIL_AFTER_OUTPUT;
        var source = new MacOsAccessibilityWindowSource(nativeApi, nativeApi);

        assertThatThrownBy(() -> source.listWindows(42))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("could not read");

        assertThat(nativeApi.released).containsExactlyInAnyOrder(
                APPLICATION, WINDOWS, nativeApi.attributeKeys.get(0),
                nativeApi.attributeKeys.get(1), UNEXPECTED_OUTPUT);
    }

    @Test
    void releasesUnexpectedFocusedWindowOutputAndPriorWindowsWhenCopyThrows() {
        FakeNative nativeApi = new FakeNative();
        nativeApi.copyMode = CopyMode.FOCUSED_THROW_AFTER_OUTPUT;
        var source = new MacOsAccessibilityWindowSource(nativeApi, nativeApi);

        assertThatThrownBy(() -> source.listWindows(42))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("copy exception");

        assertThat(nativeApi.released).containsExactlyInAnyOrder(
                APPLICATION, WINDOWS, nativeApi.attributeKeys.get(0),
                nativeApi.attributeKeys.get(1), UNEXPECTED_OUTPUT);
    }

    private enum CopyMode {
        FAIL_AFTER_OUTPUT, THROW_AFTER_OUTPUT,
        FOCUSED_FAIL_AFTER_OUTPUT, FOCUSED_THROW_AFTER_OUTPUT
    }

    private static final class FakeNative implements
            MacOsAccessibilityWindowSource.AccessibilityApi,
            MacOsAccessibilityWindowSource.CoreFoundation {
        private final Map<Long, String> strings = new HashMap<>();
        private final List<Long> released = new ArrayList<>();
        private final List<Long> attributeKeys = new ArrayList<>();
        private CopyMode copyMode;
        private long nextPointer = 10;

        @Override
        public Pointer AXUIElementCreateApplication(int processIdentifier) {
            return pointer(APPLICATION);
        }

        @Override
        public int AXUIElementCopyAttributeValue(Pointer element, Pointer attribute, PointerByReference value) {
            String name = strings.get(address(attribute));
            if (isFocusedWindowFailure() && "AXWindows".equals(name)) {
                value.setValue(pointer(WINDOWS));
                return 0;
            }
            if (!"AXWindows".equals(name) && !"AXFocusedWindow".equals(name)) {
                throw new AssertionError("Unexpected attribute requested: " + name);
            }
            if (isFocusedWindowFailure() && "AXFocusedWindow".equals(name)
                    || !isFocusedWindowFailure() && "AXWindows".equals(name)) {
                value.setValue(pointer(UNEXPECTED_OUTPUT));
                if (copyMode == CopyMode.THROW_AFTER_OUTPUT
                        || copyMode == CopyMode.FOCUSED_THROW_AFTER_OUTPUT) {
                    throw new IllegalStateException("copy exception");
                }
                return -25200;
            }
            throw new AssertionError("Unexpected copy sequence for " + name);
        }

        private boolean isFocusedWindowFailure() {
            return copyMode == CopyMode.FOCUSED_FAIL_AFTER_OUTPUT
                    || copyMode == CopyMode.FOCUSED_THROW_AFTER_OUTPUT;
        }

        @Override public int AXValueGetType(Pointer value) { return 0; }
        @Override public byte AXValueGetValue(Pointer value, int type, Structure output) { return 0; }

        @Override
        public Pointer CFStringCreateWithCString(Pointer allocator, String value, int encoding) {
            long address = nextPointer++;
            strings.put(address, value);
            attributeKeys.add(address);
            return pointer(address);
        }

        @Override public byte CFStringGetCString(Pointer value, byte[] buffer, long bufferSize, int encoding) {
            return 0;
        }
        @Override public long CFArrayGetCount(Pointer array) { return 0; }
        @Override public Pointer CFArrayGetValueAtIndex(Pointer array, long index) { return Pointer.NULL; }
        @Override public long CFGetTypeID(Pointer value) { return 0; }
        @Override public long CFBooleanGetTypeID() { return 0; }
        @Override public byte CFBooleanGetValue(Pointer value) { return 0; }
        @Override public void CFRelease(Pointer value) { released.add(address(value)); }

        private static Pointer pointer(long address) { return Pointer.createConstant(address); }
        private static long address(Pointer pointer) { return Pointer.nativeValue(pointer); }
    }
}
