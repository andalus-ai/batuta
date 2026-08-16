package tech.kayys.batuta.api.error;

import java.util.Objects;

/**
 * Plain, serializable representation of a {@link BrowserException}, safe
 * to embed in an {@code ActionResult}, MCP tool error payload, or event.
 *
 * @param code      stable machine-readable error code
 * @param message   human-readable message; may be {@code null}
 * @param retryable whether retrying the originating operation unchanged may
 *                  succeed
 */
public record BrowserErrorDetail(BrowserErrorCode code, String message, boolean retryable) {

    public BrowserErrorDetail {
        Objects.requireNonNull(code, "code must not be null");
    }
}
