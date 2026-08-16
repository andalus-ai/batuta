package tech.kayys.batuta.chromium.selfcheck;

import org.junit.jupiter.api.Test;
import tech.kayys.batuta.api.options.BrowserOptions;
import tech.kayys.batuta.api.options.BrowserType;
import tech.kayys.batuta.chromium.ChromiumBrowserEngineFactory;
import tech.kayys.batuta.runtime.spi.ContextEngine;
import tech.kayys.batuta.runtime.spi.PageEngine;
import tech.kayys.batuta.runtime.spi.RuntimeEngine;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

public class ChromiumSurfingTest {

    @Test
    public void testSurfingRealWebsite() throws Exception {
        Path chromePath = Paths.get("/Applications/Google Chrome.app/Contents/MacOS/Google Chrome");
        assumeTrue(Files.exists(chromePath), "Google Chrome must be installed on macOS to run this test");

        BrowserOptions options = BrowserOptions.builder(BrowserType.CHROMIUM)
                .executablePath(chromePath.toString())
                // Headless mode for CI, but acts like a real browser
                .build();

        RuntimeEngine runtime = new ChromiumBrowserEngineFactory().launch(options);
        try {
            ContextEngine context = runtime.newContext(options);
            try {
                PageEngine page = context.newPage();
                try {
                    // Navigate to a real website
                    page.navigate("https://example.com", Duration.ofSeconds(15));
                    
                    // Verify we are on example.com by checking the h1
                    String heading = page.textContent("h1", Duration.ofSeconds(5));
                    assertTrue(heading.contains("Example Domain"));

                    // Click the "More information..." link
                    // It's an anchor tag.
                    page.click("a", Duration.ofSeconds(5));

                    // Example.com's link goes to iana.org.
                    // Wait for navigation since we don't have waitForNavigation yet.
                    Thread.sleep(2000);

                    String ianaHeading = page.textContent("h1", Duration.ofSeconds(15));
                    assertTrue(ianaHeading.contains("Example Domains"), "Failed to surf to IANA website. Found heading: " + ianaHeading);

                } finally {
                    page.close();
                }
            } finally {
                context.close();
            }
        } finally {
            runtime.shutdown();
        }
    }
}
