package tech.kayys.batuta.chromium;

import tech.kayys.batuta.api.error.BrowserProviderException;
import tech.kayys.batuta.api.options.BrowserOptions;
import tech.kayys.batuta.api.options.LaunchMode;
import tech.kayys.batuta.chromium.cdp.json.Json;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Launches Chromium directly and discovers its DevTools WebSocket endpoint.
 * No intermediary process, no Python, no native/Rust code -- just a
 * {@link ProcessBuilder} and an HTTP poll.
 *
 * <h2>Readiness detection avoids stderr-scraping</h2>
 * Chromium prints {@code "DevTools listening on ws://..."} to stderr on
 * startup, and an earlier draft of this class parsed that line. That's
 * fragile: it depends on a human-readable log line whose format isn't a
 * stable contract. This class instead picks a free TCP port up front,
 * passes it explicitly via {@code --remote-debugging-port}, and polls
 * Chromium's documented {@code http://127.0.0.1:<port>/json/version} HTTP
 * endpoint until it returns a {@code webSocketDebuggerUrl}. That's a
 * stable, documented HTTP contract, and it lets us fail fast by checking
 * {@link Process#isAlive()} between polls instead of blocking until a
 * fixed timeout when Chromium has already crashed.
 */
final class ChromiumProcess implements AutoCloseable {

    private static final List<String> DEFAULT_ARGS = List.of(
            "--no-first-run",
            "--no-default-browser-check",
            "--disable-background-networking",
            "--disable-background-timer-throttling",
            "--disable-dev-shm-usage",
            "--disable-blink-features=AutomationControlled",
            "--disable-renderer-backgrounding",
            "--disable-popup-blocking",
            "--disable-prompt-on-repost",
            "--enable-features=CDPScreenshotNewSurface",
            "--mute-audio");

    private final Process process;
    private final URI webSocketUrl;
    private final Path profileDir;
    private final Path diagnosticsLog;

    private ChromiumProcess(Process process, URI webSocketUrl, Path profileDir, Path diagnosticsLog) {
        this.process = process;
        this.webSocketUrl = webSocketUrl;
        this.profileDir = profileDir;
        this.diagnosticsLog = diagnosticsLog;
    }

    static ChromiumProcess launch(BrowserOptions options, Duration startupTimeout) {
        Path executable = resolveExecutable(options);
        int port = pickUnusedPort();
        Path profileDir = createProfileDir();
        Path diagnosticsLog = createDiagnosticsLogPath(profileDir);

        List<String> command = new ArrayList<>();
        command.add(executable.toString());
        command.add("--user-data-dir=" + profileDir);
        command.add("--remote-debugging-port=" + port);
        for (String arg : DEFAULT_ARGS) {
            command.add(arg);
        }
        if (options.launchMode() == LaunchMode.HEADLESS) {
            command.add("--headless=new");
            command.add("--hide-scrollbars");
        }
        command.add("--no-sandbox"); // headless automation default: no sandbox
        command.addAll(options.args());

        ProcessBuilder builder = new ProcessBuilder(command)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(diagnosticsLog.toFile());
        builder.environment().putAll(options.env());

        Process process = null;
        try {
            process = builder.start();
            URI webSocketUrl = pollForWebSocketUrl(process, port, startupTimeout, diagnosticsLog);
            return new ChromiumProcess(process, webSocketUrl, profileDir, diagnosticsLog);
        } catch (BrowserProviderException e) {
            cleanUpAfterFailedLaunch(process, profileDir);
            throw e; // already a well-formed, specific failure (e.g. from pollForWebSocketUrl)
        } catch (IOException | RuntimeException e) {
            // Covers both checked I/O failures and unchecked ones ProcessBuilder can
            // throw that aren't IOException (e.g. an invalid Redirect config).
            cleanUpAfterFailedLaunch(process, profileDir);
            throw BrowserProviderException.unavailable("chromium-cdp",
                    "failed to start Chromium at " + executable + ": " + e.getMessage());
        }
    }

    private static void cleanUpAfterFailedLaunch(Process process, Path profileDir) {
        if (process != null) {
            destroy(process);
        }
        deleteQuietly(profileDir);
    }

    URI webSocketUrl() {
        return webSocketUrl;
    }

    boolean isAlive() {
        return process.isAlive();
    }

    @Override
    public void close() {
        destroy(process);
        deleteQuietly(profileDir);
    }

    // -- launch helpers -----------------------------------------------------

    private static Path resolveExecutable(BrowserOptions options) {
        if (options.executablePath().isPresent()) {
            Path explicit = Path.of(options.executablePath().get());
            if (!Files.isExecutable(explicit)) {
                throw BrowserProviderException.unavailable("chromium-cdp",
                        "configured executablePath is not executable: " + explicit);
            }
            return explicit;
        }
        for (Path candidate : discoveryCandidates()) {
            if (Files.isExecutable(candidate)) {
                return candidate;
            }
        }
        throw BrowserProviderException.unavailable("chromium-cdp",
                "no Chromium/Chrome executable found; set BrowserOptions.executablePath() explicitly");
    }

    /**
     * Search order: PATH names first (chromium-browser, chromium,
     * google-chrome, google-chrome-stable), then well-known per-OS install
     * locations for Chrome/Chromium.
     */
    private static List<Path> discoveryCandidates() {
        List<Path> candidates = new ArrayList<>();
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        Set<String> pathNames = new LinkedHashSet<>(List.of(
                "chromium-browser", "chromium", "google-chrome", "google-chrome-stable"));
        String pathEnv = System.getenv("PATH");
        if (pathEnv != null) {
            for (String dir : pathEnv.split(java.io.File.pathSeparator)) {
                for (String name : pathNames) {
                    candidates.add(Path.of(dir, name));
                }
            }
        }
        if (os.contains("mac")) {
            candidates.add(Path.of("/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"));
            candidates.add(Path.of("/Applications/Chromium.app/Contents/MacOS/Chromium"));
        } else if (os.contains("win")) {
            String programFiles = System.getenv("PROGRAMFILES");
            String programFilesX86 = System.getenv("PROGRAMFILES(X86)");
            if (programFiles != null) {
                candidates.add(Path.of(programFiles, "Google", "Chrome", "Application", "chrome.exe"));
            }
            if (programFilesX86 != null) {
                candidates.add(Path.of(programFilesX86, "Google", "Chrome", "Application", "chrome.exe"));
            }
        } else {
            candidates.add(Path.of("/usr/bin/chromium-browser"));
            candidates.add(Path.of("/usr/bin/chromium"));
            candidates.add(Path.of("/usr/bin/google-chrome"));
            candidates.add(Path.of("/usr/bin/google-chrome-stable"));
        }
        return candidates;
    }

    private static int pickUnusedPort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            socket.setReuseAddress(true);
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new UncheckedIOException("failed to allocate a free port for the DevTools endpoint", e);
        }
    }

    private static Path createProfileDir() {
        try {
            return Files.createTempDirectory("chromium-profile-");
        } catch (IOException e) {
            throw new UncheckedIOException("failed to create a temporary Chromium profile directory", e);
        }
    }

    private static Path createDiagnosticsLogPath(Path profileDir) {
        return profileDir.resolve("chromium-stderr.log");
    }

    private static URI pollForWebSocketUrl(Process process, int port, Duration timeout, Path diagnosticsLog) {
        HttpClient client = HttpClient.newHttpClient();
        URI versionUrl = URI.create("http://127.0.0.1:" + port + "/json/version");
        Instant deadline = Instant.now().plus(timeout);
        Exception lastFailure = null;
        while (Instant.now().isBefore(deadline)) {
            if (!process.isAlive()) {
                throw BrowserProviderException.unavailable("chromium-cdp",
                        "Chromium exited during startup (exit code " + process.exitValue() + "); "
                                + tailOf(diagnosticsLog));
            }
            try {
                HttpRequest request = HttpRequest.newBuilder(versionUrl)
                        .timeout(Duration.ofMillis(500))
                        .GET()
                        .build();
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() == 200) {
                    Object parsed = Json.parse(response.body());
                    if (parsed instanceof Map<?, ?> map && map.get("webSocketDebuggerUrl") instanceof String ws) {
                        return URI.create(ws);
                    }
                }
            } catch (IOException | InterruptedException e) {
                lastFailure = e;
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
            }
            try {
                TimeUnit.MILLISECONDS.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        throw BrowserProviderException.unavailable("chromium-cdp",
                "Chromium did not expose a DevTools endpoint within " + timeout
                        + (lastFailure != null ? " (last probe failure: " + lastFailure.getMessage() + ")" : ""));
    }

    private static String tailOf(Path diagnosticsLog) {
        try {
            List<String> lines = Files.readAllLines(diagnosticsLog, StandardCharsets.UTF_8);
            int from = Math.max(0, lines.size() - 20);
            return "stderr tail: " + String.join(" | ", lines.subList(from, lines.size()));
        } catch (IOException e) {
            return "stderr unavailable";
        }
    }

    private static void destroy(Process process) {
        if (!process.isAlive()) {
            return;
        }
        process.destroy();
        try {
            if (!process.waitFor(3, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                process.waitFor(3, TimeUnit.SECONDS);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            process.destroyForcibly();
        }
    }

    private static void deleteQuietly(Path dir) {
        if (dir == null) {
            return;
        }
        try (var stream = Files.walk(dir)) {
            stream.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                    // best-effort profile cleanup; a leftover temp dir isn't worth failing shutdown over
                }
            });
        } catch (IOException ignored) {
            // same rationale
        }
    }
}
