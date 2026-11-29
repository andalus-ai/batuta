package tech.kayys.batuta.desktop.macos.diagnostics;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class MacOsAutomationPermissionProbeTest {
    private final Instant checkedAt = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void classifiesAutomationDenialWithoutExposingRawProcessOutput() {
        AutomationPermissionReport report =
                MacOsAutomationPermissionProbe.classifyFailure(checkedAt, "Not authorized (-1743)");

        assertThat(report.status()).isEqualTo(AutomationPermissionStatus.DENIED);
        assertThat(report.diagnostic())
                .hasValueSatisfying(message -> assertThat(message).contains("Privacy & Security > Automation"));
        assertThat(report.diagnostic().orElseThrow()).doesNotContain("-1743");
    }

    @Test
    void classifiesUnexpectedFailureAsUnknown() {
        AutomationPermissionReport report =
                MacOsAutomationPermissionProbe.classifyFailure(checkedAt, "some unrelated error");

        assertThat(report.status()).isEqualTo(AutomationPermissionStatus.UNKNOWN);
    }

    @Test
    void rejectsNonPositiveTimeout() {
        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> new MacOsAutomationPermissionProbe(java.time.Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
