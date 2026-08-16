package tech.kayys.batuta.api.id;

import java.util.Objects;
import java.util.UUID;

/**
 * Identifies the owning tenant for multi-tenant isolation.
 *
 * @param value the underlying identifier value, never {@code null} or blank
 */
public record TenantId(String value) implements BrowserId {

    public TenantId {
        Objects.requireNonNull(value, "value must not be null");
        if (value.isBlank()) {
            throw new IllegalArgumentException("TenantId value must not be blank");
        }
    }

    /**
     * Generates a new random TenantId backed by a UUID.
     */
    public static TenantId newId() {
        return new TenantId(UUID.randomUUID().toString());
    }

    @Override
    public String toString() {
        return value;
    }
}
