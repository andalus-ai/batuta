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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

public class ChromiumInteractionsTest {

    @Test
    public void testClickFillAndTextContent() throws Exception {
        Path chromePath = Paths.get("/Applications/Google Chrome.app/Contents/MacOS/Google Chrome");
        assumeTrue(Files.exists(chromePath), "Google Chrome must be installed on macOS to run this integration test");

        BrowserOptions options = BrowserOptions.builder(BrowserType.CHROMIUM)
                .executablePath(chromePath.toString())
                .navigationTimeout(Duration.ofSeconds(10))
                .build();

        RuntimeEngine runtime = new ChromiumBrowserEngineFactory().launch(options);
        try {
            ContextEngine context = runtime.newContext(options);
            try {
                PageEngine page = context.newPage();
                try {
                    String html = "<html><body>"
                            + "<input id='in' type='text' value=''/>"
                            + "<button id='btn' onclick=\"document.getElementById('out').textContent = 'hello ' + document.getElementById('in').value;\">Click Me</button>"
                            + "<div id='out'>empty</div>"
                            + "</body></html>";

                    page.navigate("data:text/html," + java.net.URLEncoder.encode(html, "UTF-8").replace("+", "%20"), Duration.ofSeconds(10));

                    page.fill("#in", "world", Duration.ofSeconds(5));
                    page.click("#btn", Duration.ofSeconds(5));
                    
                    // Give a tiny moment for DOM updates
                    Thread.sleep(200); 

                    String text = page.textContent("#out", Duration.ofSeconds(5));
                    assertEquals("hello world", text);

                    // Test stealth: navigator.webdriver should be mocked out
                    String webdriverType = page.evaluate("typeof navigator.webdriver", String.class);
                    assertEquals("undefined", webdriverType, "Stealth script failed to hide navigator.webdriver");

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
