package tech.kayys.batuta.desktop.macos.control;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.PointerByReference;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import tech.kayys.batuta.desktop.api.control.ControlRole;

/** Bounded AXUIElement tree walker. Native references are retained while queued and released on exit. */
final class MacOsAccessibilityTreeSourceAdapter implements MacOsAccessibilityTreeSource {
    private static final int AX_SUCCESS = 0;
    private static final int AX_ERROR_API_DISABLED = -25211;
    private static final int AX_ERROR_NO_VALUE = -25212;
    private static final int UTF8_ENCODING = 0x08000100;

    private final AccessibilityApi ax;
    private final CoreFoundation cf;

    MacOsAccessibilityTreeSourceAdapter() {
        this(
                Native.load("/System/Library/Frameworks/ApplicationServices.framework/ApplicationServices",
                        AccessibilityApi.class),
                Native.load("/System/Library/Frameworks/CoreFoundation.framework/CoreFoundation",
                        CoreFoundation.class));
    }

    MacOsAccessibilityTreeSourceAdapter(AccessibilityApi ax, CoreFoundation cf) {
        this.ax = ax;
        this.cf = cf;
    }

    @Override
    public List<MacOsControlSnapshot> readTree(
            int processIdentifier, int windowIndex, MacOsAccessibilityTreeLimits limits) {
        return readTreeInternal(processIdentifier, windowIndex, null, limits);
    }

    @Override
    public List<MacOsControlSnapshot> readTree(
            int processIdentifier, int windowIndex, String expectedWindowAccessibilityIdentifier,
            MacOsAccessibilityTreeLimits limits) {
        if (expectedWindowAccessibilityIdentifier == null || expectedWindowAccessibilityIdentifier.isBlank()) {
            throw new IllegalArgumentException("A stable window AXIdentifier is required.");
        }
        return readTreeInternal(processIdentifier, windowIndex, expectedWindowAccessibilityIdentifier, limits);
    }

    private List<MacOsControlSnapshot> readTreeInternal(
            int processIdentifier, int windowIndex, String expectedWindowAccessibilityIdentifier,
            MacOsAccessibilityTreeLimits limits) {
        if (processIdentifier <= 0 || windowIndex < 0) {
            throw new IllegalArgumentException("A positive process identifier and non-negative window index are required.");
        }
        Pointer application = ax.AXUIElementCreateApplication(processIdentifier);
        requirePointer(application, "macOS could not create an Accessibility reference for the application.");
        List<Pointer> ownedReferences = new ArrayList<>();
        try {
            Pointer windows = copyAttribute(application, "AXWindows");
            if (isNull(windows)) return List.of();
            ownedReferences.add(windows);
            Pointer window;
            if (expectedWindowAccessibilityIdentifier == null) {
                long windowCount = cf.CFArrayGetCount(windows);
                if (windowIndex >= windowCount) return List.of();
                window = cf.CFArrayGetValueAtIndex(windows, windowIndex);
                requirePointer(window, "macOS returned an invalid window reference.");
            } else {
                window = resolveWindowByAccessibilityIdentifier(windows, expectedWindowAccessibilityIdentifier);
            }
            cf.CFRetain(window);
            ownedReferences.add(window);

            ArrayDeque<Node> pending = new ArrayDeque<>();
            pending.push(new Node(window, null, 0, "0"));
            Set<Long> visited = new HashSet<>();
            List<MacOsControlSnapshot> snapshots = new ArrayList<>();
            while (!pending.isEmpty() && snapshots.size() < limits.maxNodes()) {
                Node node = pending.pop();
                long address = Pointer.nativeValue(node.element());
                if (!visited.add(address)) continue;

                snapshots.add(readSnapshot(node));
                if (node.depth() >= limits.maxDepth()) continue;

                Pointer children = copyAttribute(node.element(), "AXChildren");
                if (isNull(children)) continue;
                ownedReferences.add(children);
                long childCount = cf.CFArrayGetCount(children);
                List<Node> childNodes = new ArrayList<>((int) Math.min(childCount, limits.maxNodes()));
                long remainingBudget = limits.maxNodes() - snapshots.size() - pending.size();
                for (long index = 0; index < childCount && childNodes.size() < remainingBudget; index++) {
                    Pointer child = cf.CFArrayGetValueAtIndex(children, index);
                    if (isNull(child)) continue;
                    long childAddress = Pointer.nativeValue(child);
                    if (visited.contains(childAddress)) continue;
                    cf.CFRetain(child);
                    ownedReferences.add(child);
                    String childId = node.id() + "." + index;
                    childNodes.add(new Node(child, node.id(), node.depth() + 1, childId));
                }
                // Reverse push preserves the accessibility provider's child order.
                for (int index = childNodes.size() - 1; index >= 0; index--) {
                    pending.push(childNodes.get(index));
                }
            }
            return List.copyOf(snapshots);
        } finally {
            for (int index = ownedReferences.size() - 1; index >= 0; index--) {
                release(ownedReferences.get(index));
            }
            release(application);
        }
    }

    private Pointer resolveWindowByAccessibilityIdentifier(Pointer windows, String expectedIdentifier) {
        Pointer match = null;
        int matches = 0;
        long count = cf.CFArrayGetCount(windows);
        for (long index = 0; index < count; index++) {
            Pointer candidate = cf.CFArrayGetValueAtIndex(windows, index);
            requirePointer(candidate, "macOS returned an invalid window reference.");
            Optional<String> identifier = readStringAttribute(candidate, "AXIdentifier")
                    .filter(value -> !value.isBlank());
            if (identifier.filter(expectedIdentifier::equals).isPresent()) {
                matches++;
                if (matches == 1) match = candidate;
            }
        }
        if (matches != 1) {
            throw new IllegalStateException(
                    "The requested window AXIdentifier is missing or ambiguous; rediscover the window.");
        }
        return match;
    }

    private MacOsControlSnapshot readSnapshot(Node node) {
        String nativeRole = readStringAttribute(node.element(), "AXRole").orElse("");
        String name = firstPresent(
                readStringAttribute(node.element(), "AXTitle"),
                readStringAttribute(node.element(), "AXDescription"),
                readStringAttribute(node.element(), "AXHelp")).orElse("");
        Optional<String> value = readStringAttribute(node.element(), "AXValue");
        boolean enabled = readBooleanAttribute(node.element(), "AXEnabled").orElse(true);
        boolean hidden = readBooleanAttribute(node.element(), "AXHidden").orElse(false);
        boolean focused = readBooleanAttribute(node.element(), "AXFocused").orElse(false);
        Optional<String> accessibilityIdentifier = readStringAttribute(node.element(), "AXIdentifier")
                .filter(identifier -> !identifier.isBlank());
        return new MacOsControlSnapshot(
                node.id(), accessibilityIdentifier, Optional.ofNullable(node.parentId()),
                mapRole(nativeRole), name, value, enabled, !hidden, focused);
    }

    private Optional<String> firstPresent(Optional<String> first, Optional<String> second, Optional<String> third) {
        if (first.isPresent() && !first.get().isBlank()) return first;
        if (second.isPresent() && !second.get().isBlank()) return second;
        if (third.isPresent() && !third.get().isBlank()) return third;
        return Optional.empty();
    }

    private ControlRole mapRole(String role) {
        return switch (role) {
            case "AXApplication", "AXWindow" -> role.equals("AXWindow") ? ControlRole.WINDOW : ControlRole.GROUP;
            case "AXGroup", "AXSplitGroup", "AXScrollArea", "AXToolbar", "AXLayoutArea" -> ControlRole.GROUP;
            case "AXButton", "AXPopUpButton", "AXDisclosureTriangle" -> ControlRole.BUTTON;
            case "AXCheckBox" -> ControlRole.CHECKBOX;
            case "AXRadioButton" -> ControlRole.RADIO_BUTTON;
            case "AXTextField", "AXSearchField", "AXComboBox" -> role.equals("AXComboBox")
                    ? ControlRole.COMBO_BOX : ControlRole.TEXT_FIELD;
            case "AXTextArea" -> ControlRole.TEXT_AREA;
            case "AXList" -> ControlRole.LIST;
            case "AXRow" -> ControlRole.TABLE_ROW;
            case "AXListItem" -> ControlRole.LIST_ITEM;
            case "AXMenu", "AXMenuBar" -> ControlRole.MENU;
            case "AXMenuItem", "AXMenuBarItem" -> ControlRole.MENU_ITEM;
            case "AXTab" -> ControlRole.TAB;
            case "AXTabGroup" -> ControlRole.TAB_LIST;
            case "AXLink" -> ControlRole.LINK;
            case "AXImage" -> ControlRole.IMAGE;
            case "AXStaticText" -> ControlRole.LABEL;
            case "AXSlider", "AXIncrementor" -> ControlRole.SLIDER;
            case "AXTable" -> ControlRole.TABLE;
            case "AXOutline" -> ControlRole.TREE;
            case "AXTreeItem" -> ControlRole.TREE_ITEM;
            case "AXCell" -> ControlRole.TABLE_CELL;
            case "AXTree" -> ControlRole.TREE;
            case "AXBrowser", "AXWebArea" -> ControlRole.GROUP;
            default -> ControlRole.UNKNOWN;
        };
    }

    private Pointer copyAttribute(Pointer element, String name) {
        Pointer key = cf.CFStringCreateWithCString(Pointer.NULL, name, UTF8_ENCODING);
        requirePointer(key, "macOS could not create an Accessibility attribute key.");
        try {
            PointerByReference resultValue = new PointerByReference();
            int status;
            try {
                status = ax.AXUIElementCopyAttributeValue(element, key, resultValue);
            } catch (RuntimeException | Error failure) {
                // A native binding may populate the out-parameter before throwing.
                // The caller never receives that value, so release it here.
                release(resultValue.getValue());
                throw failure;
            }
            Pointer copiedValue = resultValue.getValue();
            if (status == AX_SUCCESS) return copiedValue;
            // Defensive: AX normally leaves the out-parameter null on failure, but
            // release it if an implementation populated it before returning an error.
            release(copiedValue);
            if (status == AX_ERROR_NO_VALUE) return Pointer.NULL;
            if (status == AX_ERROR_API_DISABLED) {
                throw new IllegalStateException(
                        "macOS Accessibility access is disabled. Review Privacy & Security > Accessibility.");
            }
            throw new IllegalStateException(
                    "macOS Accessibility attribute read failed with status " + status + ".");
        } finally {
            release(key);
        }
    }

    private Optional<String> readStringAttribute(Pointer element, String name) {
        Pointer value = copyAttribute(element, name);
        if (isNull(value)) return Optional.empty();
        try {
            if (cf.CFGetTypeID(value) != cf.CFStringGetTypeID()) return Optional.empty();
            byte[] buffer = new byte[16_384];
            if (cf.CFStringGetCString(value, buffer, buffer.length, UTF8_ENCODING) == 0) {
                return Optional.empty();
            }
            int length = 0;
            while (length < buffer.length && buffer[length] != 0) length++;
            return Optional.of(new String(buffer, 0, length, StandardCharsets.UTF_8));
        } finally {
            release(value);
        }
    }

    private Optional<Boolean> readBooleanAttribute(Pointer element, String name) {
        Pointer value = copyAttribute(element, name);
        if (isNull(value)) return Optional.empty();
        try {
            if (cf.CFGetTypeID(value) != cf.CFBooleanGetTypeID()) return Optional.empty();
            return Optional.of(cf.CFBooleanGetValue(value) != 0);
        } finally {
            release(value);
        }
    }

    private static void requirePointer(Pointer pointer, String message) {
        if (isNull(pointer)) throw new IllegalStateException(message);
    }

    private static boolean isNull(Pointer pointer) {
        return pointer == null || Pointer.nativeValue(pointer) == 0L;
    }

    private void release(Pointer pointer) {
        if (!isNull(pointer)) cf.CFRelease(pointer);
    }

    private record Node(Pointer element, String parentId, int depth, String id) { }

    interface AccessibilityApi extends Library {
        Pointer AXUIElementCreateApplication(int processIdentifier);
        int AXUIElementCopyAttributeValue(Pointer element, Pointer attribute, PointerByReference value);
    }

    interface CoreFoundation extends Library {
        Pointer CFStringCreateWithCString(Pointer allocator, String value, int encoding);
        byte CFStringGetCString(Pointer value, byte[] buffer, long bufferSize, int encoding);
        long CFStringGetTypeID();
        long CFArrayGetCount(Pointer array);
        Pointer CFArrayGetValueAtIndex(Pointer array, long index);
        long CFGetTypeID(Pointer value);
        long CFBooleanGetTypeID();
        byte CFBooleanGetValue(Pointer value);
        Pointer CFRetain(Pointer value);
        void CFRelease(Pointer value);
    }
}
