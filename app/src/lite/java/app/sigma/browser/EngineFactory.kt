package app.sigma.browser

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.sigma.engine.BrowserEngine
import app.sigma.engine.webview.WebViewBrowserEngine
import app.sigma.engine.webview.WebViewViewport

/**
 * Flavor hook for the "lite" build: the system WebView, with no bundled engine.
 *
 * Same UI and ViewModel as the Gecko build; only the web engine changes, which
 * keeps the APK under 10 MB.
 */
fun createBrowserEngine(context: Context): BrowserEngine = WebViewBrowserEngine(context)

/** Renders the WebView for the active tab. */
@Composable
fun EngineViewport(engine: BrowserEngine, tabId: String?, modifier: Modifier) {
    WebViewViewport(engine = engine as WebViewBrowserEngine, tabId = tabId, modifier = modifier)
}
