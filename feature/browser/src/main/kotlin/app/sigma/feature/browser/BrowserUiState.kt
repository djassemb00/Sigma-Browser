package app.sigma.feature.browser

import app.sigma.data.Collection
import app.sigma.data.HistoryEntry
import app.sigma.engine.PermissionRequest

/** Everything the browser UI needs to render, as one immutable snapshot. */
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
) {
    val activeTab: BrowserTabUi?
        get() = tabs.firstOrNull { it.id == activeTabId }

    val hasActiveContent: Boolean
        get() = !activeTab?.url.isNullOrBlank()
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
