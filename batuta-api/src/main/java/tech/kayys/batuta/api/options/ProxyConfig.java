package tech.kayys.batuta.api.options;

import java.util.List;
import java.util.Objects;

/**
 * Outbound proxy configuration for a browser instance or context.
 *
 * @param server     proxy server URI, e.g.
 *                   {@code http://myproxy.example.com:3128}
 * @param username   optional proxy auth username, {@code null} if not required
 * @param password   optional proxy auth password, {@code null} if not required
 * @param bypassList hostnames/domains that should bypass the proxy
 */
public record ProxyConfig(String server, String username, String password, List<String> bypassList) {

    public ProxyConfig {
        Objects.requireNonNull(server, "server must not be null");
        if (server.isBlank()) {
            throw new IllegalArgumentException("server must not be blank");
        }
        bypassList = bypassList == null ? List.of() : List.copyOf(bypassList);
    }

    public static ProxyConfig of(String server) {
        return new ProxyConfig(server, null, null, List.of());
    }
}
