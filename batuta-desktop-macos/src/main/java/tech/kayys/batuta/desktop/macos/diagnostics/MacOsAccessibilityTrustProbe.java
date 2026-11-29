package tech.kayys.batuta.desktop.macos.diagnostics;

import com.sun.jna.Library;
import com.sun.jna.Native;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/**
 * Reads the current process's macOS Accessibility trust state using AXIsProcessTrusted.
 *
 * <p>This query does not display a consent prompt and does not grant or modify
 * permissions. It is intentionally separate from Apple Events Automation checks.</p>
 */
public final class MacOsAccessibilityTrustProbe {
    private static final String APPLICATION_SERVICES =
            "/System/Library/Frameworks/ApplicationServices.framework/ApplicationServices";

    private final BooleanSupplier macOs;
    private final BooleanSupplier nativeTrustQuery;

    public MacOsAccessibilityTrustProbe() {
        this(
                () -> System.getProperty("os.name", "").toLowerCase().contains("mac"),
                MacOsAccessibilityTrustProbe::queryNativeTrust);
    }

    MacOsAccessibilityTrustProbe(BooleanSupplier macOs, BooleanSupplier nativeTrustQuery) {
        this.macOs = Objects.requireNonNull(macOs, "macOs");
        this.nativeTrustQuery = Objects.requireNonNull(nativeTrustQuery, "nativeTrustQuery");
    }

    /** Performs the native check only when explicitly invoked. */
    public AccessibilityPermissionReport check() {
        Instant checkedAt = Instant.now();
        if (!macOs.getAsBoolean()) {
            return report(AccessibilityPermissionStatus.UNAVAILABLE, checkedAt,
                    "Accessibility trust checks are available only on macOS.");
        }
        try {
            return fromNativeResult(nativeTrustQuery.getAsBoolean(), checkedAt);
        } catch (LinkageError | SecurityException exception) {
            return report(AccessibilityPermissionStatus.UNAVAILABLE, checkedAt,
                    "The macOS Accessibility framework could not be queried.");
        } catch (RuntimeException exception) {
            return report(AccessibilityPermissionStatus.UNKNOWN, checkedAt,
                    "The macOS Accessibility trust check failed unexpectedly.");
        }
    }

    static AccessibilityPermissionReport fromNativeResult(boolean trusted, Instant checkedAt) {
        if (trusted) {
            return report(AccessibilityPermissionStatus.GRANTED, checkedAt, null);
        }
        return report(AccessibilityPermissionStatus.DENIED, checkedAt,
                "This process is not trusted for Accessibility access. Review Privacy & Security > Accessibility.");
    }

    private static boolean queryNativeTrust() {
        AccessibilityServices services = Native.load(APPLICATION_SERVICES, AccessibilityServices.class);
        return services.AXIsProcessTrusted() != 0;
    }

    private static AccessibilityPermissionReport report(
            AccessibilityPermissionStatus status, Instant checkedAt, String diagnostic) {
        return new AccessibilityPermissionReport(status, checkedAt, Optional.ofNullable(diagnostic));
    }

    private interface AccessibilityServices extends Library {
        byte AXIsProcessTrusted();
    }
}
