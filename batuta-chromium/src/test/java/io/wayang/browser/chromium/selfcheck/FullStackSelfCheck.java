package tech.kayys.batuta.chromium.selfcheck;

import tech.kayys.batuta.api.error.BrowserNavigationException;
import tech.kayys.batuta.api.error.BrowserTimeoutException;
import tech.kayys.batuta.api.session.CookieData;
import tech.kayys.batuta.api.session.NavigationEntry;
import tech.kayys.batuta.chromium.ChromiumBrowserEngineFactory;
import tech.kayys.batuta.chromium.faketools.FakeChromiumMain;
import tech.kayys.batuta.api.options.BrowserOptions;
import tech.kayys.batuta.api.options.BrowserType;
import tech.kayys.batuta.runtime.spi.ContextEngine;
import tech.kayys.batuta.runtime.spi.PageEngine;
import tech.kayys.batuta.runtime.spi.RuntimeEngine;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.time.Duration;
import java.util.List;
import java.util.Set;

/**
 * Drives {@link ChromiumBrowserEngineFactory} end to end: real process
 * spawn ({@link tech.kayys.batuta.chromium.ChromiumProcess}), real port
 * allocation, real {@code /json/version} HTTP polling, real WebSocket CDP
 * session, real engine classes. The only fake is the "Chromium" binary
 * itself ({@link FakeChromiumMain}, run as an actual subprocess) -- there
 * is simply no real Chromium binary available in this sandbox.
 */
public final class FullStackSelfCheck {

    public static void main(String[] args) throws Exception {
        Path wrapper = writeFakeChromiumWrapper();
        int passed = 0;

        BrowserOptions options = BrowserOptions.builder(BrowserType.CHROMIUM)
                .executablePath(wrapper.toString())
                .navigationTimeout(Duration.ofSeconds(5))
                .build();

        RuntimeEngine runtime = new ChromiumBrowserEngineFactory().launch(options);
        try {
            check("runtime is running after launch", runtime.isRunning());
            passed++;

            ContextEngine context = runtime.newContext(options);
            try {
                check("context is not closed", !context.isClosed());
                passed++;

                PageEngine page = context.newPage();
                try {
                    NavigationEntry entry = page.navigate("https://example.com", Duration.ofSeconds(5));
                    check("navigate() returns the post-redirect url", "https://example.com/".equals(entry.url()));
                    check("navigate() returns the title", "Example Domain".equals(entry.title()));
                    passed += 2;

                    check("currentUrl() matches", "https://example.com/".equals(page.currentUrl()));
                    check("currentTitle() matches", "Example Domain".equals(page.currentTitle()));
                    passed += 2;

                    String html = page.content();
                    check("content() returns the fake document", html.contains("fake"));
                    passed++;

                    Double result = page.evaluate("1 + 1", Double.class);
                    check("evaluate() returns 2.0", Double.valueOf(2.0).equals(result));
                    passed++;

                    try {
                        page.evaluate("throw new Error('boom')", String.class);
                        check("evaluate() exception should have thrown", false);
                    } catch (tech.kayys.batuta.api.error.BrowserActionException e) {
                        check("evaluate() exception surfaced as BrowserActionException", true);
                    }
                    passed++;

                    List<CookieData> cookies = context.cookies();
                    check("cookies() returns the fake session cookie",
                            cookies.stream().anyMatch(c -> "session".equals(c.name())));
                    passed++;

                    context.grantPermissions(List.of("geolocation"));
                    context.setGeolocation(51.5, -0.12);
                    check("grantPermissions/setGeolocation completed without throwing", true);
                    passed++;
                } finally {
                    page.close();
                }
                check("page reports closed after close()", page.isClosed());
                passed++;

                // A second page in the same context should still work, and should
                // exercise the failure paths this fake server scripts.
                PageEngine second = context.newPage();
                try {
                    try {
                        second.navigate("https://broken.example", Duration.ofSeconds(5));
                        check("broken navigation should have thrown", false);
                    } catch (BrowserNavigationException e) {
                        check("broken navigation surfaced as BrowserNavigationException", true);
                    }
                    passed++;

                    try {
                        second.navigate("https://block.example", Duration.ofMillis(400));
                        check("stalled navigation should have thrown", false);
                    } catch (BrowserTimeoutException e) {
                        check("stalled navigation surfaced as BrowserTimeoutException", true);
                    }
                    passed++;
                } finally {
                    second.close();
                }
            } finally {
                context.close();
            }
            check("context reports closed after close()", context.isClosed());
            passed++;
        } finally {
            runtime.shutdown();
        }
        check("runtime reports not running after shutdown()", !runtime.isRunning());
        passed++;

        System.out.println("FullStackSelfCheck: " + passed + " checks passed");
    }

    private static void check(String description, boolean condition) {
        if (!condition) {
            throw new AssertionError(description);
        }
        System.out.println("  ok - " + description);
    }

    /**
     * Writes a tiny shell wrapper so {@code FakeChromiumMain} (a compiled
     * Java class) can be pointed to from {@code BrowserOptions.executablePath()}
     * as if it were a real, directly-executable browser binary -- matching
     * how {@link tech.kayys.batuta.chromium.ChromiumProcess} actually
     * invokes whatever executable it's given.
     */
    private static Path writeFakeChromiumWrapper() throws IOException {
        String classpath = System.getProperty("java.class.path");
        String javaHome = System.getProperty("java.home");
        Path script = Files.createTempFile("fake-chromium-", ".sh");
        String content = "#!/bin/sh\n"
                + "exec \"" + javaHome + "/bin/java\" -cp \"" + classpath + "\" "
                + FakeChromiumMain.class.getName() + " \"$@\"\n";
        Files.writeString(script, content);
        Files.setPosixFilePermissions(script, Set.of(
                PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE, PosixFilePermission.OWNER_EXECUTE));
        return script;
    }
}
