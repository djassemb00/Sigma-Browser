package app.sigma.engine

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import org.mozilla.geckoview.GeckoView

/**
 * Hosts the web content for [tabId] inside Compose.
 *
 * A single [GeckoView] instance is reused across tab switches: the viewport
 * swaps sessions instead of rebuilding the view, which keeps memory low and
 * avoids re-creating the surface on every tab change.
 */
@Composable
fun BrowserViewport(
    engine: GeckoBrowserEngine,
    tabId: String?,
    modifier: Modifier = Modifier,
) {
    if (tabId == null) {
        Box(modifier)
        return
    }

    val session = remember(tabId) { engine.sessionFor(tabId) }

    AndroidView(
        modifier = modifier,
        factory = { context -> GeckoView(context) },
        update = { view ->
            if (session == null) {
                view.releaseSession()
            } else if (view.session !== session) {
                view.setSession(session)
            }
        },
        onRelease = { view -> view.releaseSession() },
    )
}
