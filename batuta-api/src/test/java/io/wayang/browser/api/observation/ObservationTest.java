package tech.kayys.batuta.api.observation;

import tech.kayys.batuta.api.id.ObservationId;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ObservationTest {

        @Test
        void rejectsConfidenceOutsideZeroToOne() {
                assertThatThrownBy(() -> new Observation<>(
                                ObservationId.newId(), ObservationType.DOM, Instant.now(), "<html/>", Map.of(), 1.5))
                                .isInstanceOf(IllegalArgumentException.class)
                                .hasMessageContaining("confidence");

                assertThatThrownBy(() -> new Observation<>(
                                ObservationId.newId(), ObservationType.DOM, Instant.now(), "<html/>", Map.of(), -0.1))
                                .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void defaultsNullMetadataToEmptyMap() {
                Observation<String> observation = new Observation<>(
                                ObservationId.newId(), ObservationType.MARKDOWN, Instant.now(), "# Title", null, 1.0);

                assertThat(observation.metadata()).isEmpty();
        }

        @Test
        void metadataIsImmutable() {
                Observation<String> observation = new Observation<>(
                                ObservationId.newId(), ObservationType.CONSOLE, Instant.now(), "log line",
                                Map.of("level", "info"), 1.0);

                assertThatThrownBy(() -> observation.metadata().put("level", "warn"))
                                .isInstanceOf(UnsupportedOperationException.class);
        }
}
