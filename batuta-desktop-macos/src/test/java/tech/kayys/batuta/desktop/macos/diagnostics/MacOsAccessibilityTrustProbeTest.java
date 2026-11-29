package tech.kayys.batuta.desktop.macos.diagnostics;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

class MacOsAccessibilityTrustProbeTest {
    private final Instant checkedAt = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void mapsTrustedNativeResultToGranted() {
        var report = MacOsAccessibilityTrustProbe.fromNativeResult(true, checkedAt);

        assertThat(report.status()).isEqualTo(AccessibilityPermissionStatus.GRANTED);
        assertThat(report.diagnostic()).isEmpty();
    }

    @Test
    void mapsUntrustedNativeResultToDeniedWithActionableGuidance() {
        var report = MacOsAccessibilityTrustProbe.fromNativeResult(false, checkedAt);

        assertThat(report.status()).isEqualTo(AccessibilityPermissionStatus.DENIED);
        assertThat(report.diagnostic())
                .hasValueSatisfying(message -> assertThat(message).contains("Privacy & Security > Accessibility"));
    }

    @Test
    void reportsNativeFrameworkFailureAsUnavailableRatherThanDenied() {
        var probe = new MacOsAccessibilityTrustProbe(() -> true, () -> {
            throw new UnsatisfiedLinkError("native framework details");
        });

        var report = probe.check();

        assertThat(report.status()).isEqualTo(AccessibilityPermissionStatus.UNAVAILABLE);
        assertThat(report.diagnostic())
                .hasValueSatisfying(message -> assertThat(message).contains("framework could not be queried"));
        assertThat(report.diagnostic().orElseThrow()).doesNotContain("native framework details");
    }

    @Test
    void doesNotLoadNativeFrameworkOffMacOs() {
        AtomicBoolean nativeCall = new AtomicBoolean();
        var probe = new MacOsAccessibilityTrustProbe(() -> false, () -> {
            nativeCall.set(true);
            return true;
        });

        var report = probe.check();

        assertThat(report.status()).isEqualTo(AccessibilityPermissionStatus.UNAVAILABLE);
        assertThat(nativeCall).isFalse();
    }
}
