package tech.kayys.batuta.api.session;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * A single browser cookie. Values are treated as sensitive by the
 * session encryption layer described in the platform's security design
 * and should never be logged verbatim.
 *
 * @param name     cookie name
 * @param value    cookie value
 * @param domain   cookie domain
 * @param path     cookie path
 * @param expires  expiry instant, empty for session cookies
 * @param httpOnly whether the cookie is HTTP-only
 * @param secure   whether the cookie requires HTTPS
 * @param sameSite SameSite policy, e.g. {@code "Lax"}, {@code "Strict"},
 *                 {@code "None"}
 */
public record CookieData(
        String name,
        String value,
        String domain,
        String path,
        Optional<Instant> expires,
        boolean httpOnly,
        boolean secure,
        String sameSite) {

    public CookieData {
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(value, "value must not be null");
        Objects.requireNonNull(domain, "domain must not be null");
        path = path == null ? "/" : path;
        expires = expires == null ? Optional.empty() : expires;
        sameSite = sameSite == null ? "Lax" : sameSite;
    }
}
