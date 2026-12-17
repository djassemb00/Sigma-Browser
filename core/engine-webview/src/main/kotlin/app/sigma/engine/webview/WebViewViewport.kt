package app.sigma.engine.webview

import android.webkit.WebView
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Hosts the Lite engine's web content for [tabId].
 *
 * Every tab owns its own [WebView], so switching tabs needs no session swap —
 * the composable simply renders a different view.
 */
@Composable
fun WebViewViewport(
    engine: WebViewBrowserEngine,
    tabId: String?,
    modifier: Modifier = Modifier,
) {
    if (tabId == null) {
        Box(modifier)
        return
    }

    key(tabId) {
        AndroidView(
            modifier = modifier,
            factory = { context ->
                WebView(context).also { view -> engine.bindView(tabId, view) }
            },
            onRelease = { view ->
                engine.unbindView(tabId)
                view.destroy()
            },
        )
    }
}
