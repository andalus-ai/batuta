package tech.kayys.batuta.desktop.macos.control;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.jna.Pointer;
import com.sun.jna.ptr.PointerByReference;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Exercises the native action boundary with deterministic CoreFoundation/AX fakes. */
class MacOsAccessibilityControlActionSourceTest {
    private static final long APPLICATION = 1;
    private static final long WINDOWS = 2;
    private static final long WINDOW = 3;
    private static final long CHILDREN = 4;
    private static final long CONTROL = 5;
    private static final long OTHER_WINDOW = 6;

    @Test
    void dispatchesOnlyAfterTheExactResolvedElementMatchesExpectedIdentifier() {
        FakeNative nativeApi = new FakeNative("save-button");
        var source = source(nativeApi);

        source.invoke(42, 0, "window-42", "0.0", "save-button");

        assertThat(nativeApi.performedAction).isTrue();
        assertThat(nativeApi.actionTarget).isEqualTo(CONTROL);
        assertThat(nativeApi.performedActionName).isEqualTo("AXPress");
    }

    @Test
    void focusAndValueAssignmentUseTheSameValidatedElementBoundary() {
        FakeNative nativeApi = new FakeNative("search-field");
        var source = source(nativeApi);

        source.focus(42, 0, "window-42", "0.0", "search-field");
        source.setValue(42, 0, "window-42", "0.0", "search-field", "Batuta");

        assertThat(nativeApi.attributeTargets).containsExactly(CONTROL, CONTROL);
        assertThat(nativeApi.attributeNames).containsExactly("AXFocused", "AXValue");
        assertThat(nativeApi.assignedValues).containsExactly("Batuta");
    }

    @Test
    void rejectsChangedIdentifierOnResolvedElementBeforeDispatch() {
        FakeNative nativeApi = new FakeNative("replacement-button");
        var source = source(nativeApi);

        assertThatThrownBy(() -> source.invoke(42, 0, "window-42", "0.0", "save-button"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("identifier changed");

        assertThat(nativeApi.performedAction).isFalse();
    }

    @Test
    void rejectsMissingIdentifierBeforeDispatch() {
        FakeNative nativeApi = new FakeNative(null);
        var source = source(nativeApi);

        assertThatThrownBy(() -> source.invoke(42, 0, "window-42", "0.0", "save-button"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("read AXIdentifier failed");

        assertThat(nativeApi.performedAction).isFalse();
    }

    @Test
    void rejectsInvalidPathBeforeCreatingNativeApplicationReference() {
        FakeNative nativeApi = new FakeNative("save-button");
        var source = source(nativeApi);

        assertThatThrownBy(() -> source.invoke(42, 0, "window-42", "window.0", "save-button"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("tree path");

        assertThat(nativeApi.applicationCreated).isFalse();
    }

    @Test
    void resolvesWindowByStableIdentifierAfterNativeWindowOrderChanges() {
        FakeNative nativeApi = new FakeNative("save-button");
        nativeApi.windowIdentifiers = new java.util.ArrayList<>(java.util.List.of("other-window", "window-42"));

        source(nativeApi).invoke(42, 0, "window-42", "0.0", "save-button");

        assertThat(nativeApi.controlParent).isEqualTo(WINDOW);
        assertThat(nativeApi.performedAction).isTrue();
    }

    @Test
    void rejectsDuplicateWindowIdentifiersBeforeDispatch() {
        FakeNative nativeApi = new FakeNative("save-button");
        nativeApi.windowIdentifiers = new java.util.ArrayList<>(java.util.List.of("window-42", "window-42"));

        assertThatThrownBy(() -> source(nativeApi).invoke(42, 0, "window-42", "0.0", "save-button"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("missing or ambiguous");
        assertThat(nativeApi.performedAction).isFalse();
    }

    @Test
    void rejectsWindowWithoutApplicationIdentifierBeforeDispatch() {
        FakeNative nativeApi = new FakeNative("save-button");
        nativeApi.windowIdentifiers = new java.util.ArrayList<>(java.util.List.of(""));

        assertThatThrownBy(() -> source(nativeApi).invoke(42, 0, "window-42", "0.0", "save-button"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("missing or ambiguous");
        assertThat(nativeApi.performedAction).isFalse();
    }

    @Test
    void releasesApplicationWhenWindowAttributeKeyCreationThrows() {
        FakeNative nativeApi = new FakeNative("save-button");
        nativeApi.throwOnStringCreationFor = "AXWindows";

        assertThatThrownBy(() -> source(nativeApi).invoke(
                42, 0, "window-42", "0.0", "save-button"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("string creation failure");

        assertThat(nativeApi.released).containsExactly(APPLICATION);
        assertThat(nativeApi.performedAction).isFalse();
    }

    @Test
    void releasesWindowReferencesWhenIdentityAttributeKeyCreationThrows() {
        FakeNative nativeApi = new FakeNative("save-button");
        nativeApi.throwOnStringCreationFor = "AXIdentifier";

        assertThatThrownBy(() -> source(nativeApi).invoke(
                42, 0, "window-42", "0.0", "save-button"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("string creation failure");

        assertThat(nativeApi.released).contains(APPLICATION, WINDOWS);
        assertThat(nativeApi.released).doesNotHaveDuplicates();
        assertThat(nativeApi.performedAction).isFalse();
    }

    @Test
    void releasesWindowIdentityValueAndTemporaryReferencesWhenDecodingThrows() {
        FakeNative nativeApi = new FakeNative("save-button");
        nativeApi.throwOnWindowIdentifierDecode = true;

        assertThatThrownBy(() -> source(nativeApi).invoke(
                42, 0, "window-42", "0.0", "save-button"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("window identity decode failure");

        assertThat(nativeApi.released).contains(
                APPLICATION, WINDOWS, nativeApi.windowIdentifierPointer);
        assertThat(nativeApi.released).doesNotHaveDuplicates();
        assertThat(nativeApi.performedAction).isFalse();
    }

    @Test
    void releasesWindowIdentityValueWhenTypeInspectionThrows() {
        FakeNative nativeApi = new FakeNative("save-button");
        nativeApi.throwOnWindowIdentifierTypeInspection = true;

        assertThatThrownBy(() -> source(nativeApi).invoke(
                42, 0, "window-42", "0.0", "save-button"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("window identity type inspection failure");

        assertThat(nativeApi.released).contains(
                APPLICATION, WINDOWS, nativeApi.windowIdentifierPointer);
        assertThat(nativeApi.released).doesNotHaveDuplicates();
        assertThat(nativeApi.performedAction).isFalse();
    }

    @Test
    void releasesWindowIdentityValueWhenStringTypeInspectionThrows() {
        FakeNative nativeApi = new FakeNative("save-button");
        nativeApi.throwOnStringTypeInspection = true;

        assertThatThrownBy(() -> source(nativeApi).invoke(
                42, 0, "window-42", "0.0", "save-button"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("string type inspection failure");

        assertThat(nativeApi.released).contains(
                APPLICATION, WINDOWS, nativeApi.windowIdentifierPointer);
        assertThat(nativeApi.released).doesNotHaveDuplicates();
        assertThat(nativeApi.performedAction).isFalse();
    }

    @Test
    void releasesNonStringWindowIdentityValueBeforeRejectingWindow() {
        FakeNative nativeApi = new FakeNative("save-button");
        nativeApi.returnNonStringWindowIdentifierType = true;

        assertThatThrownBy(() -> source(nativeApi).invoke(
                42, 0, "window-42", "0.0", "save-button"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("missing or ambiguous");

        assertThat(nativeApi.released).contains(
                APPLICATION, WINDOWS, nativeApi.windowIdentifierPointer);
        assertThat(nativeApi.released).doesNotHaveDuplicates();
        assertThat(nativeApi.performedAction).isFalse();
    }

    @Test
    void releasesWindowIdentityValueWhenStringDecodingReturnsFalse() {
        FakeNative nativeApi = new FakeNative("save-button");
        nativeApi.returnFalseOnWindowIdentifierDecode = true;

        assertThatThrownBy(() -> source(nativeApi).invoke(
                42, 0, "window-42", "0.0", "save-button"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("missing or ambiguous");

        assertThat(nativeApi.released).contains(
                APPLICATION, WINDOWS, nativeApi.windowIdentifierPointer);
        assertThat(nativeApi.released).doesNotHaveDuplicates();
        assertThat(nativeApi.performedAction).isFalse();
    }

    @Test
    void doesNotReleaseBorrowedWindowWhenRetainThrows() {
        FakeNative nativeApi = new FakeNative("save-button");
        nativeApi.throwOnRetainFor = WINDOW;

        assertThatThrownBy(() -> source(nativeApi).invoke(
                42, 0, "window-42", "0.0", "save-button"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("retain failure");

        assertThat(nativeApi.released).contains(APPLICATION, WINDOWS).doesNotContain(WINDOW);
        assertThat(nativeApi.performedAction).isFalse();
    }

    @Test
    void releasesFirstRetainedCandidateWhenWindowIdentifierIsAmbiguous() {
        FakeNative nativeApi = new FakeNative("save-button");
        nativeApi.windowIdentifiers = new java.util.ArrayList<>(
                java.util.List.of("window-42", "window-42"));

        assertThatThrownBy(() -> source(nativeApi).invoke(
                42, 0, "window-42", "0.0", "save-button"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("missing or ambiguous");

        assertThat(nativeApi.released).contains(APPLICATION, WINDOWS, WINDOW);
        assertThat(nativeApi.released.stream().filter(pointer -> pointer == WINDOW).count()).isEqualTo(1);
        assertThat(nativeApi.performedAction).isFalse();
    }

    @Test
    void releasesPreviouslyRetainedWindowWhenLaterWindowIdentityReadFails() {
        FakeNative nativeApi = new FakeNative("save-button");
        nativeApi.windowIdentifiers = new java.util.ArrayList<>(
                java.util.List.of("window-42", "other-window"));
        nativeApi.failOtherWindowIdentityReadWithOutput = true;

        assertThatThrownBy(() -> source(nativeApi).invoke(
                42, 0, "window-42", "0.0", "save-button"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("status 1");

        assertThat(nativeApi.released).contains(APPLICATION, WINDOWS, WINDOW, 78L);
        assertThat(nativeApi.released).doesNotHaveDuplicates();
        assertThat(nativeApi.performedAction).isFalse();
    }

    @Test
    void releasesResolvedNativeReferencesWhenActionDispatchThrows() {
        FakeNative nativeApi = new FakeNative("save-button");
        nativeApi.throwOnActionDispatch = true;

        assertThatThrownBy(() -> source(nativeApi).invoke(
                42, 0, "window-42", "0.0", "save-button"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("dispatch failure");

        assertThat(nativeApi.released).contains(APPLICATION, WINDOWS, WINDOW, CHILDREN, CONTROL);
        assertThat(nativeApi.released).doesNotHaveDuplicates();
    }

    @Test
    void releasesUnexpectedOutputPointerWhenAttributeReadFails() {
        FakeNative nativeApi = new FakeNative("save-button");
        nativeApi.failChildrenReadWithOutput = true;

        assertThatThrownBy(() -> source(nativeApi).invoke(
                42, 0, "window-42", "0.0", "save-button"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("status 1");

        assertThat(nativeApi.released).contains(77L, APPLICATION, WINDOWS, WINDOW);
        assertThat(nativeApi.released).doesNotHaveDuplicates();
    }

    @Test
    void releasesUnexpectedOutputPointerWhenAttributeCopyThrowsAfterPopulatingIt() {
        FakeNative nativeApi = new FakeNative("save-button");
        nativeApi.throwOnChildrenCopyAfterOutput = true;

        assertThatThrownBy(() -> source(nativeApi).invoke(
                42, 0, "window-42", "0.0", "save-button"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("copy failure after output");

        assertThat(nativeApi.released).contains(79L, APPLICATION, WINDOWS, WINDOW);
        assertThat(nativeApi.released).doesNotHaveDuplicates();
        assertThat(nativeApi.performedAction).isFalse();
    }

    @Test
    void releasesWindowIdentityOutputWhenAttributeCopyThrowsAfterPopulatingIt() {
        FakeNative nativeApi = new FakeNative("save-button");
        nativeApi.throwOnWindowIdentityCopyAfterOutput = true;

        assertThatThrownBy(() -> source(nativeApi).invoke(
                42, 0, "window-42", "0.0", "save-button"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("copy failure after output");

        assertThat(nativeApi.released).contains(
                APPLICATION, WINDOWS, nativeApi.windowIdentifierPointer);
        assertThat(nativeApi.released).doesNotHaveDuplicates();
        assertThat(nativeApi.performedAction).isFalse();
    }

    @Test
    void releasesWindowAndChildArrayWhenChildEnumerationThrows() {
        FakeNative nativeApi = new FakeNative("save-button");
        nativeApi.throwOnChildCount = true;

        assertThatThrownBy(() -> source(nativeApi).invoke(
                42, 0, "window-42", "0.0", "save-button"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("child enumeration failure");

        assertThat(nativeApi.released).contains(APPLICATION, WINDOWS, WINDOW, CHILDREN);
        assertThat(nativeApi.released).doesNotHaveDuplicates();
    }

    private static MacOsAccessibilityControlActionSource source(FakeNative nativeApi) {
        return new MacOsAccessibilityControlActionSource(nativeApi, nativeApi);
    }

    private static final class FakeNative implements
            MacOsAccessibilityControlActionSource.AccessibilityApi,
            MacOsAccessibilityControlActionSource.CoreFoundation {
        private final Map<Long, String> strings = new HashMap<>();
        private final String controlIdentifier;
        private java.util.List<String> windowIdentifiers = new java.util.ArrayList<>(java.util.List.of("window-42"));
        private long controlParent;
        private long nextPointer = 100;
        private boolean applicationCreated;
        private boolean performedAction;
        private boolean throwOnActionDispatch;
        private boolean failChildrenReadWithOutput;
        private boolean throwOnChildCount;
        private boolean throwOnWindowIdentifierDecode;
        private boolean throwOnWindowIdentifierTypeInspection;
        private boolean throwOnStringTypeInspection;
        private boolean returnNonStringWindowIdentifierType;
        private boolean returnFalseOnWindowIdentifierDecode;
        private boolean failOtherWindowIdentityReadWithOutput;
        private boolean throwOnChildrenCopyAfterOutput;
        private boolean throwOnWindowIdentityCopyAfterOutput;
        private long windowIdentifierPointer;
        private String throwOnStringCreationFor;
        private long throwOnRetainFor = -1;
        private final java.util.List<Long> released = new java.util.ArrayList<>();
        private long actionTarget;
        private String performedActionName;
        private final java.util.List<Long> attributeTargets = new java.util.ArrayList<>();
        private final java.util.List<String> attributeNames = new java.util.ArrayList<>();
        private final java.util.List<String> assignedValues = new java.util.ArrayList<>();

        private FakeNative(String controlIdentifier) {
            this.controlIdentifier = controlIdentifier;
        }

        @Override
        public Pointer AXUIElementCreateApplication(int processIdentifier) {
            applicationCreated = true;
            return pointer(APPLICATION);
        }

        @Override
        public int AXUIElementCopyAttributeValue(Pointer element, Pointer attribute, PointerByReference value) {
            String name = string(attribute);
            if (address(element) == APPLICATION && "AXWindows".equals(name)) {
                value.setValue(pointer(WINDOWS));
                return 0;
            }
            if ((address(element) == WINDOW || address(element) == OTHER_WINDOW) && "AXIdentifier".equals(name)) {
                if (address(element) == OTHER_WINDOW && failOtherWindowIdentityReadWithOutput) {
                    value.setValue(pointer(78));
                    return 1;
                }
                String windowId = address(element) == WINDOW ? "window-42" : "other-window";
                Pointer identifier = createString(windowId);
                if (address(element) == WINDOW) windowIdentifierPointer = address(identifier);
                value.setValue(identifier);
                if (address(element) == WINDOW && throwOnWindowIdentityCopyAfterOutput) {
                    throw new IllegalStateException("copy failure after output: AXIdentifier");
                }
                return 0;
            }
            if ((address(element) == WINDOW || address(element) == OTHER_WINDOW) && "AXChildren".equals(name)) {
                controlParent = address(element);
                if (failChildrenReadWithOutput) {
                    value.setValue(pointer(77));
                    return 1;
                }
                value.setValue(pointer(CHILDREN));
                if (throwOnChildrenCopyAfterOutput) {
                    value.setValue(pointer(79));
                    throw new IllegalStateException("copy failure after output: AXChildren");
                }
                return 0;
            }
            if (address(element) == CONTROL && "AXIdentifier".equals(name) && controlIdentifier != null) {
                value.setValue(createString(controlIdentifier));
                return 0;
            }
            return 1;
        }

        @Override
        public int AXUIElementSetAttributeValue(Pointer element, Pointer attribute, Pointer value) {
            attributeTargets.add(address(element));
            String attributeName = string(attribute);
            attributeNames.add(attributeName);
            if ("AXValue".equals(attributeName)) assignedValues.add(string(value));
            return 0;
        }

        @Override
        public int AXUIElementPerformAction(Pointer element, Pointer action) {
            if (throwOnActionDispatch) throw new IllegalStateException("dispatch failure");
            performedAction = true;
            actionTarget = address(element);
            performedActionName = string(action);
            return 0;
        }

        @Override
        public Pointer CFStringCreateWithCString(Pointer allocator, String value, int encoding) {
            if (value.equals(throwOnStringCreationFor)) {
                throw new IllegalStateException("string creation failure: " + value);
            }
            return createString(value);
        }

        @Override
        public Pointer CFBooleanCreate(Pointer allocator, byte value) {
            return pointer(nextPointer++);
        }

        @Override
        public long CFGetTypeID(Pointer value) {
            if (throwOnWindowIdentifierTypeInspection && address(value) == windowIdentifierPointer) {
                throw new IllegalStateException("window identity type inspection failure");
            }
            if (returnNonStringWindowIdentifierType && address(value) == windowIdentifierPointer) return 2;
            return CFStringGetTypeID();
        }

        @Override
        public long CFStringGetTypeID() {
            if (throwOnStringTypeInspection) {
                throw new IllegalStateException("string type inspection failure");
            }
            return 1;
        }

        @Override
        public byte CFStringGetCString(Pointer value, byte[] buffer, long bufferSize, int encoding) {
            if (throwOnWindowIdentifierDecode && address(value) == windowIdentifierPointer) {
                throw new IllegalStateException("window identity decode failure");
            }
            if (returnFalseOnWindowIdentifierDecode && address(value) == windowIdentifierPointer) return 0;
            byte[] bytes = string(value).getBytes(StandardCharsets.UTF_8);
            if (bytes.length + 1 > buffer.length || bytes.length + 1 > bufferSize) return 0;
            System.arraycopy(bytes, 0, buffer, 0, bytes.length);
            buffer[bytes.length] = 0;
            return 1;
        }

        @Override
        public long CFArrayGetCount(Pointer array) {
            long address = address(array);
            if (address == WINDOWS) return windowIdentifiers.size();
            if (address == CHILDREN && throwOnChildCount) {
                throw new IllegalStateException("child enumeration failure");
            }
            if (address == CHILDREN) return 1;
            return 0;
        }

        @Override
        public Pointer CFArrayGetValueAtIndex(Pointer array, long index) {
            long address = address(array);
            if (address == WINDOWS) {
                if (index < 0 || index >= windowIdentifiers.size()) return Pointer.NULL;
                return pointer(windowIdentifiers.get((int) index).equals("window-42")
                        ? WINDOW : OTHER_WINDOW);
            }
            if (index != 0) return Pointer.NULL;
            if (address == CHILDREN) return pointer(CONTROL);
            return Pointer.NULL;
        }

        @Override
        public Pointer CFRetain(Pointer value) {
            if (address(value) == throwOnRetainFor) {
                throw new IllegalStateException("retain failure");
            }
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

        private static Pointer pointer(long address) {
            return Pointer.createConstant(address);
        }

        private static long address(Pointer pointer) {
            return Pointer.nativeValue(pointer);
        }
    }
}
