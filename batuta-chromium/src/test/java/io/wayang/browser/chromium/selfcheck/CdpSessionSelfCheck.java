package tech.kayys.batuta.chromium.selfcheck;

import tech.kayys.batuta.chromium.cdp.CdpException;
import tech.kayys.batuta.chromium.cdp.CdpSession;
import tech.kayys.batuta.chromium.cdp.CdpTimeoutException;
import tech.kayys.batuta.chromium.faketools.FakeCdpServer;

import java.net.URI;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Exercises {@link CdpSession} against a real socket: real WebSocket
 * handshake, real frame parsing, real id-correlated dispatch, real event
 * routing, real error and timeout mapping. The only fake in this run is
 * {@link FakeCdpServer} standing in for Chromium.
 */
public final class CdpSessionSelfCheck {

    public static void main(String[] args) throws Exception {
        int passed = 0;
        int failed = 0;

        try (FakeCdpServer server = new FakeCdpServer()) {
            server.start();
            URI wsUrl = URI.create("ws://127.0.0.1:" + server.port() + "/devtools/browser/fake");
            try (CdpSession session = CdpSession.connect(wsUrl, Duration.ofSeconds(5))) {

                Map<String, Object> ctx = session.sendAndWait(null, "Target.createBrowserContext", Map.of(), Duration.ofSeconds(5));
                check("createBrowserContext returns browserContextId",
                        "ctx-1".equals(ctx.get("browserContextId")));
                passed++;

                Map<String, Object> evalResult = session.sendAndWait("session-1", "Runtime.evaluate",
                        Map.of("expression", "1 + 1"), Duration.ofSeconds(5));
                Object value = ((Map<?, ?>) evalResult.get("result")).get("value");
                check("evaluate(1+1) returns 2.0", Double.valueOf(2.0).equals(value));
                passed++;

                try {
                    session.sendAndWait(null, "Test.forceProtocolError", Map.of(), Duration.ofSeconds(5));
                    check("protocol error should have thrown CdpException", false);
                } catch (CdpException e) {
                    check("CdpException carries the forced code", e.code() == -32000);
                }
                passed++;

                CountDownLatch eventLatch = new CountDownLatch(1);
                session.onEvent("session-1", "Page.loadEventFired", params -> eventLatch.countDown());
                session.sendAndWait("session-1", "Page.navigate", Map.of("url", "https://example.com"), Duration.ofSeconds(5));
                boolean eventArrived = eventLatch.await(2, TimeUnit.SECONDS);
                check("Page.loadEventFired event was routed to the listener", eventArrived);
                passed++;

                long start = System.currentTimeMillis();
                try {
                    session.sendAndWait("session-1", "Test.neverResponds", Map.of(), Duration.ofMillis(300));
                    check("should have timed out", false);
                } catch (CdpTimeoutException e) {
                    long elapsed = System.currentTimeMillis() - start;
                    check("timed out close to the requested duration", elapsed >= 280 && elapsed < 5000);
                }
                passed++;
            }
        } catch (AssertionError e) {
            System.out.println("FAIL: " + e.getMessage());
            failed++;
        }

        System.out.println("CdpSessionSelfCheck: " + passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void check(String description, boolean condition) {
        if (!condition) {
            throw new AssertionError(description);
        }
        System.out.println("  ok - " + description);
    }
}
