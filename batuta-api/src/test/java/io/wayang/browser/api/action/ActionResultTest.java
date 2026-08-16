package tech.kayys.batuta.api.action;

import tech.kayys.batuta.api.error.BrowserErrorCode;
import tech.kayys.batuta.api.error.BrowserErrorDetail;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ActionResultTest {

    private final Instant started = Instant.parse("2026-07-16T10:00:00Z");
    private final Instant finished = Instant.parse("2026-07-16T10:00:02Z");

    @Test
    void successfulResultMustNotCarryError() {
        assertThatThrownBy(() -> new ActionResult<>(true, "value", started, finished, 1,
                Optional.of(new BrowserErrorDetail(BrowserErrorCode.UNKNOWN, "boom", false)), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("successful result");
    }

    @Test
    void failedResultMustCarryError() {
        assertThatThrownBy(() -> new ActionResult<>(false, null, started, finished, 1, Optional.empty(), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("failed result");
    }

    @Test
    void successFactoryComputesDuration() {
        ActionResult<String> result = ActionResult.success("ok", started, finished, 1);

        assertThat(result.success()).isTrue();
        assertThat(result.value()).isEqualTo("ok");
        assertThat(result.duration()).isEqualTo(Duration.ofSeconds(2));
        assertThat(result.error()).isEmpty();
    }

    @Test
    void failureFactoryCarriesErrorDetail() {
        BrowserErrorDetail detail = new BrowserErrorDetail(BrowserErrorCode.ACTION_TIMEOUT, "timed out", true);
        ActionResult<Void> result = ActionResult.failure(detail, started, finished, 2);

        assertThat(result.success()).isFalse();
        assertThat(result.attempt()).isEqualTo(2);
        assertThat(result.error()).contains(detail);
    }

    @Test
    void rejectsNonPositiveAttempt() {
        assertThatThrownBy(() -> ActionResult.success("x", started, finished, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("attempt");
    }
}
