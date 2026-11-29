package tech.kayys.batuta.desktop.macos.diagnostics;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class MacOsAccessibilityPermissionProbeTest {
    private final Instant checkedAt = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void classifiesPrivacyDenialWithoutExposingRawProcessOutput() {
        AccessibilityPermissionReport report =
                MacOsAccessibilityPermissionProbe.classifyFailure(checkedAt, "Not authorized (-1743)");

        assertThat(report.status()).isEqualTo(AccessibilityPermissionStatus.DENIED);
        assertThat(report.diagnostic()).contains("Review Privacy & Security permissions");
        assertThat(report.diagnostic()).doesNotContain("-1743");
    }

    @Test
    void classifiesUnexpectedFailureAsUnknown() {
        AccessibilityPermissionReport report =
                MacOsAccessibilityPermissionProbe.classifyFailure(checkedAt, "some unrelated error");

        assertThat(report.status()).isEqualTo(AccessibilityPermissionStatus.UNKNOWN);
    }

    @Test
    void rejectsNonPositiveTimeout() {
        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> new MacOsAccessibilityPermissionProbe(java.time.Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
