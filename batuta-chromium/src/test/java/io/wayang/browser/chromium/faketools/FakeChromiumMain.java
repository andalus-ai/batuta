package tech.kayys.batuta.chromium.faketools;

/**
 * Stands in for the Chromium binary itself when run as a subprocess. Reads
 * {@code --remote-debugging-port=N} out of argv exactly like real Chromium
 * would, then serves {@link FakeCdpServer} on that exact port -- so {@link
 * tech.kayys.batuta.chromium.ChromiumProcess}'s real port-allocation,
 * argv construction, and {@code /json/version} polling logic all run
 * against a real subprocess and a real bound port, not a mock.
 *
 * <p>Launched via a tiny shell wrapper (see FullStackSelfCheck) so it can
 * be pointed to from {@code BrowserOptions.executablePath()} as if it were
 * a real browser binary.
 */
public final class FakeChromiumMain {

    public static void main(String[] args) throws Exception {
        int port = -1;
        for (String arg : args) {
            if (arg.startsWith("--remote-debugging-port=")) {
                port = Integer.parseInt(arg.substring("--remote-debugging-port=".length()));
            }
        }
        if (port < 0) {
            System.err.println("FakeChromiumMain: no --remote-debugging-port argument given");
            System.exit(2);
            return;
        }
        // Bind exactly the port ChromiumProcess picked and passed to us.
        FakeCdpServer server = new FakeCdpServer(port);
        server.start();
        System.err.println("FakeChromiumMain listening, DevTools on port " + port);
        // behave like a real, long-running browser process until killed
        Thread.currentThread().join();
    }
}
