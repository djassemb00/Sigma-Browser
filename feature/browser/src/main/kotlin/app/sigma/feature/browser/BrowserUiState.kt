package app.sigma.feature.browser

import app.sigma.data.Collection
import app.sigma.data.DownloadEntry
import app.sigma.data.HistoryEntry
import app.sigma.engine.PermissionRequest
import app.sigma.engine.UrlParser

/**
 * Everything the browser UI needs to render, as one immutable snapshot.
 *
 * [isHomeVisible] is tracked explicitly rather than derived from the tab URL:
 * Gecko reports `about:blank` for an empty session and a restored tab must not
 * swallow the home screen.
 */
data class BrowserUiState(
    val tabs: List<BrowserTabUi> = emptyList(),
    val activeTabId: String? = null,
    val addressText: String = "",
    val isTabsSheetVisible: Boolean = false,
    val isMenuVisible: Boolean = false,
    val isBookmarked: Boolean = false,
    val permissionRequest: PermissionRequest? = null,
    val suggestions: List<String> = emptyList(),
    val closedTab: ClosedTab? = null,
    val recentHistory: List<HistoryEntry> = emptyList(),
    val loadErrorUrl: String? = null,
    val isCollectionsDialogVisible: Boolean = false,
    val collections: List<Collection> = emptyList(),
    val newCollectionName: String = "",
    val savedToCollection: String? = null,
    val isHomeVisible: Boolean = true,
    /** Redacted report from the previous run, shown once on the home screen. */
    val crashReport: String? = null,
    /** The engine refused to create a tab or start a load. */
    val engineFailure: Boolean = false,
    /** Reader mode article, when one was extracted and is being displayed. */
    val readerArticle: ReaderArticle? = null,
    /** Data saver is on: image loads are blocked where the engine allows it. */
    val dataSaver: Boolean = false,
    /** The bundled ad blocker is switched on and supported by this engine. */
    val adBlockingEnabled: Boolean = true,
    /** A private tab is in front and the device lock has not been passed yet. */
    val isPrivateLocked: Boolean = false,
    val isDownloadsVisible: Boolean = false,
    val downloads: List<DownloadEntry> = emptyList(),
    /** The page had no readable article to show. */
    val readerFailed: Boolean = false,
) {
    val activeTab: BrowserTabUi?
        get() = tabs.firstOrNull { it.id == activeTabId }

    /**
     * Whether real web content must be on screen. The GeckoView is an embedded
     * Android view and always draws above Compose content, so it is only
     * mounted when this is true — otherwise it would cover the home screen.
     */
    val hasActiveContent: Boolean
        get() = !isHomeVisible &&
            readerArticle == null &&
            !UrlParser.isBlankPage(activeTab?.url)
}

/** Last closed tab, kept only long enough to offer undo. */
data class ClosedTab(
    val url: String,
    val title: String,
)

data class BrowserTabUi(
    val id: String,
    val title: String = "",
    val url: String = "",
    val progress: Int = 0,
    val isLoading: Boolean = false,
    val isPrivate: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isSecure: Boolean = false,
    val isDesktopMode: Boolean = false,
    /** Resources the engine blocked on this tab since it was opened. */
    val blockedCount: Int = 0,
) {
    val displayTitle: String
        get() = title.ifBlank { url.ifBlank { "" } }

    val host: String
        get() = url
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
}
