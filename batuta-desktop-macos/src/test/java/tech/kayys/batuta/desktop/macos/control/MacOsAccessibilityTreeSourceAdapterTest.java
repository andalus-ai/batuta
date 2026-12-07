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

/** Tests stable window resolution without loading macOS frameworks. */
class MacOsAccessibilityTreeSourceAdapterTest {
    private static final long APPLICATION = 1;
    private static final long WINDOWS = 2;
    private static final long TARGET_WINDOW = 3;
    private static final long OTHER_WINDOW = 4;
    private static final long CHILDREN = 5;
    private static final long FIRST_CHILD = 6;
    private static final long SECOND_CHILD = 7;

    @Test
    void readsTheWindowByIdentifierWhenTheNativeWindowOrderChanges() {
        FakeNative nativeApi = new FakeNative(List.of("other", "target"));
        var adapter = new MacOsAccessibilityTreeSourceAdapter(nativeApi, nativeApi);

        List<MacOsControlSnapshot> result = adapter.readTree(
                42, 0, "target", MacOsAccessibilityTreeLimits.DEFAULT);

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().name()).isEqualTo("Target window");
        assertThat(result.getFirst().role()).isEqualTo(
                tech.kayys.batuta.desktop.api.control.ControlRole.WINDOW);
        assertThat(nativeApi.childrenReads).isEqualTo(1);
        assertThat(nativeApi.retained).contains(TARGET_WINDOW);
    }

    @Test
    void doesNotReleaseBorrowedWindowWhenRetainThrows() {
        FakeNative nativeApi = new FakeNative(List.of("target"));
        nativeApi.throwOnRetainFor = TARGET_WINDOW;
        var adapter = new MacOsAccessibilityTreeSourceAdapter(nativeApi, nativeApi);

        assertThatThrownBy(() -> adapter.readTree(
                42, 0, "target", MacOsAccessibilityTreeLimits.DEFAULT))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("retain failure");

        assertThat(nativeApi.released).contains(APPLICATION, WINDOWS).doesNotContain(TARGET_WINDOW);
        assertThat(nativeApi.childrenReads).isZero();
    }
    @Test
    void releasesPreviouslyRetainedChildrenWhenLaterChildRetainThrows() {
        FakeNative nativeApi = new FakeNative(List.of("target"));
        nativeApi.childPointers = List.of(FIRST_CHILD, SECOND_CHILD);
        nativeApi.throwOnRetainFor = SECOND_CHILD;
        var adapter = new MacOsAccessibilityTreeSourceAdapter(nativeApi, nativeApi);

        assertThatThrownBy(() -> adapter.readTree(
                42, 0, "target", MacOsAccessibilityTreeLimits.DEFAULT))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("retain failure");

        assertThat(nativeApi.retained).contains(TARGET_WINDOW, FIRST_CHILD);
        assertThat(nativeApi.released).contains(APPLICATION, WINDOWS, TARGET_WINDOW, CHILDREN, FIRST_CHILD)
                .doesNotContain(SECOND_CHILD);
    }

    @Test
    void rejectsDuplicateWindowIdentifiersBeforeWalkingAnyWindow() {
        FakeNative nativeApi = new FakeNative(List.of("target", "target"));
        var adapter = new MacOsAccessibilityTreeSourceAdapter(nativeApi, nativeApi);

        assertThatThrownBy(() -> adapter.readTree(
                42, 0, "target", MacOsAccessibilityTreeLimits.DEFAULT))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("missing or ambiguous");

        assertThat(nativeApi.childrenReads).isZero();
    }

    @Test
    void rejectsMissingWindowIdentifierBeforeWalkingAnyWindow() {
        FakeNative nativeApi = new FakeNative(List.of("other"));
        var adapter = new MacOsAccessibilityTreeSourceAdapter(nativeApi, nativeApi);

        assertThatThrownBy(() -> adapter.readTree(
                42, 0, "target", MacOsAccessibilityTreeLimits.DEFAULT))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("missing or ambiguous");

        assertThat(nativeApi.childrenReads).isZero();
    }

    @Test
    void releasesCopiedAttributeWhenStringDecodingThrows() {
        FakeNative nativeApi = new FakeNative(List.of("target"));
        nativeApi.failStringDecode = true;
        var adapter = new MacOsAccessibilityTreeSourceAdapter(nativeApi, nativeApi);

        assertThatThrownBy(() -> adapter.readTree(
                42, 0, "target", MacOsAccessibilityTreeLimits.DEFAULT))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("decode failure");

        assertThat(nativeApi.lastDecodedPointer).isNotZero();
        assertThat(nativeApi.released).contains(nativeApi.lastDecodedPointer);
        assertThat(nativeApi.released).contains(APPLICATION, WINDOWS);
    }

    @Test
    void releasesUnexpectedOutputPointerWhenAttributeReadFails() {
        FakeNative nativeApi = new FakeNative(List.of("target"));
        nativeApi.failChildrenReadWithOutput = true;
        var adapter = new MacOsAccessibilityTreeSourceAdapter(nativeApi, nativeApi);

        assertThatThrownBy(() -> adapter.readTree(
                42, 0, "target", MacOsAccessibilityTreeLimits.DEFAULT))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("status -25200");

        assertThat(nativeApi.released).contains(77L, APPLICATION, WINDOWS);
    }

    @Test
    void releasesUnexpectedOutputPointerWhenAttributeCopyThrowsAfterPopulatingIt() {
        FakeNative nativeApi = new FakeNative(List.of("target"));
        nativeApi.throwChildrenReadAfterOutput = true;
        var adapter = new MacOsAccessibilityTreeSourceAdapter(nativeApi, nativeApi);

        assertThatThrownBy(() -> adapter.readTree(
                42, 0, "target", MacOsAccessibilityTreeLimits.DEFAULT))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("copy exception");

        assertThat(nativeApi.released).contains(78L, APPLICATION, WINDOWS, TARGET_WINDOW);
    }

    @Test
    void releasesApplicationAndWindowArrayWhenWindowEnumerationThrows() {
        FakeNative nativeApi = new FakeNative(List.of("target"));
        nativeApi.throwOnWindowLookup = true;
        var adapter = new MacOsAccessibilityTreeSourceAdapter(nativeApi, nativeApi);

        assertThatThrownBy(() -> adapter.readTree(
                42, 0, "target", MacOsAccessibilityTreeLimits.DEFAULT))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("window enumeration failure");

        assertThat(nativeApi.released).contains(APPLICATION, WINDOWS);
    }

    private static final class FakeNative implements
            MacOsAccessibilityTreeSourceAdapter.AccessibilityApi,
            MacOsAccessibilityTreeSourceAdapter.CoreFoundation {
        private final List<String> windowIdentifiers;
        private final Map<Long, String> strings = new HashMap<>();
        private final List<Long> retained = new ArrayList<>();
        private long nextPointer = 100;
        private int childrenReads;
        private boolean failStringDecode;
        private boolean failChildrenReadWithOutput;
        private boolean throwChildrenReadAfterOutput;
        private boolean throwOnWindowLookup;
        private long throwOnRetainFor = -1;
        private List<Long> childPointers = List.of();
        private long lastDecodedPointer;
        private final List<Long> released = new ArrayList<>();

        private FakeNative(List<String> windowIdentifiers) {
            this.windowIdentifiers = windowIdentifiers;
        }

        @Override
        public Pointer AXUIElementCreateApplication(int processIdentifier) {
            return pointer(APPLICATION);
        }

        @Override
        public int AXUIElementCopyAttributeValue(Pointer element, Pointer attribute, PointerByReference value) {
            String name = string(attribute);
            long target = address(element);
            if (target == APPLICATION && name.equals("AXWindows")) {
                value.setValue(pointer(WINDOWS));
                return 0;
            }
            if ((target == TARGET_WINDOW || target == OTHER_WINDOW) && name.equals("AXIdentifier")) {
                int index = target == TARGET_WINDOW ? windowIdentifiers.indexOf("target")
                        : windowIdentifiers.indexOf("other");
                if (index < 0) return -25212;
                value.setValue(createString(windowIdentifiers.get(index)));
                return 0;
            }
            if ((target == TARGET_WINDOW || target == OTHER_WINDOW) && name.equals("AXRole")) {
                value.setValue(createString("AXWindow"));
                return 0;
            }
            if ((target == TARGET_WINDOW || target == OTHER_WINDOW) && name.equals("AXTitle")) {
                int index = target == TARGET_WINDOW ? windowIdentifiers.indexOf("target")
                        : windowIdentifiers.indexOf("other");
                value.setValue(createString(index < 0 ? "Other window" : "Target window"));
                return 0;
            }
            if ((target == TARGET_WINDOW || target == OTHER_WINDOW) && name.equals("AXChildren")) {
                childrenReads++;
                if (failChildrenReadWithOutput) {
                    value.setValue(pointer(77));
                    return -25200;
                }
                if (throwChildrenReadAfterOutput) {
                    value.setValue(pointer(78));
                    throw new IllegalStateException("copy exception");
                }
                if (!childPointers.isEmpty()) {
                    value.setValue(pointer(CHILDREN));
                    return 0;
                }
            }
            return -25212;
        }

        @Override
        public Pointer CFStringCreateWithCString(Pointer allocator, String value, int encoding) {
            return createString(value);
        }

        @Override
        public byte CFStringGetCString(Pointer value, byte[] buffer, long bufferSize, int encoding) {
            lastDecodedPointer = address(value);
            if (failStringDecode) throw new IllegalStateException("decode failure");
            byte[] bytes = string(value).getBytes(StandardCharsets.UTF_8);
            if (bytes.length + 1 > buffer.length || bytes.length + 1 > bufferSize) return 0;
            System.arraycopy(bytes, 0, buffer, 0, bytes.length);
            buffer[bytes.length] = 0;
            return 1;
        }

        @Override public long CFStringGetTypeID() { return 1; }
        @Override public long CFArrayGetCount(Pointer array) {
            return address(array) == CHILDREN ? childPointers.size() : windowIdentifiers.size();
        }

        @Override
        public Pointer CFArrayGetValueAtIndex(Pointer array, long index) {
            if (address(array) == WINDOWS && throwOnWindowLookup) {
                throw new IllegalStateException("window enumeration failure");
            }
            if (index < 0) return Pointer.NULL;
            if (address(array) == CHILDREN) {
                if (index >= childPointers.size()) return Pointer.NULL;
                return pointer(childPointers.get((int) index));
            }
            if (address(array) != WINDOWS || index >= windowIdentifiers.size()) return Pointer.NULL;
            return pointer(windowIdentifiers.get((int) index).equals("target") ? TARGET_WINDOW : OTHER_WINDOW);
        }

        @Override public long CFGetTypeID(Pointer value) { return 1; }
        @Override public long CFBooleanGetTypeID() { return 2; }
        @Override public byte CFBooleanGetValue(Pointer value) { return 0; }

        @Override
        public Pointer CFRetain(Pointer value) {
            if (address(value) == throwOnRetainFor) {
                throw new IllegalStateException("retain failure");
            }
            retained.add(address(value));
            return value;
        }

        @Override public void CFRelease(Pointer value) { released.add(address(value)); }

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
