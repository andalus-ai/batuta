package tech.kayys.batuta.tools.actions;

import tech.kayys.batuta.api.action.ActionMetadata;

import java.util.List;

/**
 * Lists the static {@link ActionMetadata} of every {@code BrowserAction}
 * implementation in this module, in {@code ActionType} declaration
 * order. Used by {@code batuta-tools}' MCP descriptor generation
 * and by anything else (a future {@code batuta-executor} or
 * {@code batuta-planner}) that needs to enumerate "every action
 * this platform can execute" without hand-maintaining a second list.
 */
public final class ActionRegistry {

    public static final List<ActionMetadata> ALL = List.of(
            NavigateAction.METADATA,
            ClickAction.METADATA,
            DoubleClickAction.METADATA,
            TypeAction.METADATA,
            HoverAction.METADATA,
            SelectAction.METADATA,
            WaitAction.METADATA,
            ScrollAction.METADATA,
            DragDropAction.METADATA,
            KeyboardAction.METADATA,
            MouseAction.METADATA,
            UploadAction.METADATA,
            DownloadAction.METADATA,
            ScreenshotAction.METADATA,
            ExtractTextAction.METADATA,
            ExtractTableAction.METADATA,
            EvaluateJavascriptAction.METADATA,
            PdfAction.METADATA,
            CloseTabAction.METADATA,
            SwitchTabAction.METADATA,
            CookieAction.METADATA,
            StorageAction.METADATA,
            AccessibilityTreeAction.METADATA,
            NewTabAction.METADATA,
            ListTabsAction.METADATA,
            ActiveTabAction.METADATA,
            SetDownloadAction.METADATA,
            ConsoleMessagesAction.METADATA,
            NetworkRequestsAction.METADATA);

    private ActionRegistry() {
    }
}
