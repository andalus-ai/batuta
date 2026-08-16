package tech.kayys.batuta.mcp.handler;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tech.kayys.batuta.mcp.client.EmbeddedMcpClient;
import tech.kayys.batuta.mcp.session.McpBrowserSession;
import tech.kayys.batuta.runtime.spi.PageEngine;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for McpRequestHandler using a fake in-memory PageEngine.
 * No Chrome/Chromium required.
 */
class McpRequestHandlerTest {

    private ObjectMapper mapper;
    private McpRequestHandler handler;

    @BeforeEach
    void setUp() {
        mapper = new ObjectMapper();
        McpBrowserSession session = new McpBrowserSession(new FakePageEngine());
        EmbeddedMcpClient client = new EmbeddedMcpClient(session);
        handler = new McpRequestHandler(client, mapper);
    }

    @Test
    void initialize_returnsServerCapabilities() throws Exception {
        String response = handler.handle(
                "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2024-11-05\",\"capabilities\":{}}}");

        JsonNode root = mapper.readTree(response);
        assertThat(root.path("result").path("protocolVersion").asText()).isEqualTo("2024-11-05");
        assertThat(root.path("result").path("serverInfo").path("name").asText()).isEqualTo("batuta");
        assertThat(root.path("result").path("capabilities").has("tools")).isTrue();
    }

    @Test
    void toolsList_containsAllExpectedTools() throws Exception {
        String response = handler.handle(
                "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\"}");

        JsonNode tools = mapper.readTree(response).path("result").path("tools");
        assertThat(tools.isArray()).isTrue();
        assertThat(tools.size()).isGreaterThan(5);

        List<String> names = new java.util.ArrayList<>();
        tools.forEach(t -> names.add(t.path("name").asText()));
        assertThat(names).contains("browser.goto", "browser.click", "browser.type", "browser.extract");
    }

    @Test
    void toolsCall_navigate_returnsUrl() throws Exception {
        String response = handler.handle(
                "{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"tools/call\",\"params\":{\"name\":\"browser.goto\",\"arguments\":{\"url\":\"https://example.com\"}}}");

        JsonNode result = mapper.readTree(response).path("result");
        assertThat(result.path("isError").asBoolean()).isFalse();
        String text = result.path("content").get(0).path("text").asText();
        assertThat(text).contains("https://example.com");
    }

    @Test
    void toolsCall_click_returnsOk() throws Exception {
        String response = handler.handle(
                "{\"jsonrpc\":\"2.0\",\"id\":4,\"method\":\"tools/call\",\"params\":{\"name\":\"browser.click\",\"arguments\":{\"selector\":\"#btn\"}}}");

        JsonNode result = mapper.readTree(response).path("result");
        assertThat(result.path("isError").asBoolean()).isFalse();
    }

    @Test
    void toolsCall_extract_returnsText() throws Exception {
        String response = handler.handle(
                "{\"jsonrpc\":\"2.0\",\"id\":5,\"method\":\"tools/call\",\"params\":{\"name\":\"browser.extract\",\"arguments\":{\"selector\":\"h1\"}}}");

        JsonNode result = mapper.readTree(response).path("result");
        assertThat(result.path("isError").asBoolean()).isFalse();
        String text = result.path("content").get(0).path("text").asText();
        assertThat(text).isEqualTo("Fake Heading");
    }

    @Test
    void unknownMethod_returnsMethodNotFoundError() throws Exception {
        String response = handler.handle(
                "{\"jsonrpc\":\"2.0\",\"id\":9,\"method\":\"unknown/method\"}");

        JsonNode root = mapper.readTree(response);
        assertThat(root.path("error").path("code").asInt()).isEqualTo(-32601);
    }

    @Test
    void ping_returnsEmptyResult() throws Exception {
        String response = handler.handle(
                "{\"jsonrpc\":\"2.0\",\"id\":10,\"method\":\"ping\"}");

        JsonNode root = mapper.readTree(response);
        assertThat(root.has("result")).isTrue();
        assertThat(root.path("error").isMissingNode()).isTrue();
    }

    // -- Fake PageEngine for unit testing (no browser needed) -----------------

    static final class FakePageEngine implements PageEngine {
        private String currentUrl = "about:blank";

        @Override
        public tech.kayys.batuta.api.session.NavigationEntry navigate(String url, Duration timeout) {
            this.currentUrl = url;
            return new tech.kayys.batuta.api.session.NavigationEntry(url, "Fake Title", java.time.Instant.now());
        }

        @Override public String currentUrl() { return currentUrl; }
        @Override public String currentTitle() { return "Fake Title"; }
        @Override public String content() { return "<html><body><h1>Fake Heading</h1></body></html>"; }
        @Override public <T> T evaluate(String script, Class<T> resultType) { return resultType.cast("fake-result"); }
        @Override public boolean isClosed() { return false; }
        @Override public void close() {}
        @Override public void click(String selector, Duration timeout) {}
        @Override public void doubleClick(String selector, Duration timeout) {}
        @Override public void hover(String selector, Duration timeout) {}
        @Override public void fill(String selector, String text, Duration timeout) {}
        @Override public void selectOption(String selector, List<String> values, Duration timeout) {}
        @Override public void waitForSelector(String selector, Duration timeout) {}
        @Override public void dragAndDrop(String sourceSelector, String targetSelector, Duration timeout) {}
        @Override public void pressKey(String selector, String key, Duration timeout) {}
        @Override public void scrollIntoView(String selector, Duration timeout) {}
        @Override public void setInputFiles(String selector, List<Path> filePaths, Duration timeout) {}
        @Override public byte[] screenshot(boolean fullPage) { return new byte[0]; }
        @Override public byte[] pdf() { return new byte[0]; }
        @Override public String textContent(String selector, Duration timeout) { return "Fake Heading"; }
        @Override public String accessibilityTree(int maxDepth) { return "[]"; }
        @Override public String targetId() { return "fake-target"; }
        @Override public void setDownloadBehavior(String downloadDir) {}
        @Override public List<ConsoleMessage> consoleMessages() { return List.of(); }
        @Override public List<NetworkRequest> networkRequests() { return List.of(); }
    }
}
