package app.sigma.browser

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.sigma.engine.BrowserEngine
import app.sigma.engine.BrowserViewport
import app.sigma.engine.GeckoBrowserEngine

/**
 * Flavor hook for the "gecko" build: the full GeckoView engine.
 *
 * The rest of the app only knows [BrowserEngine], so the engine is chosen here
 * at compile time and the Lite build never links GeckoView at all.
 */
fun createBrowserEngine(context: Context): BrowserEngine = GeckoBrowserEngine(context)

/** Renders GeckoView for the active tab. */
@Composable
fun EngineViewport(engine: BrowserEngine, tabId: String?, modifier: Modifier) {
    BrowserViewport(engine = engine as GeckoBrowserEngine, tabId = tabId, modifier = modifier)
}
