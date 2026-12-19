package app.sigma.feature.browser

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.sigma.data.BookmarkRepository
import app.sigma.data.CollectionNames
import app.sigma.data.CollectionRepository
import app.sigma.data.AdBlocking
import app.sigma.data.DataSaver
import app.sigma.data.PermissionMemory
import app.sigma.data.PrivateTabLock
import app.sigma.data.DownloadRepository
import app.sigma.data.HistoryRepository
import app.sigma.data.SavedTab
import app.sigma.data.TabRestore
import app.sigma.data.TabSessionRepository
import app.sigma.data.UserSettings
import app.sigma.engine.BrowserEngine
import app.sigma.engine.DataSaverOptions
import app.sigma.engine.PermissionRequest
import app.sigma.engine.TabListener
import app.sigma.designsystem.theme.FaviconCache
import app.sigma.engine.UrlParser
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BrowserViewModel(
    private val engine: BrowserEngine,
    private val historyRepository: HistoryRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val tabSessionRepository: TabSessionRepository,
    private val collectionRepository: CollectionRepository,
    private val downloadRepository: DownloadRepository,
    private val permissionMemory: PermissionMemory,
    private val settings: UserSettings,
) : ViewModel() {

    private val _state = MutableStateFlow(BrowserUiState())
    val state: StateFlow<BrowserUiState> = _state.asStateFlow()

    /** Avoids writing a history row every time Gecko re-emits page stop. */
    private val lastRecordedUrl = mutableMapOf<String, String>()

    private val permissionQueue = ArrayDeque<PermissionRequest>()

    /** A link received from another app before the tabs finished restoring. */
    private var pendingExternalUrl: String? = null

    private var suggestionsJob: Job? = null

    /** Polls the system download store only while the downloads screen is open. */
    private var downloadsJob: Job? = null

    /** Cleared every time the app leaves the foreground, so a return re-locks. */
    private var privateUnlockedThisSession = false

    private val tabListener = object : TabListener {

        override fun onTitleChanged(tabId: String, title: String) {
            updateTab(tabId) { it.copy(title = title) }
        }

        override fun onUrlChanged(tabId: String, url: String) {
            updateTab(tabId) { it.copy(url = url) }
            if (_state.value.activeTabId == tabId) {
                // "about:blank" means an empty session, not a page to show.
                val blankPage = UrlParser.isBlankPage(url)
                _state.update {
                    it.copy(
                        addressText = if (blankPage) "" else url,
                        loadErrorUrl = null,
                        isHomeVisible = blankPage,
                    )
                }
                refreshBookmarkState(url)
            }
        }

        override fun onProgress(tabId: String, progress: Int, isLoading: Boolean) {
            updateTab(tabId) { it.copy(progress = progress, isLoading = isLoading) }
            if (!isLoading && progress >= 100) {
                recordHistory(tabId)
            }
        }

        override fun onNavigationStateChanged(
            tabId: String,
            canGoBack: Boolean,
            canGoForward: Boolean,
        ) {
            updateTab(tabId) {
                it.copy(canGoBack = canGoBack, canGoForward = canGoForward)
            }
        }

        override fun onSecurityChanged(tabId: String, isSecure: Boolean) {
            updateTab(tabId) { it.copy(isSecure = isSecure) }
        }

        override fun onCloseRequested(tabId: String) {
            closeTab(tabId)
        }

        override fun onLoadFailed(tabId: String) {
            val tab = _state.value.tabs.firstOrNull { it.id == tabId } ?: return
            if (_state.value.activeTabId != tabId) return
            if (_state.value.isHomeVisible) return
            if (tab.url.isBlank()) return
            _state.update { it.copy(loadErrorUrl = tab.url) }
        }

        override fun onDownloadEnqueued(tabId: String, downloadId: Long) {
            viewModelScope.launch {
                downloadRepository.remember(downloadId)
                if (_state.value.isDownloadsVisible) refreshDownloads()
            }
        }

        override fun onBlocked(tabId: String, count: Int) {
            updateTab(tabId) { it.copy(blockedCount = it.blockedCount + count) }
        }

        override fun onPermissionRequested(request: PermissionRequest) {
            // A remembered answer never reaches the UI: prompting again for a
            // decision the user already made is how browsers train people to
            // tap "allow" without reading.
            val remembered = permissionMemory.decisionFor(request.host, request.permission)
            if (remembered != null) {
                engine.resolvePermission(request.id, remembered)
                return
            }
            val current = _state.value.permissionRequest
            if (current == null) {
                _state.update { it.copy(permissionRequest = request) }
            } else {
                permissionQueue.addLast(request)
            }
        }
    }

    init {
        viewModelScope.launch {
            restoreTabsOrOpenFirst()
        }
        loadRecentHistory()
        viewModelScope.launch {
            // Applied once at start and on every change, before any page load
            // can slip through with images enabled. The three switches are
            // combined here, not in the engine, so OFF always means everything
            // loads: DataSaverOptions.of owns that rule.
            combine(
                settings.dataSaver,
                settings.blockMedia,
                settings.blockScripts,
            ) { enabled, media, scripts ->
                DataSaverOptions.of(enabled, media, scripts)
            }.collect { options ->
                _state.update { it.copy(dataSaver = options.images) }
                engine.setDataSaver(options)
                FaviconCache.networkEnabled = DataSaver.faviconsEnabled(options.images)
            }
        }
        viewModelScope.launch {
            settings.privateTabLock.collect { refreshPrivateLock() }
        }
        viewModelScope.launch {
            settings.adBlocking.collect { enabled ->
                val active = AdBlocking.isActive(engine.supportsAdBlocking, enabled)
                _state.update { it.copy(adBlockingEnabled = active) }
                engine.setAdBlockingEnabled(active)
            }
        }
    }

    /** Shown once, on the home screen, after a crash. */
    fun offerCrashReport(report: String?) {
        if (report.isNullOrBlank()) return
        _state.update { it.copy(crashReport = report) }
    }

    fun dismissCrashReport() {
        _state.update { it.copy(crashReport = null) }
    }

    fun dismissEngineFailure() {
        _state.update { it.copy(engineFailure = false) }
    }

    /**
     * Reader mode. The page is asked for its text; a page that has no article
     * (a search result, a home page, a checkout) says so instead of pretending.
     */
    fun openReader() {
        val tabId = _state.value.activeTabId ?: return
        if (_state.value.readerArticle != null) return
        engine.extractArticle(tabId) { raw ->
            val article = runCatching { ReaderExtractor.parse(raw) }.getOrNull()
            _state.update { state ->
                state.copy(
                    readerArticle = article,
                    readerFailed = article == null,
                    isMenuVisible = false,
                )
            }
        }
    }

    fun closeReader() {
        _state.update { it.copy(readerArticle = null) }
    }

    fun dismissReaderFailure() {
        _state.update { it.copy(readerFailed = false) }
    }

    fun loadRecentHistory() {
        viewModelScope.launch {
            val recent = runCatching { historyRepository.recent(RECENT_LIMIT) }
                .getOrDefault(emptyList())
            _state.update { it.copy(recentHistory = recent) }
        }
    }

    private suspend fun restoreTabsOrOpenFirst() {
        val saved = runCatching { tabSessionRepository.load() }.getOrDefault(emptyList())
        saved.sortedBy { it.position }.forEach { tab ->
            // State and URL travel together: the engine restores the state while
            // the session is closed and loads the URL itself only if the state is
            // missing or damaged. That way a good restore is never double-loaded
            // and a bad one never leaves an empty tab.
            openNewTab(url = tab.url, restoredState = tab.sessionState) ?: return@forEach
        }
        // Cold start always lands on the new-tab page: the restored tabs stay
        // in the tab list, but the home screen is what the user must see.
        openNewTab()
        pendingExternalUrl?.let { url ->
            pendingExternalUrl = null
            navigate(url)
        }
    }

    fun openNewTab(
        isPrivate: Boolean = false,
        url: String? = null,
        restoredState: String? = null,
    ): String? {
        clearSuggestions()
        if (isPrivate && settings.privateTabLock.value) privateUnlockedThisSession = false
        // A broken engine must degrade into a message, never into a crash loop.
        val tabId = runCatching {
            engine.createTab(
                isPrivate = isPrivate,
                startUrl = url,
                listener = tabListener,
                restoredState = restoredState,
            )
        }.getOrElse {
            _state.update { state -> state.copy(engineFailure = true) }
            return null
        }
        val tab = BrowserTabUi(
            id = tabId,
            url = url.orEmpty(),
            isPrivate = isPrivate,
        )
        val blankPage = UrlParser.isBlankPage(url)
        _state.update { state ->
            state.copy(
                tabs = state.tabs + tab,
                activeTabId = tabId,
                addressText = if (blankPage) "" else url.orEmpty(),
                isHomeVisible = blankPage,
                loadErrorUrl = null,
                isTabsSheetVisible = false,
                isMenuVisible = false,
                isBookmarked = false,
            )
        }
        url?.let(::refreshBookmarkState)
        refreshPrivateLock()
        return tabId
    }

    fun closeTab(tabId: String) {
        val closing = _state.value.tabs.firstOrNull { it.id == tabId }
        engine.closeTab(tabId)
        lastRecordedUrl.remove(tabId)

        var nextActiveId: String? = null
        _state.update { state ->
            val remaining = state.tabs.filterNot { it.id == tabId }
            nextActiveId = when {
                state.activeTabId != tabId -> state.activeTabId
                else -> remaining.lastOrNull()?.id
            }
            val nextTab = remaining.firstOrNull { it.id == nextActiveId }
            state.copy(
                tabs = remaining,
                activeTabId = nextActiveId,
                addressText = if (UrlParser.isBlankPage(nextTab?.url)) "" else nextTab?.url.orEmpty(),
                isHomeVisible = UrlParser.isBlankPage(nextTab?.url),
                loadErrorUrl = null,
                isBookmarked = false,
            )
        }

        if (_state.value.tabs.isEmpty()) {
            openNewTab(isPrivate = false)
        } else {
            _state.value.activeTab?.url?.let(::refreshBookmarkState)
        }

        if (closing != null && closing.url.isNotBlank() && !closing.isPrivate) {
            _state.update {
                it.copy(closedTab = ClosedTab(url = closing.url, title = closing.displayTitle))
            }
        }
    }

    fun reopenClosedTab() {
        val closed = _state.value.closedTab ?: return
        _state.update { it.copy(closedTab = null) }
        openNewTab(url = closed.url)
    }

    fun dismissClosedTab() {
        _state.update { it.copy(closedTab = null) }
    }

    fun closeAllTabs() {
        clearSuggestions()
        if (_state.value.tabs.isEmpty()) {
            openNewTab()
            return
        }
        _state.value.tabs.forEach { engine.closeTab(it.id) }
        lastRecordedUrl.clear()
        _state.update { state ->
            state.copy(
                tabs = emptyList(),
                activeTabId = null,
                addressText = "",
                isHomeVisible = true,
                loadErrorUrl = null,
                isTabsSheetVisible = false,
                isMenuVisible = false,
                isBookmarked = false,
            )
        }
        openNewTab(isPrivate = false)
    }

    fun selectTab(tabId: String) {
        clearSuggestions()
        // Switching into a private tab is a fresh look at private content.
        if (_state.value.tabs.firstOrNull { it.id == tabId }?.isPrivate == true &&
            settings.privateTabLock.value
        ) {
            privateUnlockedThisSession = false
        }
        engine.selectTab(tabId)
        _state.update { state ->
            val tab = state.tabs.firstOrNull { it.id == tabId }
            val blankPage = UrlParser.isBlankPage(tab?.url)
            state.copy(
                activeTabId = tabId,
                addressText = if (blankPage) "" else tab?.url.orEmpty(),
                isHomeVisible = blankPage,
                isTabsSheetVisible = false,
                isMenuVisible = false,
                loadErrorUrl = null,
            )
        }
        _state.value.activeTab?.url?.let(::refreshBookmarkState)
        refreshPrivateLock()
    }

    fun onAddressTextChanged(text: String) {
        _state.update { it.copy(addressText = text) }
        suggestionsJob?.cancel()

        if (text.isBlank()) {
            _state.update { it.copy(suggestions = emptyList()) }
            return
        }

        suggestionsJob = viewModelScope.launch {
            delay(SUGGESTION_DEBOUNCE_MS)
            val suggestions = buildList {
                bookmarkRepository.all()
                    .filter { it.title.contains(text, ignoreCase = true) || it.url.contains(text, ignoreCase = true) }
                    .take(3)
                    .forEach { add(it.url) }
                historyRepository.search(text, limit = 8).forEach { add(it.url) }
            }.distinct().take(MAX_SUGGESTIONS)

            _state.update { it.copy(suggestions = suggestions) }
        }
    }

    fun clearSuggestions() {
        suggestionsJob?.cancel()
        _state.update { it.copy(suggestions = emptyList()) }
    }

    fun navigate(input: String) {
        val url = UrlParser.normalize(
            input = input,
            searchTemplate = settings.searchEngine.value.queryTemplate,
        ) ?: return
        val tabId = _state.value.activeTabId
        if (tabId == null) {
            // Tabs are still restoring; remember the link and open it afterwards.
            pendingExternalUrl = url
            return
        }

        clearSuggestions()
        runCatching { engine.loadUrl(tabId, url) }.onFailure {
            _state.update { state -> state.copy(engineFailure = true) }
        }
        _state.update { state ->
            state.copy(
                addressText = url,
                isHomeVisible = false,
                loadErrorUrl = null,
                tabs = state.tabs.map {
                    if (it.id == tabId) it.copy(url = url, isLoading = true) else it
                },
            )
        }
        refreshBookmarkState(url)
    }

    /** Leaves the page and shows the new-tab page without losing history. */
    fun goHome() {
        clearSuggestions()
        _state.value.activeTabId?.let(engine::stop)
        _state.update {
            it.copy(
                isHomeVisible = true,
                addressText = "",
                loadErrorUrl = null,
                isBookmarked = false,
                isMenuVisible = false,
                isTabsSheetVisible = false,
            )
        }
    }

    fun reloadOrStop() {
        val tab = _state.value.activeTab ?: return
        if (tab.isLoading) engine.stop(tab.id) else engine.reload(tab.id)
    }

    fun goBack() {
        _state.value.activeTabId?.let(engine::goBack)
    }

    fun goForward() {
        _state.value.activeTabId?.let(engine::goForward)
    }

    fun retryLoad() {
        _state.update { it.copy(loadErrorUrl = null) }
        _state.value.activeTabId?.let(engine::reload)
    }

    fun dismissLoadError() {
        _state.update { it.copy(loadErrorUrl = null) }
    }

    fun openCollectionsDialog() {
        _state.update {
            it.copy(isCollectionsDialogVisible = true, isMenuVisible = false, newCollectionName = "")
        }
        loadCollections()
    }

    fun dismissCollectionsDialog() {
        _state.update { it.copy(isCollectionsDialogVisible = false) }
    }

    fun onNewCollectionNameChanged(name: String) {
        _state.update { it.copy(newCollectionName = name) }
    }

    fun saveActivePageToCollection(collectionId: String) {
        val tab = _state.value.activeTab ?: return
        // Private pages must never leak into persistent storage.
        if (tab.url.isBlank() || tab.isPrivate) return
        viewModelScope.launch {
            collectionRepository.addItem(collectionId, tab.url, tab.displayTitle)
            val name = _state.value.collections.firstOrNull { it.id == collectionId }?.name.orEmpty()
            _state.update {
                it.copy(isCollectionsDialogVisible = false, savedToCollection = name)
            }
        }
    }

    fun createCollectionAndSave() {
        val name = CollectionNames.normalize(_state.value.newCollectionName) ?: return
        val tab = _state.value.activeTab ?: return
        if (tab.isPrivate) return
        viewModelScope.launch {
            val id = collectionRepository.create(name)
            if (tab.url.isNotBlank()) {
                collectionRepository.addItem(id, tab.url, tab.displayTitle)
            }
            _state.update {
                it.copy(
                    isCollectionsDialogVisible = false,
                    newCollectionName = "",
                    savedToCollection = name,
                )
            }
        }
    }

    fun dismissSavedNotice() {
        _state.update { it.copy(savedToCollection = null) }
    }

    private fun loadCollections() {
        viewModelScope.launch {
            val all = runCatching { collectionRepository.collections() }.getOrDefault(emptyList())
            _state.update { it.copy(collections = all) }
        }
    }

    fun toggleDesktopMode() {
        val tab = _state.value.activeTab ?: return
        val enabled = !tab.isDesktopMode
        engine.setDesktopMode(tab.id, enabled)
        updateTab(tab.id) { it.copy(isDesktopMode = enabled) }
        _state.update { it.copy(isMenuVisible = false) }
    }

    fun openTabsSheet() {
        _state.update { it.copy(isTabsSheetVisible = true) }
    }

    fun dismissTabsSheet() {
        _state.update { it.copy(isTabsSheetVisible = false) }
    }

    fun openMenu() {
        _state.update { it.copy(isMenuVisible = true) }
    }

    fun dismissMenu() {
        _state.update { it.copy(isMenuVisible = false) }
    }

    fun toggleBookmark() {
        val tab = _state.value.activeTab ?: return
        if (tab.url.isBlank()) return
        val title = tab.displayTitle.ifBlank { tab.host }
        viewModelScope.launch {
            val added = bookmarkRepository.toggle(tab.url, title)
            _state.update { it.copy(isBookmarked = added) }
        }
    }

    fun resolvePermission(allow: Boolean, remember: Boolean = false) {
        val current = _state.value.permissionRequest ?: return
        if (remember) permissionMemory.remember(current.host, current.permission, allow)
        engine.resolvePermission(current.id, allow)
        val next = if (permissionQueue.isEmpty()) null else permissionQueue.removeFirst()
        _state.update { it.copy(permissionRequest = next) }
    }

    /** Persists the open, non-private tabs so they can be restored on next launch. */
    fun saveTabs() {
        // Never overwrite the saved session with an empty list while restoring.
        if (_state.value.tabs.isEmpty()) return
        val snapshot = _state.value.tabs
            .filter { !it.isPrivate && it.url.isNotBlank() }
            .mapIndexed { index, tab ->
                SavedTab(
                    url = tab.url,
                    title = tab.displayTitle.ifBlank { tab.host },
                    position = index,
                    sessionState = TabRestore.stateFor(
                        isPrivate = tab.isPrivate,
                        sessionState = engine.captureSessionState(tab.id),
                    ),
                )
            }
        viewModelScope.launch {
            // Saving happens while the process may be going away: never let a
            // failed write surface as a crash during shutdown.
            runCatching { tabSessionRepository.save(snapshot) }
        }
    }

    private fun refreshBookmarkState(url: String) {
        if (url.isBlank()) {
            _state.update { it.copy(isBookmarked = false) }
            return
        }
        viewModelScope.launch {
            val bookmarked = bookmarkRepository.isBookmarked(url)
            // Ignore stale results after the user switched tabs.
            if (_state.value.activeTab?.url == url) {
                _state.update { it.copy(isBookmarked = bookmarked) }
            }
        }
    }

    private fun recordHistory(tabId: String) {
        val tab = _state.value.tabs.firstOrNull { it.id == tabId } ?: return
        if (tab.isPrivate || tab.url.isBlank()) return
        if (lastRecordedUrl[tabId] == tab.url) return
        lastRecordedUrl[tabId] = tab.url
        val title = tab.title.ifBlank { tab.host }
        viewModelScope.launch {
            historyRepository.record(tab.url, title)
            loadRecentHistory()
        }
    }

    private fun updateTab(tabId: String, transform: (BrowserTabUi) -> BrowserTabUi) {
        _state.update { state ->
            state.copy(
                tabs = state.tabs.map { if (it.id == tabId) transform(it) else it },
            )
        }
    }

    /**
     * Called when the app returns to the foreground. Re-locks a private tab even
     * if the user unlocked a minute ago: the unlock is for one foreground stay,
     * not for the day.
     */
    fun onAppResumed() {
        refreshPrivateLock()
    }

    fun onAppBackgrounded() {
        privateUnlockedThisSession = false
        refreshPrivateLock()
    }

    /** The device-credential prompt succeeded; the private tab may show. */
    fun unlockPrivateTabs() {
        privateUnlockedThisSession = true
        _state.update { it.copy(isPrivateLocked = false) }
    }

    private fun refreshPrivateLock() {
        // With no tab in front (home) nothing private is on screen.
        val isPrivateTab = _state.value.activeTab?.isPrivate == true
        val shouldLock = PrivateTabLock.shouldLock(
            lockEnabled = settings.privateTabLock.value,
            isPrivateTab = isPrivateTab,
            unlockedThisSession = privateUnlockedThisSession,
        )
        _state.update { it.copy(isPrivateLocked = shouldLock) }
    }

    fun openDownloads() {
        _state.update { it.copy(isDownloadsVisible = true) }
        downloadsJob?.cancel()
        downloadsJob = viewModelScope.launch {
            while (true) {
                val entries = runCatching { downloadRepository.entries() }.getOrDefault(emptyList())
                _state.update { it.copy(downloads = entries) }
                // Stop polling once nothing is moving: a idle screen should not
                // wake the process every second.
                if (entries.none { it.isActive }) break
                delay(DOWNLOAD_POLL_MS)
            }
        }
    }

    fun closeDownloads() {
        downloadsJob?.cancel()
        downloadsJob = null
        _state.update { it.copy(isDownloadsVisible = false) }
    }

    fun refreshDownloads() {
        viewModelScope.launch {
            val entries = runCatching { downloadRepository.entries() }.getOrDefault(emptyList())
            _state.update { it.copy(downloads = entries) }
        }
    }

    fun cancelDownload(id: Long) {
        viewModelScope.launch {
            downloadRepository.cancel(id)
            refreshDownloads()
        }
    }

    fun removeDownload(id: Long) {
        viewModelScope.launch {
            downloadRepository.remove(id)
            refreshDownloads()
        }
    }

    companion object {
        private const val DOWNLOAD_POLL_MS = 1_000L
        private const val SUGGESTION_DEBOUNCE_MS = 250L
        private const val RECENT_LIMIT = 5
        private const val MAX_SUGGESTIONS = 5

        fun factory(
            engine: BrowserEngine,
            historyRepository: HistoryRepository,
            bookmarkRepository: BookmarkRepository,
            tabSessionRepository: TabSessionRepository,
            collectionRepository: CollectionRepository,
            downloadRepository: DownloadRepository,
            permissionMemory: PermissionMemory,
            settings: UserSettings,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                BrowserViewModel(
                    engine = engine,
                    historyRepository = historyRepository,
                    bookmarkRepository = bookmarkRepository,
                    tabSessionRepository = tabSessionRepository,
                    collectionRepository = collectionRepository,
                    downloadRepository = downloadRepository,
                    permissionMemory = permissionMemory,
                    settings = settings,
                )
            }
        }
    }
}
