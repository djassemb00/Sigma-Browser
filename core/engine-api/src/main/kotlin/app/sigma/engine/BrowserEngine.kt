package app.sigma.engine

/**
 * Engine-agnostic facade over the web engine.
 *
 * The UI and ViewModels depend on this interface only, so the GeckoView
 * implementation can be swapped for a WebView-based "Lite" engine without
 * touching product code (see docs/PLAN_AR.md — risk R10).
 */
enum class SitePermission {
    LOCATION,
    NOTIFICATIONS,
}

/** A site permission prompt waiting for the user's decision. */
data class PermissionRequest(
    val id: Long,
    val tabId: String,
    val host: String,
    val permission: SitePermission,
)

/**
 * What the data saver should stop loading right now.
 *
 * The extras only mean something with [images] on: a user who turned the master
 * switch off expects the whole page back, whatever the sub-switches were left
 * at. [of] is the only place that rule lives, so both engines and the UI agree.
 */
data class DataSaverOptions(
    val images: Boolean,
    val media: Boolean,
    val scripts: Boolean,
) {
    companion object {
        val OFF = DataSaverOptions(images = false, media = false, scripts = false)

        fun of(enabled: Boolean, blockMedia: Boolean, blockScripts: Boolean): DataSaverOptions =
            if (!enabled) {
                OFF
            } else {
                DataSaverOptions(images = true, media = blockMedia, scripts = blockScripts)
            }
    }
}

interface BrowserEngine {

    /**
     * Creates a tab and returns its stable id. Must be called on the main thread.
     *
     * [restoredState] comes from [captureSessionState]. The engine applies it
     * while the session is still closed (GeckoView wants the restore before
     * `open()`), and loads [startUrl] itself if the state cannot be applied, so
     * a damaged state falls back to a plain load instead of an empty tab.
     */
    fun createTab(
        isPrivate: Boolean,
        startUrl: String?,
        listener: TabListener,
        restoredState: String? = null,
    ): String

    fun closeTab(tabId: String)

    fun selectTab(tabId: String)

    fun loadUrl(tabId: String, url: String)

    fun reload(tabId: String)

    fun stop(tabId: String)

    fun goBack(tabId: String)

    fun goForward(tabId: String)

    /** Switches the tab between desktop and mobile user agents, then reloads. */
    fun setDesktopMode(tabId: String, enabled: Boolean)

    /**
     * Supplies the blocklist rules the app downloaded and verified.
     *
     * A provider, not a list, so the engine reads the file on the thread that
     * asks for it (the extension's message thread) instead of the main thread at
     * start-up. Called at most once per process; a new list applies on next
     * launch. Engines that cannot apply foreign rules ignore this.
     */
    fun setDownloadedBlockHostsProvider(provider: () -> Pair<Int, List<String>>) {}

    /** Grants or denies a previously emitted [PermissionRequest]. */
    fun resolvePermission(requestId: Long, allow: Boolean)

    /**
     * Extracts the readable text of the current page for reader mode.
     *
     * GeckoView does this natively (page extraction with boilerplate removal);
     * WebView runs the shipped extraction script. Both hand back the same
     * transport: a title line followed by blank-line separated paragraphs, or
     * null when the page has no article.
     */
    /**
     * Serialized session state (history, scroll position, form data) so a tab
     * can come back exactly as the user left it. Null means "this engine cannot
     * capture one" — the lite engine's WebView has no portable equivalent.
     */
    fun captureSessionState(tabId: String): String? = null

    /**
     * True when this engine ships the built-in ad blocker and can switch it off.
     * The lite engine inherits the system WebView, which has no extension
     * support, so it reports false and the settings row says so instead of
     * offering a switch that does nothing.
     */
    val supportsAdBlocking: Boolean get() = false

    /** Turns the bundled blocker on or off. Default: nothing to turn. */
    fun setAdBlockingEnabled(enabled: Boolean) {}

    /**
     * Applies the data saver. An engine that cannot do part of it ignores that
     * part; [supportsStrictDataSaver] tells the UI whether media blocking is
     * real before it offers the switch.
     *
     * Default is a no-op: GeckoView 150 cannot stop image loads from the app
     * side, and pretending otherwise would ship a switch that does nothing.
     */
    fun setDataSaver(options: DataSaverOptions) {}

    /** True when the engine can stop video/media loads too, not only images. */
    val supportsStrictDataSaver: Boolean get() = false

    fun extractArticle(tabId: String, onResult: (String?) -> Unit)

    /** Warms up the engine so the first tab opens faster. Safe to call early. */
    fun preWarm()

    fun shutdown()
}

/** Callbacks emitted by a tab. Implementations may invoke these from any thread. */
interface TabListener {

    fun onTitleChanged(tabId: String, title: String)

    fun onUrlChanged(tabId: String, url: String)

    fun onProgress(tabId: String, progress: Int, isLoading: Boolean)

    fun onNavigationStateChanged(tabId: String, canGoBack: Boolean, canGoForward: Boolean)

    fun onSecurityChanged(tabId: String, isSecure: Boolean)

    fun onCloseRequested(tabId: String)

    fun onPermissionRequested(request: PermissionRequest)

    /** The page finished loading with an error (offline, DNS, TLS, timeout). */
    fun onLoadFailed(tabId: String)

    /**
     * [count] resources were blocked by the engine's tracking protection.
     * Engines without built-in protection simply never call it.
     */
    fun onBlocked(tabId: String, count: Int) {}

    /**
     * A download was handed to the system DownloadManager with this id, so the
     * app can list it in its own downloads screen. The system still owns the
     * transfer; we only track the id.
     */
    fun onDownloadEnqueued(tabId: String, downloadId: Long) {}
}
