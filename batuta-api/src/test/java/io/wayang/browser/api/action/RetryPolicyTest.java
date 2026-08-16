package tech.kayys.batuta.api.action;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RetryPolicyTest {

    @Test
    void rejectsZeroOrNegativeMaxAttempts() {
        assertThatThrownBy(() -> new RetryPolicy(0, Duration.ofMillis(100), 2.0, Duration.ofSeconds(1), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("maxAttempts");
    }

    @Test
    void rejectsSubOneBackoffMultiplier() {
        assertThatThrownBy(() -> new RetryPolicy(3, Duration.ofMillis(100), 0.5, Duration.ofSeconds(1), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("backoffMultiplier");
    }

    @Test
    void firstAttemptHasNoBackoff() {
        assertThat(RetryPolicy.DEFAULT.backoffFor(1)).isEqualTo(Duration.ZERO);
    }

    @Test
    void backoffGrowsExponentiallyUpToMax() {
        RetryPolicy policy = new RetryPolicy(5, Duration.ofMillis(100), 2.0, Duration.ofSeconds(1), null);

        assertThat(policy.backoffFor(2)).isEqualTo(Duration.ofMillis(100));
        assertThat(policy.backoffFor(3)).isEqualTo(Duration.ofMillis(200));
        assertThat(policy.backoffFor(4)).isEqualTo(Duration.ofMillis(400));
        // would be 800ms at attempt 5, still under the 1s cap
        assertThat(policy.backoffFor(5)).isEqualTo(Duration.ofMillis(800));
        // would be 1600ms at attempt 6, clamped to the 1s cap
        assertThat(policy.backoffFor(6)).isEqualTo(Duration.ofSeconds(1));
    }

    @Test
    void noneRetryPolicyAllowsExactlyOneAttempt() {
        assertThat(RetryPolicy.NONE.maxAttempts()).isEqualTo(1);
    }
}
