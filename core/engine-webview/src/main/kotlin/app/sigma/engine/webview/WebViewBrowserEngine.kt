package app.sigma.engine.webview

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import org.json.JSONTokener
import android.webkit.WebViewClient
import app.sigma.engine.BrowserEngine
import app.sigma.engine.DataSaverOptions
import app.sigma.engine.PermissionRequest
import app.sigma.engine.SitePermission
import app.sigma.engine.TabListener
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import android.webkit.PermissionRequest as WebPermissionRequest

/**
 * "Lite" engine built on the system WebView.
 *
 * It implements the same [BrowserEngine] contract as the GeckoView engine, so
 * the whole UI, ViewModel and data layer are shared. It keeps the APK under
 * 10 MB by using the WebView that already ships with Android, at the cost of
 * Gecko-specific guarantees: private tabs are best-effort (no separate cookie
 * jar), the ad blocker is absent, and Gecko's process isolation is gone.
 *
 * All calls must happen on the main thread, exactly like the Gecko engine.
 */
class WebViewBrowserEngine(context: Context) : BrowserEngine {

    private val appContext: Context = context.applicationContext

    private val mainHandler = Handler(Looper.getMainLooper())

    private val tabs = LinkedHashMap<String, WebViewTab>()

    private val pendingGeolocation = mutableMapOf<Long, PendingGeolocation>()

    private val nextPermissionId = AtomicLong(1L)

    private val downloadManager: DownloadManager by lazy {
        appContext.getSystemService(DownloadManager::class.java)
    }

    @Volatile
    private var released = false

    /** Data saver: WebView can stop image loads, so this engine honours it. */
    // The lite engine can stop images and scripts (WebSettings has both
    // switches); it has no per-type media switch, so `media` is ignored here and
    // supportsStrictDataSaver stays false.
    @Volatile
    private var dataSaverOptions: DataSaverOptions = DataSaverOptions.OFF

    private class WebViewTab(
        val id: String,
        val isPrivate: Boolean,
        val listener: TabListener,
    ) {
        var url: String = ""
        var pendingUrl: String? = null
        var desktopMode: Boolean = false
        var view: WebView? = null
    }

    private data class PendingGeolocation(
        val origin: String,
        val callback: GeolocationPermissions.Callback,
    )

    override fun setDataSaver(options: DataSaverOptions) {
        if (dataSaverOptions == options) return
        dataSaverOptions = options
        mainHandler.post {
            tabs.values.forEach { tab -> applyDataSaver(tab) }
        }
    }

    private fun applyDataSaver(tab: WebViewTab) {
        val view = tab.view ?: return
        runCatching {
            view.settings.loadsImagesAutomatically = !dataSaverOptions.images
            view.settings.blockNetworkImage = dataSaverOptions.images
            view.settings.javaScriptEnabled = !dataSaverOptions.scripts
        }
        // Reloading is what makes the change visible: a page keeps the images
        // it already fetched, and an empty frame after a flip would look broken.
        if (tab.url.isNotBlank()) runCatching { view.reload() }
    }

    override fun extractArticle(tabId: String, onResult: (String?) -> Unit) {
        val view = tabs[tabId]?.view
        if (view == null) {
            onResult(null)
            return
        }
        runCatching {
            view.evaluateJavascript(ReaderScript.EXTRACT) { raw -> onResult(decodeJsResult(raw)) }
        }.onFailure { onResult(null) }
    }

    /**
     * WebView hands back a JSON representation ("\"text\"" for a string), while
     * GeckoView hands back the value itself. Reader mode expects the plain text,
     * so the difference is normalised here, in the engine.
     */
    private fun decodeJsResult(raw: String?): String? {
        if (raw == null || raw == "null") return null
        return runCatching {
            when (val decoded = JSONTokener(raw).nextValue()) {
                is String -> decoded
                else -> decoded?.toString()
            }
        }.getOrElse { raw }
    }

    override fun preWarm() {
        if (released) return
        // Creating and destroying a throwaway instance initialises the WebView
        // provider, so the first real page renders faster.
        runCatching { WebView(appContext).destroy() }
    }

    // The lite engine captures no session state (captureSessionState stays null),
    // so a restore request can never reach this point; the parameter exists only
    // to keep one interface for both engines.
    override fun createTab(
        isPrivate: Boolean,
        startUrl: String?,
        listener: TabListener,
        restoredState: String?,
    ): String {
        check(!released) { "Engine already released" }
        val id = UUID.randomUUID().toString()
        tabs[id] = WebViewTab(id = id, isPrivate = isPrivate, listener = listener).also {
            it.pendingUrl = startUrl
            it.url = startUrl.orEmpty()
        }
        return id
    }

    /** Attaches a WebView created by the viewport composable to its tab. */
    @SuppressLint("SetJavaScriptEnabled")
    fun bindView(tabId: String, view: WebView) {
        val tab = tabs[tabId] ?: return
        tab.view = view

        view.settings.apply {
            javaScriptEnabled = !dataSaverOptions.scripts
            domStorageEnabled = true
            databaseEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = true
            displayZoomControls = false
            mediaPlaybackRequiresUserGesture = true
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            cacheMode = if (tab.isPrivate) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
            userAgentString = if (tab.desktopMode) DESKTOP_USER_AGENT else null
            loadsImagesAutomatically = !dataSaverOptions.images
            blockNetworkImage = dataSaverOptions.images
        }

        if (tab.isPrivate) {
            // Best effort: no third-party cookies and no disk cache. Android has
            // no per-tab cookie jar, so this is not real isolation.
            CookieManager.getInstance().setAcceptThirdPartyCookies(view, false)
        }

        view.webViewClient = tabClient(tab)
        view.webChromeClient = tabChrome(tab)
        view.setDownloadListener { url, _, contentDisposition, mimeType, _ ->
            enqueueDownload(tab.isPrivate, url, contentDisposition, mimeType)?.let { downloadId ->
                tab.listener.onDownloadEnqueued(tab.id, downloadId)
            }
        }

        tab.pendingUrl?.let { url ->
            tab.pendingUrl = null
            view.loadUrl(url)
        }
    }

    /** Detaches a WebView that is being released by the composable. */
    fun unbindView(tabId: String) {
        tabs[tabId]?.view = null
    }

    override fun closeTab(tabId: String) {
        val tab = tabs.remove(tabId) ?: return
        tab.view?.let { view ->
            if (tab.isPrivate) {
                runCatching {
                    view.clearCache(true)
                    view.clearHistory()
                }
            }
        }
        if (tab.isPrivate) {
            runCatching { CookieManager.getInstance().flush() }
        }
    }

    override fun selectTab(tabId: String) {
        // Every tab owns its WebView, so switching is pure composition.
    }

    override fun loadUrl(tabId: String, url: String) {
        val tab = tabs[tabId] ?: return
        val view = tab.view
        if (view == null) {
            tab.pendingUrl = url
            return
        }
        view.loadUrl(url)
    }

    override fun reload(tabId: String) {
        tabs[tabId]?.view?.reload()
    }

    override fun stop(tabId: String) {
        tabs[tabId]?.view?.stopLoading()
    }

    override fun goBack(tabId: String) {
        tabs[tabId]?.view?.let { view -> if (view.canGoBack()) view.goBack() }
    }

    override fun goForward(tabId: String) {
        tabs[tabId]?.view?.let { view -> if (view.canGoForward()) view.goForward() }
    }

    override fun setDesktopMode(tabId: String, enabled: Boolean) {
        val tab = tabs[tabId] ?: return
        if (tab.desktopMode == enabled) return
        tab.desktopMode = enabled
        val view = tab.view ?: return
        view.settings.userAgentString = if (enabled) DESKTOP_USER_AGENT else null
        view.reload()
    }

    override fun resolvePermission(requestId: Long, allow: Boolean) {
        val pending = pendingGeolocation.remove(requestId) ?: return
        mainHandler.post {
            runCatching { pending.callback.invoke(pending.origin, allow, allow) }
        }
    }

    override fun shutdown() {
        released = true
        tabs.clear()
        pendingGeolocation.clear()
    }

    private fun tabClient(tab: WebViewTab): WebViewClient = object : WebViewClient() {

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            if (url == null) return
            tab.url = url
            tab.listener.onUrlChanged(tab.id, url)
            tab.listener.onSecurityChanged(tab.id, url.startsWith("https://"))
            tab.listener.onProgress(tab.id, 0, true)
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            if (url != null) {
                tab.url = url
                tab.listener.onUrlChanged(tab.id, url)
            }
            tab.listener.onProgress(tab.id, 100, false)
            notifyNavigationState(tab)
        }

        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
            if (url == null) return
            tab.url = url
            tab.listener.onUrlChanged(tab.id, url)
            notifyNavigationState(tab)
        }

        override fun onReceivedError(
            view: WebView?,
            request: WebResourceRequest?,
            error: WebResourceError?,
        ) {
            // Sub-resource failures must not replace the page with an error screen.
            if (request?.isForMainFrame == true) {
                tab.listener.onLoadFailed(tab.id)
            }
        }
    }

    private fun tabChrome(tab: WebViewTab): WebChromeClient = object : WebChromeClient() {

        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            tab.listener.onProgress(tab.id, newProgress, newProgress < 100)
            if (newProgress >= 100) notifyNavigationState(tab)
        }

        override fun onReceivedTitle(view: WebView?, title: String?) {
            tab.listener.onTitleChanged(tab.id, title.orEmpty())
        }

        override fun onGeolocationPermissionsShowPrompt(
            origin: String?,
            callback: GeolocationPermissions.Callback?,
        ) {
            if (origin == null || callback == null) return
            val host = runCatching { Uri.parse(origin).host }.getOrNull().orEmpty()
            val id = nextPermissionId.getAndIncrement()
            pendingGeolocation[id] = PendingGeolocation(origin, callback)
            tab.listener.onPermissionRequested(
                PermissionRequest(
                    id = id,
                    tabId = tab.id,
                    host = host.ifBlank { origin },
                    permission = SitePermission.LOCATION,
                ),
            )
        }

        // Camera and microphone stay blocked, matching the Gecko engine.
        override fun onPermissionRequest(request: WebPermissionRequest?) {
            request?.deny()
        }
    }

    private fun notifyNavigationState(tab: WebViewTab) {
        val view = tab.view ?: return
        tab.listener.onNavigationStateChanged(tab.id, view.canGoBack(), view.canGoForward())
    }

    private fun enqueueDownload(
        isPrivate: Boolean,
        url: String?,
        contentDisposition: String?,
        mimeType: String?,
    ): Long? {
        if (isPrivate || url == null) return null
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null

        val fileName = safeFileName(contentDisposition, uri)
        val request = DownloadManager.Request(uri)
            .setTitle(fileName)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
        } else {
            request.setDestinationInExternalFilesDir(
                appContext,
                Environment.DIRECTORY_DOWNLOADS,
                fileName,
            )
        }

        mimeType?.takeIf { it.isNotBlank() }?.let(request::setMimeType)
        return runCatching { downloadManager.enqueue(request) }.getOrNull()
    }

    private fun safeFileName(contentDisposition: String?, uri: Uri): String {
        val fromHeader = contentDisposition
            ?.substringAfter("filename=", missingDelimiterValue = "")
            ?.trim()
            ?.trim('"')
            ?.takeIf { it.isNotBlank() }
        val raw = fromHeader ?: uri.lastPathSegment ?: DEFAULT_DOWNLOAD_NAME
        val cleaned = raw.substringAfterLast('/')
            .replace(Regex("[^\\p{L}\\p{N}._-]"), "_")
            .take(MAX_FILE_NAME)
        return cleaned.ifBlank { DEFAULT_DOWNLOAD_NAME }
    }

    private companion object {
        const val DEFAULT_DOWNLOAD_NAME = "download"
        const val MAX_FILE_NAME = 96

        const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
    }
}
