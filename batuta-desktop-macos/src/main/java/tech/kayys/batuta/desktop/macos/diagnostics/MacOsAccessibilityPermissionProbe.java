package tech.kayys.batuta.desktop.macos.diagnostics;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * Performs an explicit, bounded check using macOS System Events.
 *
 * <p>This check may cause macOS to display its normal Automation/Accessibility
 * consent prompt. It is never run during provider discovery or class loading.</p>
 */
public final class MacOsAccessibilityPermissionProbe {
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(5);
    private static final String SCRIPT =
            "tell application \"System Events\" to get name of first process";

    private final Duration timeout;

    public MacOsAccessibilityPermissionProbe() {
        this(DEFAULT_TIMEOUT);
    }

    public MacOsAccessibilityPermissionProbe(Duration timeout) {
        if (timeout == null || timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException("timeout must be positive");
        }
        this.timeout = timeout;
    }

    public AccessibilityPermissionReport check() {
        Instant checkedAt = Instant.now();
        if (!isMacOs()) {
            return report(AccessibilityPermissionStatus.UNAVAILABLE, checkedAt,
                    "Accessibility permission probing is available only on macOS.");
        }

        Process process;
        try {
            process = new ProcessBuilder("osascript", "-e", SCRIPT)
                    .redirectErrorStream(true)
                    .start();
        } catch (IOException exception) {
            return report(AccessibilityPermissionStatus.UNAVAILABLE, checkedAt,
                    "Could not start osascript: " + exception.getClass().getSimpleName());
        }

        try {
            boolean completed = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
            if (!completed) {
                process.destroyForcibly();
                return report(AccessibilityPermissionStatus.UNKNOWN, checkedAt,
                        "The permission probe timed out.");
            }
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
            if (process.exitValue() == 0) {
                return report(AccessibilityPermissionStatus.GRANTED, checkedAt, null);
            }
            return classifyFailure(checkedAt, output);
        } catch (InterruptedException exception) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            return report(AccessibilityPermissionStatus.UNKNOWN, checkedAt,
                    "The permission probe was interrupted.");
        } catch (IOException exception) {
            process.destroyForcibly();
            return report(AccessibilityPermissionStatus.UNKNOWN, checkedAt,
                    "Could not read the permission probe result.");
        }
    }

    static AccessibilityPermissionReport classifyFailure(Instant checkedAt, String output) {
        String message = output == null ? "" : output;
        if (message.contains("-1743") || message.contains("-25211")
                || message.toLowerCase().contains("not authorized")
                || message.toLowerCase().contains("assistive access")) {
            return report(AccessibilityPermissionStatus.DENIED, checkedAt,
                    "macOS denied access to System Events. Review Privacy & Security permissions.");
        }
        return report(AccessibilityPermissionStatus.UNKNOWN, checkedAt,
                "System Events returned an unexpected result.");
    }

    private static AccessibilityPermissionReport report(
            AccessibilityPermissionStatus status, Instant checkedAt, String diagnostic) {
        return new AccessibilityPermissionReport(status, checkedAt, Optional.ofNullable(diagnostic));
    }

    private static boolean isMacOs() {
        return System.getProperty("os.name", "").toLowerCase().contains("mac");
    }
}
