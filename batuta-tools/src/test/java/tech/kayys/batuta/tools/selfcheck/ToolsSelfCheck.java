package tech.kayys.batuta.tools.selfcheck;

import tech.kayys.batuta.api.action.ActionResult;
import tech.kayys.batuta.api.error.BrowserActionException;
import tech.kayys.batuta.api.error.BrowserErrorCode;
import tech.kayys.batuta.api.id.TabId;
import tech.kayys.batuta.api.session.CookieData;
import tech.kayys.batuta.api.session.NavigationEntry;
import tech.kayys.batuta.tools.actions.ActionRegistry;
import tech.kayys.batuta.tools.actions.ClickAction;
import tech.kayys.batuta.tools.actions.CloseTabAction;
import tech.kayys.batuta.tools.actions.CookieAction;
import tech.kayys.batuta.tools.actions.DoubleClickAction;
import tech.kayys.batuta.tools.actions.DownloadAction;
import tech.kayys.batuta.tools.actions.DragDropAction;
import tech.kayys.batuta.tools.actions.EvaluateJavascriptAction;
import tech.kayys.batuta.tools.actions.ExtractTableAction;
import tech.kayys.batuta.tools.actions.ExtractTextAction;
import tech.kayys.batuta.tools.actions.HoverAction;
import tech.kayys.batuta.tools.actions.KeyboardAction;
import tech.kayys.batuta.tools.actions.MouseAction;
import tech.kayys.batuta.tools.actions.NavigateAction;
import tech.kayys.batuta.tools.actions.PdfAction;
import tech.kayys.batuta.tools.actions.ScreenshotAction;
import tech.kayys.batuta.tools.actions.ScrollAction;
import tech.kayys.batuta.tools.actions.SelectAction;
import tech.kayys.batuta.tools.actions.StorageAction;
import tech.kayys.batuta.tools.actions.SwitchTabAction;
import tech.kayys.batuta.tools.actions.TypeAction;
import tech.kayys.batuta.tools.actions.UploadAction;
import tech.kayys.batuta.tools.actions.WaitAction;
import tech.kayys.batuta.tools.fakes.FakeActionContext;
import tech.kayys.batuta.tools.fakes.FakeBrowserPage;
import tech.kayys.batuta.tools.fakes.FakeBrowserSession;
import tech.kayys.batuta.tools.fakes.FakeBrowserTab;
import tech.kayys.batuta.tools.mcp.McpToolDescriptor;
import tech.kayys.batuta.tools.mcp.McpToolDescriptorGenerator;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * Plain, executable (no test framework) verification of every action in
 * {@code batuta-tools}, run against the interface-level fakes in
 * {@code tech.kayys.batuta.tools.fakes} -- no real browser, no JUnit jar
 * needed, so this genuinely runs in any environment with a JDK.
 *
 * <p>
 * Run:
 * {@code java -cp <classes> tech.kayys.batuta.tools.selfcheck.ToolsSelfCheck}
 */
public final class ToolsSelfCheck {

    private static int pass = 0;
    private static int fail = 0;

    public static void main(String[] args) {
        checkNavigateAction();
        checkClickAndDoubleClickActions();
        checkTypeAction();
        checkHoverAction();
        checkSelectAction();
        checkWaitAction();
        checkScrollAction();
        checkDragDropAction();
        checkKeyboardAction();
        checkMouseActionIsAnHonestStub();
        checkUploadAction();
        checkDownloadActionIsAnHonestStub();
        checkScreenshotAction();
        checkPdfAction();
        checkExtractTextAction();
        checkExtractTableAction();
        checkEvaluateJavascriptAction();
        checkCloseTabAction();
        checkSwitchTabAction();
        checkCookieAction();
        checkStorageAction();
        checkValidationFailuresThrowBeforeTouchingThePage();
        checkMcpDescriptorGeneration();

        System.out.println();
        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) {
            System.exit(1);
        }
    }

    private static void checkNavigateAction() {
        System.out.println("NavigateAction:");
        FakeActionContext ctx = new FakeActionContext();
        NavigateAction action = new NavigateAction("https://example.com/page", Duration.ofSeconds(5));
        action.validate(ctx);
        ActionResult<NavigationEntry> result = action.execute(ctx);
        check(result.success(), "navigate succeeds");
        check("https://example.com/page".equals(result.value().url()), "navigate result carries the url");
        check(ctx.fakePage().calls.contains("navigate(https://example.com/page)"), "engine received the navigate call");

        boolean rejectedRelativeUrl = false;
        try {
            new NavigateAction("not-a-url", Duration.ofSeconds(5)).validate(ctx);
        } catch (BrowserActionException e) {
            rejectedRelativeUrl = e.errorCode() == BrowserErrorCode.ACTION_VALIDATION_FAILED;
        }
        check(rejectedRelativeUrl, "validate() rejects a URL with no scheme");
    }

    private static void checkClickAndDoubleClickActions() {
        System.out.println("ClickAction / DoubleClickAction:");
        FakeActionContext ctx = new FakeActionContext();
        new ClickAction("#submit", Duration.ofSeconds(5)).execute(ctx);
        check(ctx.fakePage().calls.contains("click(#submit)"), "click() reaches the page");

        new DoubleClickAction("#item", Duration.ofSeconds(5)).execute(ctx);
        check(ctx.fakePage().calls.contains("doubleClick(#item)"), "doubleClick() reaches the page");
    }

    private static void checkTypeAction() {
        System.out.println("TypeAction:");
        FakeActionContext ctx = new FakeActionContext();
        ActionResult<Void> result = new TypeAction("#search", "hello world", Duration.ofSeconds(5)).execute(ctx);
        check(result.success(), "type succeeds");
        check(ctx.fakePage().calls.contains("fill(#search,hello world)"),
                "fill() reaches the page with the right text");
    }

    private static void checkHoverAction() {
        System.out.println("HoverAction:");
        FakeActionContext ctx = new FakeActionContext();
        new HoverAction("#menu", Duration.ofSeconds(5)).execute(ctx);
        check(ctx.fakePage().calls.contains("hover(#menu)"), "hover() reaches the page");
    }

    private static void checkSelectAction() {
        System.out.println("SelectAction:");
        FakeActionContext ctx = new FakeActionContext();
        new SelectAction("#opts", List.of("a", "b"), Duration.ofSeconds(5)).execute(ctx);
        check(ctx.fakePage().calls.stream().anyMatch(c -> c.startsWith("selectOption(#opts,")),
                "selectOption() reaches the page");

        boolean rejectedEmptyValues = false;
        try {
            new SelectAction("#opts", List.of(), Duration.ofSeconds(5)).validate(ctx);
        } catch (BrowserActionException e) {
            rejectedEmptyValues = true;
        }
        check(rejectedEmptyValues, "validate() rejects an empty values list");
    }

    private static void checkWaitAction() {
        System.out.println("WaitAction:");
        FakeActionContext ctx = new FakeActionContext();
        WaitAction.forSelector("#ready", Duration.ofSeconds(5)).execute(ctx);
        check(ctx.fakePage().calls.contains("waitForSelector(#ready)"), "selector form calls waitForSelector()");

        long before = System.nanoTime();
        WaitAction.forDuration(Duration.ofMillis(50)).execute(ctx);
        long elapsedMs = (System.nanoTime() - before) / 1_000_000;
        check(elapsedMs >= 45, "fixed-duration form actually pauses (~50ms, measured " + elapsedMs + "ms)");
    }

    private static void checkScrollAction() {
        System.out.println("ScrollAction:");
        FakeActionContext ctx = new FakeActionContext();
        new ScrollAction("#footer", Duration.ofSeconds(5)).execute(ctx);
        check(ctx.fakePage().calls.contains("scrollIntoView(#footer)"), "scrollIntoView() reaches the page");
    }

    private static void checkDragDropAction() {
        System.out.println("DragDropAction:");
        FakeActionContext ctx = new FakeActionContext();
        new DragDropAction("#a", "#b", Duration.ofSeconds(5)).execute(ctx);
        check(ctx.fakePage().calls.contains("dragAndDrop(#a,#b)"), "dragAndDrop() reaches the page");
    }

    private static void checkKeyboardAction() {
        System.out.println("KeyboardAction:");
        FakeActionContext ctx = new FakeActionContext();
        new KeyboardAction("#search", "Enter", Duration.ofSeconds(5)).execute(ctx);
        check(ctx.fakePage().calls.contains("pressKey(#search,Enter)"), "pressKey() reaches the page");
    }

    private static void checkMouseActionIsAnHonestStub() {
        System.out.println("MouseAction (honest not-yet-implemented stub):");
        FakeActionContext ctx = new FakeActionContext();
        boolean threw = false;
        try {
            new MouseAction(10, 20).execute(ctx);
        } catch (BrowserActionException e) {
            threw = e.errorCode() == BrowserErrorCode.ACTION_NOT_SUPPORTED;
        }
        check(threw, "execute() fails with ACTION_NOT_SUPPORTED rather than silently degrading");
        check(ctx.fakePage().calls.isEmpty(), "the page was never touched");
    }

    private static void checkUploadAction() {
        System.out.println("UploadAction:");
        FakeActionContext ctx = new FakeActionContext();
        List<Path> files = List.of(Path.of("/tmp/a.txt"), Path.of("/tmp/b.txt"));
        ActionResult<List<tech.kayys.batuta.api.session.UploadInfo>> result = new UploadAction("#file", files,
                Duration.ofSeconds(5)).execute(ctx);
        check(result.success(), "upload succeeds");
        check(result.value().size() == 2, "one UploadInfo per file");
        check(ctx.fakePage().calls.stream().anyMatch(c -> c.startsWith("setInputFiles(#file,")),
                "setInputFiles() reaches the page");
    }

    private static void checkDownloadActionIsAnHonestStub() {
        System.out.println("DownloadAction (honest not-yet-implemented stub):");
        FakeActionContext ctx = new FakeActionContext();
        boolean threw = false;
        try {
            new DownloadAction("#download-link", Duration.ofSeconds(5)).execute(ctx);
        } catch (BrowserActionException e) {
            threw = e.errorCode() == BrowserErrorCode.ACTION_NOT_SUPPORTED;
        }
        check(threw, "execute() fails with ACTION_NOT_SUPPORTED rather than silently degrading");
    }

    private static void checkScreenshotAction() {
        System.out.println("ScreenshotAction:");
        FakeActionContext ctx = new FakeActionContext();
        ctx.fakePage().screenshotBytes = new byte[] { 9, 9, 9 };
        ActionResult<byte[]> result = new ScreenshotAction(true).execute(ctx);
        check(java.util.Arrays.equals(result.value(), new byte[] { 9, 9, 9 }), "screenshot bytes pass through");
        check(((Number) result.metrics().get("bytes")).intValue() == 3, "metrics record byte count");
        check(ctx.fakePage().calls.contains("screenshot(true)"), "fullPage flag passed through");
    }

    private static void checkPdfAction() {
        System.out.println("PdfAction:");
        FakeActionContext ctx = new FakeActionContext();
        ctx.fakePage().pdfBytes = new byte[] { 7, 7 };
        ActionResult<byte[]> result = new PdfAction().execute(ctx);
        check(java.util.Arrays.equals(result.value(), new byte[] { 7, 7 }), "pdf bytes pass through");
    }

    private static void checkExtractTextAction() {
        System.out.println("ExtractTextAction:");
        FakeActionContext ctx = new FakeActionContext();
        ctx.fakePage().textContentValue = "Hello, world!";
        ActionResult<String> result = new ExtractTextAction("#title", Duration.ofSeconds(5)).execute(ctx);
        check("Hello, world!".equals(result.value()), "extracted text passes through");
    }

    private static void checkExtractTableAction() {
        System.out.println("ExtractTableAction:");
        FakeActionContext ctx = new FakeActionContext();
        ctx.fakePage().evaluateResult = List.of(List.of("Name", "Age"), List.of("Ada", "36"));
        ActionResult<List<List<String>>> result = new ExtractTableAction("#data").execute(ctx);
        check(result.value().equals(List.of(List.of("Name", "Age"), List.of("Ada", "36"))), "table rows pass through");
        check(ctx.fakePage().calls.stream().anyMatch(c -> c.startsWith("evaluate(") && c.contains("#data")),
                "generated script embeds the selector");
    }

    private static void checkEvaluateJavascriptAction() {
        System.out.println("EvaluateJavascriptAction:");
        FakeActionContext ctx = new FakeActionContext();
        ctx.fakePage().evaluateResult = "42";
        ActionResult<String> result = new EvaluateJavascriptAction("1+41").execute(ctx);
        check("42".equals(result.value()), "evaluate() result passes through");
    }

    private static void checkCloseTabAction() {
        System.out.println("CloseTabAction:");
        FakeBrowserSession session = new FakeBrowserSession();
        FakeBrowserTab secondTab = (FakeBrowserTab) session.context.newTab();
        FakeActionContext ctx = new FakeActionContext(session);

        new CloseTabAction(secondTab.id()).execute(ctx);
        check(secondTab.closed, "the targeted tab was closed");

        boolean threwForUnknownTab = false;
        try {
            new CloseTabAction(TabId.newId()).execute(ctx);
        } catch (BrowserActionException e) {
            threwForUnknownTab = true;
        }
        check(threwForUnknownTab, "closing an unknown tab id fails clearly rather than silently no-op'ing");
    }

    private static void checkSwitchTabAction() {
        System.out.println("SwitchTabAction:");
        FakeBrowserSession session = new FakeBrowserSession();
        FakeBrowserTab firstTab = (FakeBrowserTab) session.tabs().get(0);
        FakeBrowserTab secondTab = (FakeBrowserTab) session.context.newTab(); // now active
        FakeActionContext ctx = new FakeActionContext(session);

        new SwitchTabAction(firstTab.id()).execute(ctx);
        check(firstTab.active() && !secondTab.active(), "activating the first tab deactivates the second");
    }

    private static void checkCookieAction() {
        System.out.println("CookieAction:");
        FakeBrowserSession session = new FakeBrowserSession();
        FakeActionContext ctx = new FakeActionContext(session);

        CookieData sessionCookie = new CookieData("sid", "abc", "example.com", "/", Optional.empty(), true, true,
                "Lax");
        ActionResult<List<CookieData>> addResult = CookieAction.add(List.of(sessionCookie)).execute(ctx);
        check(addResult.value().size() == 1, "ADD returns the jar with the new cookie");

        ActionResult<List<CookieData>> getResult = CookieAction.get().execute(ctx);
        check(getResult.value().size() == 1, "GET reflects the previously-added cookie");

        ActionResult<List<CookieData>> clearResult = CookieAction.clear().execute(ctx);
        check(clearResult.value().isEmpty(), "CLEAR empties the jar");
    }

    private static void checkStorageAction() {
        System.out.println("StorageAction:");
        FakeBrowserSession session = new FakeBrowserSession();
        session.context.storageState = "{\"cookies\":[]}";
        FakeActionContext ctx = new FakeActionContext(session);
        ActionResult<String> result = new StorageAction().execute(ctx);
        check("{\"cookies\":[]}".equals(result.value()), "storage state passes through");
    }

    private static void checkValidationFailuresThrowBeforeTouchingThePage() {
        System.out.println("validate() runs before execute() touches the page:");
        FakeActionContext ctx = new FakeActionContext();
        boolean threw = false;
        try {
            new ClickAction("", Duration.ofSeconds(5)).validate(ctx);
        } catch (BrowserActionException e) {
            threw = e.errorCode() == BrowserErrorCode.ACTION_VALIDATION_FAILED;
        }
        check(threw, "blank selector fails validate() with ACTION_VALIDATION_FAILED");
        check(ctx.fakePage().calls.isEmpty(), "the page was never touched since validate() failed first");
    }

    private static void checkMcpDescriptorGeneration() {
        System.out.println("MCP tool descriptor generation:");
        List<McpToolDescriptor> descriptors = McpToolDescriptorGenerator.generateAll(ActionRegistry.ALL);
        check(descriptors.size() == 22, "one descriptor per registered action (got " + descriptors.size() + ")");
        check(descriptors.size() == descriptors.stream().map(McpToolDescriptor::name).distinct().count(),
                "every MCP tool name is unique");

        McpToolDescriptor click = descriptors.stream()
                .filter(d -> d.name().equals("browser.click")).findFirst().orElseThrow();
        check(click.inputSchemaJson().contains("\"selector\""), "click schema mentions the selector property");
        check(click.inputSchemaJson().contains("\"required\":[\"selector\"]"), "click schema marks selector required");
        check(!click.inputSchemaJson().contains("\"timeoutMs\":null") && click.inputSchemaJson().contains("timeoutMs"),
                "click schema includes the optional timeoutMs property");

        McpToolDescriptor pdf = descriptors.stream()
                .filter(d -> d.name().equals("browser.pdf")).findFirst().orElseThrow();
        check(pdf.inputSchemaJson().equals("{\"type\":\"object\",\"properties\":{}}"),
                "a zero-parameter action produces an empty properties schema with no required array");

        McpToolDescriptor cookies = descriptors.stream()
                .filter(d -> d.name().equals("browser.cookies")).findFirst().orElseThrow();
        check(cookies.inputSchemaJson().contains("\"required\":[\"operation\"]"),
                "only the required parameter appears in the required array, not the optional cookies param");
    }

    private static void check(boolean condition, String description) {
        if (condition) {
            pass++;
            System.out.println("  ok   - " + description);
        } else {
            fail++;
            System.out.println("  FAIL - " + description);
        }
    }
}
