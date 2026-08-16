package tech.kayys.batuta.api.id;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SessionIdTest {

    @Test
    void rejectsNullValue() {
        assertThatThrownBy(() -> new SessionId(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void rejectsBlankValue() {
        assertThatThrownBy(() -> new SessionId("   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("blank");
    }

    @Test
    void acceptsNonBlankValue() {
        SessionId id = new SessionId("abc-123");
        assertThat(id.value()).isEqualTo("abc-123");
        assertThat(id.toString()).isEqualTo("abc-123");
    }

    @Test
    void newIdGeneratesUniqueValues() {
        SessionId a = SessionId.newId();
        SessionId b = SessionId.newId();
        assertThat(a).isNotEqualTo(b);
    }

    @Test
    void equalityIsValueBased() {
        assertThat(new SessionId("same")).isEqualTo(new SessionId("same"));
    }
}
