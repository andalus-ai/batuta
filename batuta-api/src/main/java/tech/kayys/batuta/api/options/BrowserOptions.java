package tech.kayys.batuta.api.options;

import tech.kayys.batuta.api.id.ProfileId;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Immutable set of options used by a
 * {@link tech.kayys.batuta.api.runtime.BrowserFactory}
 * to launch a new browser instance or connect to a remote one.
 *
 * <p>
 * Instances are created via {@link #builder(BrowserType)}.
 *
 * @param browserType       which engine to launch/connect to
 * @param launchMode        headless or headed
 * @param executablePath    optional override of the browser executable path
 * @param remoteEndpoint    optional remote debugging/connect endpoint, required
 *                          when {@code browserType == REMOTE}
 * @param navigationTimeout default timeout applied to navigation and action
 *                          waits
 * @param viewport          default viewport size for new pages
 * @param userAgent         optional user-agent override
 * @param locale            optional locale, e.g. {@code "en-US"}
 * @param timezoneId        optional IANA timezone id, e.g.
 *                          {@code "Asia/Jakarta"}
 * @param proxy             optional proxy configuration
 * @param args              extra native browser launch arguments
 * @param env               extra environment variables passed to the browser
 *                          process
 * @param profileId         optional persisted profile to reuse (cookies,
 *                          storage state, user data dir)
 * @param ignoreHttpsErrors whether TLS certificate errors should be ignored
 * @param recordVideo       whether to record session video, if the provider
 *                          supports it
 * @param recordHar         whether to record a HAR file, if the provider
 *                          supports it
 */
public record BrowserOptions(
        BrowserType browserType,
        LaunchMode launchMode,
        Optional<String> executablePath,
        Optional<String> remoteEndpoint,
        Duration navigationTimeout,
        ViewportSize viewport,
        Optional<String> userAgent,
        Optional<String> locale,
        Optional<String> timezoneId,
        Optional<ProxyConfig> proxy,
        List<String> args,
        Map<String, String> env,
        Optional<ProfileId> profileId,
        boolean ignoreHttpsErrors,
        boolean recordVideo,
        boolean recordHar) {

    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(30);

    public BrowserOptions {
        Objects.requireNonNull(browserType, "browserType must not be null");
        Objects.requireNonNull(launchMode, "launchMode must not be null");
        executablePath = executablePath == null ? Optional.empty() : executablePath;
        remoteEndpoint = remoteEndpoint == null ? Optional.empty() : remoteEndpoint;
        navigationTimeout = navigationTimeout == null ? DEFAULT_TIMEOUT : navigationTimeout;
        viewport = viewport == null ? ViewportSize.DEFAULT : viewport;
        userAgent = userAgent == null ? Optional.empty() : userAgent;
        locale = locale == null ? Optional.empty() : locale;
        timezoneId = timezoneId == null ? Optional.empty() : timezoneId;
        proxy = proxy == null ? Optional.empty() : proxy;
        args = args == null ? List.of() : List.copyOf(args);
        env = env == null ? Map.of() : Map.copyOf(env);
        profileId = profileId == null ? Optional.empty() : profileId;

        if (browserType == BrowserType.REMOTE && remoteEndpoint.isEmpty()) {
            throw new IllegalArgumentException("remoteEndpoint is required when browserType is REMOTE");
        }
    }

    public static Builder builder(BrowserType browserType) {
        return new Builder(browserType);
    }

    /**
     * Mutable builder for {@link BrowserOptions}. Kept as a dedicated,
     * instantiable inner class (not a static utility class) so that
     * construction of a deeply-optional-field record stays readable.
     */
    public static final class Builder {
        private final BrowserType browserType;
        private LaunchMode launchMode = LaunchMode.HEADLESS;
        private String executablePath;
        private String remoteEndpoint;
        private Duration navigationTimeout = DEFAULT_TIMEOUT;
        private ViewportSize viewport = ViewportSize.DEFAULT;
        private String userAgent;
        private String locale;
        private String timezoneId;
        private ProxyConfig proxy;
        private final List<String> args = new java.util.ArrayList<>();
        private final Map<String, String> env = new LinkedHashMap<>();
        private ProfileId profileId;
        private boolean ignoreHttpsErrors;
        private boolean recordVideo;
        private boolean recordHar;

        private Builder(BrowserType browserType) {
            this.browserType = Objects.requireNonNull(browserType, "browserType must not be null");
        }

        public Builder launchMode(LaunchMode value) {
            this.launchMode = value;
            return this;
        }

        public Builder executablePath(String value) {
            this.executablePath = value;
            return this;
        }

        public Builder remoteEndpoint(String value) {
            this.remoteEndpoint = value;
            return this;
        }

        public Builder navigationTimeout(Duration value) {
            this.navigationTimeout = value;
            return this;
        }

        public Builder viewport(ViewportSize value) {
            this.viewport = value;
            return this;
        }

        public Builder userAgent(String value) {
            this.userAgent = value;
            return this;
        }

        public Builder locale(String value) {
            this.locale = value;
            return this;
        }

        public Builder timezoneId(String value) {
            this.timezoneId = value;
            return this;
        }

        public Builder proxy(ProxyConfig value) {
            this.proxy = value;
            return this;
        }

        public Builder addArg(String arg) {
            this.args.add(arg);
            return this;
        }

        public Builder putEnv(String key, String value) {
            this.env.put(key, value);
            return this;
        }

        public Builder profileId(ProfileId value) {
            this.profileId = value;
            return this;
        }

        public Builder ignoreHttpsErrors(boolean value) {
            this.ignoreHttpsErrors = value;
            return this;
        }

        public Builder recordVideo(boolean value) {
            this.recordVideo = value;
            return this;
        }

        public Builder recordHar(boolean value) {
            this.recordHar = value;
            return this;
        }

        public BrowserOptions build() {
            return new BrowserOptions(
                    browserType,
                    launchMode,
                    Optional.ofNullable(executablePath),
                    Optional.ofNullable(remoteEndpoint),
                    navigationTimeout,
                    viewport,
                    Optional.ofNullable(userAgent),
                    Optional.ofNullable(locale),
                    Optional.ofNullable(timezoneId),
                    Optional.ofNullable(proxy),
                    args,
                    env,
                    Optional.ofNullable(profileId),
                    ignoreHttpsErrors,
                    recordVideo,
                    recordHar);
        }
    }
}
