package tech.kayys.batuta.api.options;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BrowserOptionsTest {

    @Test
    void remoteBrowserTypeRequiresRemoteEndpoint() {
        assertThatThrownBy(() -> BrowserOptions.builder(BrowserType.REMOTE).build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("remoteEndpoint");
    }

    @Test
    void remoteBrowserTypeAcceptsEndpoint() {
        BrowserOptions options = BrowserOptions.builder(BrowserType.REMOTE)
                .remoteEndpoint("ws://localhost:9222")
                .build();

        assertThat(options.remoteEndpoint()).contains("ws://localhost:9222");
    }

    @Test
    void appliesSensibleDefaults() {
        BrowserOptions options = BrowserOptions.builder(BrowserType.CHROMIUM).build();

        assertThat(options.launchMode()).isEqualTo(LaunchMode.HEADLESS);
        assertThat(options.navigationTimeout()).isEqualTo(BrowserOptions.DEFAULT_TIMEOUT);
        assertThat(options.viewport()).isEqualTo(ViewportSize.DEFAULT);
        assertThat(options.args()).isEmpty();
        assertThat(options.env()).isEmpty();
        assertThat(options.profileId()).isEmpty();
    }

    @Test
    void builderCollectsArgsAndEnv() {
        BrowserOptions options = BrowserOptions.builder(BrowserType.CHROMIUM)
                .addArg("--disable-gpu")
                .addArg("--no-sandbox")
                .putEnv("LANG", "en_US.UTF-8")
                .navigationTimeout(Duration.ofSeconds(10))
                .build();

        assertThat(options.args()).containsExactly("--disable-gpu", "--no-sandbox");
        assertThat(options.env()).containsEntry("LANG", "en_US.UTF-8");
        assertThat(options.navigationTimeout()).isEqualTo(Duration.ofSeconds(10));
    }

    @Test
    void viewportRejectsNonPositiveDimensions() {
        assertThatThrownBy(() -> new ViewportSize(0, 600)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ViewportSize(800, -1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void capabilitiesSupportsChecksSupportedTypesSet() {
        BrowserCapabilities capabilities = new BrowserCapabilities(
                "playwright",
                java.util.Set.of(BrowserType.CHROMIUM, BrowserType.FIREFOX),
                true, true, true, true, true, true, true, true, true, true,
                8);

        assertThat(capabilities.supports(BrowserType.CHROMIUM)).isTrue();
        assertThat(capabilities.supports(BrowserType.WEBKIT)).isFalse();
    }
}
