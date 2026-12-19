package app.sigma.engine

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController
import org.mozilla.geckoview.WebResponse
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * GeckoView-backed [BrowserEngine].
 *
 * All GeckoView calls must happen on the main thread, so this class is created
 * and used from the UI process. Session delegates are delivered on the main
 * thread as well; the ViewModel applies the results through thread-safe state.
 */
class GeckoBrowserEngine(context: Context) : BrowserEngine {

    private val appContext: Context = context.applicationContext

    private val tabs = LinkedHashMap<String, GeckoTab>()

    private val mainHandler = Handler(Looper.getMainLooper())

    private val downloadManager: DownloadManager by lazy {
        appContext.getSystemService(DownloadManager::class.java)
    }

    private val pendingPermissions = mutableMapOf<Long, GeckoResult<Int>>()

    private var nextPermissionId = 1L

    /**
     * Created lazily so app start-up does not block on engine initialisation.
     * The bundled blocker extension is installed once, as early as possible.
     */
    private val runtime: GeckoRuntime by lazy {
        GeckoRuntime.create(appContext).also { runtime ->
            // ensureBuiltIn keeps the extension across launches; installBuiltIn
            // re-installed it every start. The id must match manifest.json.
            runtime.webExtensionController
                .ensureBuiltIn(BLOCKER_ASSET, BLOCKER_ID)
                .accept { extension ->
                    blockerExtension = extension
                    extension?.setMessageDelegate(dataSaverDelegate, NATIVE_APP)
                    // The user's saved choice must win over the default-on
                    // extension, including on the very first launch.
                    if (!adBlockingEnabled) setAdBlockingEnabled(false)
                }
        }
    }

    /**
     * Data saver. GeckoView 150 has no API to stop image loads, so the bundled
     * blocker extension does it: it asks this delegate for the flag on each
     * top-level navigation and blocks `type: image` requests while it is on.
     */
    /** The extension object, kept so it can be enabled/disabled by the user. */
    @Volatile
    private var blockerExtension: WebExtension? = null

    @Volatile
    private var adBlockingEnabled = true

    override val supportsAdBlocking: Boolean get() = true

    override fun setAdBlockingEnabled(enabled: Boolean) {
        adBlockingEnabled = enabled
        val extension = blockerExtension ?: return
        val controller = runCatching { runtime.webExtensionController }.getOrNull() ?: return
        runCatching {
            if (enabled) {
                controller.enable(extension, WebExtensionController.EnableSource.USER)
            } else {
                controller.disable(extension, WebExtensionController.EnableSource.USER)
            }
        }
        // Blocking already-loaded pages stay as they are; reload so turning the
        // blocker off actually restores what the user was missing.
        mainHandler.post {
            tabs.values.forEach { tab -> runCatching { tab.session.reload() } }
        }
    }

    @Volatile
    private var dataSaverOptions: DataSaverOptions = DataSaverOptions.OFF

    /** Downloaded rules, read at most once per process (see the interface docs). */
    @Volatile
    private var hostsProvider: (() -> Pair<Int, List<String>>)? = null

    @Volatile
    private var hostsCache: Pair<Int, List<String>>? = null

    override fun setDownloadedBlockHostsProvider(provider: () -> Pair<Int, List<String>>) {
        hostsProvider = provider
    }

    /** Empty when no list is installed, or when reading it failed. */
    private fun downloadedHosts(): Pair<Int, List<String>> {
        hostsCache?.let { return it }
        val provider = hostsProvider ?: return 0 to emptyList()
        val value = runCatching { provider() }.getOrDefault(0 to emptyList<String>())
        hostsCache = value
        return value
    }

    private val dataSaverDelegate = object : WebExtension.MessageDelegate {
        override fun onMessage(
            nativeApp: String,
            message: Any,
            sender: WebExtension.MessageSender,
        ): GeckoResult<Any> {
            // Nothing secret crosses here: the reply is one boolean. The sender
            // is our own built-in extension, and the flag is the user's choice.
            val reply = JSONObject()
                .put("dataSaver", dataSaverOptions.images)
                .put("media", dataSaverOptions.media)
                .put("scripts", dataSaverOptions.scripts)
            // Downloaded rules travel in the same reply the extension already
            // asks for. They are omitted, not sent empty, when none are installed:
            // an empty array would tell the extension to drop its downloaded set.
            val (version, hosts) = downloadedHosts()
            if (hosts.isNotEmpty()) {
                reply.put("version", version)
                reply.put("hosts", JSONArray(hosts))
            }
            return GeckoResult.fromValue<Any>(reply)
        }
    }

    @Volatile
    private var released = false

    override fun resolvePermission(requestId: Long, allow: Boolean) {
        val result = pendingPermissions.remove(requestId) ?: return
        val value = if (allow) ALLOW else DENY
        mainHandler.post { runCatching { result.complete(value) } }
    }

    /**
     * GeckoView has no synchronous `getSessionState` (it was removed in v82);
     * the engine pushes the state through ProgressDelegate, so we keep the last
     * one per tab. That is also the state the user would want restored: the
     * most recent, not a snapshot taken at an arbitrary moment.
     */
    @Volatile
    private var sessionStates = mutableMapOf<String, String>()

    override fun captureSessionState(tabId: String): String? =
        synchronized(sessionStates) { sessionStates[tabId] }

    override val supportsStrictDataSaver: Boolean = true

    override fun setDataSaver(options: DataSaverOptions) {
        if (dataSaverOptions == options) return
        dataSaverOptions = options
        // The extension re-reads the flag on the next navigation. Reload the
        // open tabs so the change is visible now, like the lite engine does.
        mainHandler.post {
            tabs.values.forEach { tab -> runCatching { tab.session.reload() } }
        }
    }

    /**
     * Reader extraction through GeckoView's own page extractor: Mozilla's
     * boilerplate removal runs in the content process, so the app never parses
     * page HTML and paywalled/marketing chrome is dropped before it arrives.
     */
    override fun extractArticle(tabId: String, onResult: (String?) -> Unit) {
        val tab = tabs[tabId]
        if (tab == null) {
            onResult(null)
            return
        }
        runCatching {
            // GeckoView 150 exposes the no-argument extractor; the ContentParams
            // variant (boilerplate removal, plain prose) lands in later versions.
            tab.session.sessionPageExtractor
                .getPageContent()
                .accept { content -> onResult(content) }
        }.onFailure { onResult(null) }
    }

    override fun preWarm() {
        if (!released) runtime
    }

    override fun createTab(
        isPrivate: Boolean,
        startUrl: String?,
        listener: TabListener,
        restoredState: String?,
    ): String {
        check(!released) { "Engine already released" }

        val id = UUID.randomUUID().toString()
        val settings = GeckoSessionSettings.Builder()
            .usePrivateMode(isPrivate)
            .useTrackingProtection(true)
            .build()

        val tab = GeckoTab(
            id = id,
            isPrivate = isPrivate,
            session = GeckoSession(settings),
            listener = listener,
        )
        tabs[id] = tab
        tab.open(runtime, startUrl, restoredState)
        return id
    }

    override fun closeTab(tabId: String) {
        tabs.remove(tabId)?.close()
        synchronized(sessionStates) { sessionStates.remove(tabId) }
    }

    override fun selectTab(tabId: String) {
        // A single GeckoView is reused; BrowserViewport attaches the selected
        // session, so there is nothing to switch inside the engine yet.
    }

    override fun loadUrl(tabId: String, url: String) {
        tabs[tabId]?.session?.loadUri(url)
    }

    override fun reload(tabId: String) {
        tabs[tabId]?.session?.reload()
    }

    override fun stop(tabId: String) {
        tabs[tabId]?.let { tab ->
            tab.markStoppedByUser()
            tab.session.stop()
        }
    }

    override fun goBack(tabId: String) {
        tabs[tabId]?.session?.goBack()
    }

    override fun setDesktopMode(tabId: String, enabled: Boolean) {
        tabs[tabId]?.setDesktopMode(enabled)
    }

    override fun goForward(tabId: String) {
        tabs[tabId]?.session?.goForward()
    }

    /** Exposed for [BrowserViewport]; not part of the engine-agnostic API. */
    fun sessionFor(tabId: String): GeckoSession? = tabs[tabId]?.session

    override fun shutdown() {
        released = true
        tabs.values.forEach(GeckoTab::close)
        tabs.clear()
        pendingPermissions.values.forEach { result ->
            runCatching { result.complete(DENY) }
        }
        pendingPermissions.clear()
    }

    /**
     * Downloads are handled by the system DownloadManager so they survive the
     * app and appear in the standard Downloads UI.
     *
     * Private tabs never download: writing a file from a private session would
     * leave a trace outside the private container.
     */
    private fun enqueueDownload(
        isPrivate: Boolean,
        response: WebResponse,
    ): Long? {
        if (isPrivate) return null

        val uri = runCatching { Uri.parse(response.uri) }.getOrNull() ?: return null
        // GeckoView lowercases header names and exposes validated download metadata.
        val headers = response.headers.orEmpty()
        val fileName = safeFileName(headers["webresponseinfo-filename"], uri)

        val request = DownloadManager.Request(uri)
            .setTitle(fileName)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // No storage permission needed for public Downloads on Android 10+.
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
        } else {
            // Older devices would need WRITE_EXTERNAL_STORAGE; use the
            // app-specific directory instead of asking for a broad permission.
            request.setDestinationInExternalFilesDir(
                appContext,
                Environment.DIRECTORY_DOWNLOADS,
                fileName,
            )
        }

        val contentType = headers["webresponseinfo-contenttype"] ?: headers["content-type"]
        contentType?.takeIf { it.isNotBlank() }?.let(request::setMimeType)

        return runCatching { downloadManager.enqueue(request) }.getOrNull()
    }

    private fun safeFileName(name: String?, uri: Uri): String {
        val raw = name?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment
            ?: DEFAULT_DOWNLOAD_NAME
        // Keep Unicode letters so Arabic file names stay readable.
        val cleaned = raw.substringAfterLast('/')
            .replace(Regex("[^\\p{L}\\p{N}._-]"), "_")
            .take(MAX_FILE_NAME)
        return cleaned.ifBlank { DEFAULT_DOWNLOAD_NAME }
    }

    private fun handleContentPermission(
        tabId: String,
        permission: GeckoSession.PermissionDelegate.ContentPermission,
    ): GeckoResult<Int> {
        val result = GeckoResult<Int>()
        val raw = permission.permission

        // Muted autoplay is granted silently: prompting for it would be noise.
        if (isAutoplay(raw)) {
            result.complete(ALLOW)
            return result
        }

        val sitePermission = when (raw) {
            GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION -> SitePermission.LOCATION
            GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION ->
                SitePermission.NOTIFICATIONS
            else -> null
        }

        if (sitePermission == null) {
            // Unknown permissions are denied: never grant what we cannot explain.
            result.complete(DENY)
            return result
        }

        val uriString = permission.uri
        val host = runCatching { Uri.parse(uriString).host }.getOrNull() ?: uriString
        val requestId = nextPermissionId++
        pendingPermissions[requestId] = result
        tabs[tabId]?.listener?.onPermissionRequested(
            PermissionRequest(
                id = requestId,
                tabId = tabId,
                host = host,
                permission = sitePermission,
            ),
        )
        return result
    }

    private fun isAutoplay(permission: Int): Boolean =
        permission == GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE ||
            permission == GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE

    private companion object {
        /** Built-in extensions are loaded from the APK, without signing. */
        const val BLOCKER_ASSET = "resource://android/assets/blocker/"

        /** Must match browser_specific_settings.gecko.id in blocker/manifest.json. */
        const val BLOCKER_ID = "blocker@sigma.browser"

        /** Native-app id the extension addresses with runtime.sendNativeMessage. */
        const val NATIVE_APP = "sigma"

        private val ALLOW = GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
        private val DENY = GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY

        const val DEFAULT_DOWNLOAD_NAME = "download"
        const val MAX_FILE_NAME = 80
    }

    private inner class GeckoTab(
        val id: String,
        val isPrivate: Boolean,
        val session: GeckoSession,
        val listener: TabListener,
    ) {
        private var canGoBack = false
        private var canGoForward = false
        private var stoppedByUser = false

        fun markStoppedByUser() {
            stoppedByUser = true
        }

        var isDesktopMode = false
            private set

        fun setDesktopMode(enabled: Boolean) {
            if (isDesktopMode == enabled) return
            isDesktopMode = enabled
            session.settings.userAgentMode = if (enabled) {
                GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
            } else {
                GeckoSessionSettings.USER_AGENT_MODE_MOBILE
            }
            session.reload()
        }

        fun open(runtime: GeckoRuntime, startUrl: String?, restoredState: String?) {
            session.progressDelegate = object : GeckoSession.ProgressDelegate {
                override fun onPageStart(session: GeckoSession, url: String) {
                    stoppedByUser = false
                    listener.onUrlChanged(id, url)
                    listener.onProgress(id, 0, true)
                }

                override fun onPageStop(session: GeckoSession, success: Boolean) {
                    listener.onProgress(id, 100, false)
                    // A load the user cancelled on purpose is not an error.
                    if (!success && !stoppedByUser) {
                        listener.onLoadFailed(id)
                    }
                }

                override fun onProgressChange(session: GeckoSession, progress: Int) {
                    listener.onProgress(id, progress, progress < 100)
                }

                override fun onSecurityChange(
                    session: GeckoSession,
                    securityInfo: GeckoSession.ProgressDelegate.SecurityInformation,
                ) {
                    listener.onSecurityChanged(id, securityInfo.isSecure)
                }

                override fun onSessionStateChange(
                    session: GeckoSession,
                    sessionState: GeckoSession.SessionState,
                ) {
                    // Private tabs keep their state in memory only: the map dies
                    // with the process and nothing is written for them anyway.
                    synchronized(sessionStates) {
                        sessionStates[id] = sessionState.toString()
                    }
                }
            }

            session.navigationDelegate = object : GeckoSession.NavigationDelegate {
                override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                    this@GeckoTab.canGoBack = canGoBack
                    listener.onNavigationStateChanged(id, canGoBack, canGoForward)
                }

                override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                    this@GeckoTab.canGoForward = canGoForward
                    listener.onNavigationStateChanged(id, canGoBack, canGoForward)
                }
            }

            session.permissionDelegate = object : GeckoSession.PermissionDelegate {
                override fun onContentPermissionRequest(
                    session: GeckoSession,
                    perm: GeckoSession.PermissionDelegate.ContentPermission,
                ): GeckoResult<Int> = handleContentPermission(id, perm)
            }

            // Tracking protection is on in the session settings; this is where
            // the engine tells us it actually removed something, so the UI can
            // show a real number instead of a marketing badge.
            session.contentBlockingDelegate = object : ContentBlocking.Delegate {
                override fun onContentBlocked(
                    session: GeckoSession,
                    event: ContentBlocking.BlockEvent,
                ) {
                    listener.onBlocked(id, 1)
                }
            }

            session.contentDelegate = object : GeckoSession.ContentDelegate {
                override fun onTitleChange(session: GeckoSession, title: String?) {
                    listener.onTitleChanged(id, title.orEmpty())
                }

                override fun onCloseRequest(session: GeckoSession) {
                    listener.onCloseRequested(id)
                }

                override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
                    enqueueDownload(isPrivate, response)?.let { downloadId ->
                        listener.onDownloadEnqueued(id, downloadId)
                    }
                }

                /**
                 * Gecko's content process died (OOM, GPU reset, renderer
                 * sandbox). The tab is still ours, so show the Arabic error
                 * screen with "retry" instead of a frozen white page.
                 */
                override fun onCrash(session: GeckoSession) {
                    listener.onLoadFailed(id)
                }

                override fun onKill(session: GeckoSession) {
                    listener.onLoadFailed(id)
                }
            }

            // GeckoView applies a restored state to a session that has not been
            // opened yet; restoring an already-open session would collide with
            // its live history. A state that fails to parse must not leave an
            // empty tab behind, so the URL is the fallback rather than the norm.
            val parsed = restoredState
                ?.takeIf { it.isNotBlank() }
                ?.let { state -> runCatching { GeckoSession.SessionState.fromString(state) }.getOrNull() }
            val restored = parsed?.let { state ->
                runCatching {
                    session.restoreState(state)
                    true
                }.getOrDefault(false)
            } ?: false
            session.open(runtime)
            if (!restored && startUrl != null) session.loadUri(startUrl)
        }

        fun close() {
            session.close()
        }
    }
}
