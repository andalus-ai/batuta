package tech.kayys.batuta.desktop.macos.diagnostics;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * Explicitly checks Apple Events Automation access to System Events.
 *
 * <p>This does not check the separate macOS Accessibility trust setting.
 * It may cause the normal Automation consent prompt and is never run during
 * provider discovery or class loading.</p>
 */
public final class MacOsAutomationPermissionProbe {
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(5);
    private static final String SCRIPT =
            "tell application \"System Events\" to get name of first process";

    private final Duration timeout;

    public MacOsAutomationPermissionProbe() {
        this(DEFAULT_TIMEOUT);
    }

    public MacOsAutomationPermissionProbe(Duration timeout) {
        if (timeout == null || timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException("timeout must be positive");
        }
        this.timeout = timeout;
    }

    public AutomationPermissionReport check() {
        Instant checkedAt = Instant.now();
        if (!isMacOs()) {
            return report(AutomationPermissionStatus.UNAVAILABLE, checkedAt,
                    "Apple Events Automation probing is available only on macOS.");
        }

        Process process;
        try {
            process = new ProcessBuilder("osascript", "-e", SCRIPT)
                    .redirectErrorStream(true)
                    .start();
        } catch (IOException exception) {
            return report(AutomationPermissionStatus.UNAVAILABLE, checkedAt,
                    "Could not start osascript: " + exception.getClass().getSimpleName());
        }

        try {
            boolean completed = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
            if (!completed) {
                process.destroyForcibly();
                return report(AutomationPermissionStatus.UNKNOWN, checkedAt,
                        "The Automation permission probe timed out.");
            }
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
            if (process.exitValue() == 0) {
                return report(AutomationPermissionStatus.GRANTED, checkedAt, null);
            }
            return classifyFailure(checkedAt, output);
        } catch (InterruptedException exception) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            return report(AutomationPermissionStatus.UNKNOWN, checkedAt,
                    "The Automation permission probe was interrupted.");
        } catch (IOException exception) {
            process.destroyForcibly();
            return report(AutomationPermissionStatus.UNKNOWN, checkedAt,
                    "Could not read the Automation permission probe result.");
        }
    }

    static AutomationPermissionReport classifyFailure(Instant checkedAt, String output) {
        String message = output == null ? "" : output;
        if (message.contains("-1743") || message.toLowerCase().contains("not authorized")) {
            return report(AutomationPermissionStatus.DENIED, checkedAt,
                    "macOS denied Apple Events access to System Events. Review Privacy & Security > Automation.");
        }
        return report(AutomationPermissionStatus.UNKNOWN, checkedAt,
                "System Events returned an unexpected result.");
    }

    private static AutomationPermissionReport report(
            AutomationPermissionStatus status, Instant checkedAt, String diagnostic) {
        return new AutomationPermissionReport(status, checkedAt, Optional.ofNullable(diagnostic));
    }

    private static boolean isMacOs() {
        return System.getProperty("os.name", "").toLowerCase().contains("mac");
    }
}
