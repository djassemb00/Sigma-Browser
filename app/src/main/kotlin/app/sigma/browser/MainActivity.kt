package app.sigma.browser

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sigma.data.ThemeMode
import app.sigma.designsystem.theme.SigmaTheme
import app.sigma.feature.browser.BrowserViewModel

class MainActivity : ComponentActivity() {

    private val sigmaApp: SigmaApplication
        get() = application as SigmaApplication

    private lateinit var browserViewModel: BrowserViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        browserViewModel = ViewModelProvider(
            this,
            BrowserViewModel.factory(
                engine = sigmaApp.engine,
                historyRepository = sigmaApp.historyRepository,
                bookmarkRepository = sigmaApp.bookmarkRepository,
                tabSessionRepository = sigmaApp.tabSessionRepository,
                collectionRepository = sigmaApp.collectionRepository,
                downloadRepository = sigmaApp.downloadRepository,
                permissionMemory = sigmaApp.permissionMemory,
                settings = sigmaApp.settings,
            ),
        )[BrowserViewModel::class.java]

        // Downloaded blocklist rules, wired lazily: the engine reads the file on
        // the extension's thread when it asks, not here on the main thread.
        sigmaApp.engine.setDownloadedBlockHostsProvider {
            val version = sigmaApp.blocklistUpdater.installedVersion() ?: 0
            version to sigmaApp.blocklistUpdater.installedHosts()
        }

        // The crash file is read once, then deleted. No report, no banner.
        browserViewModel.offerCrashReport(CrashGuard.consume(this))

        setContent {
            val themeMode by sigmaApp.settings.theme.collectAsStateWithLifecycle()
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            SigmaTheme(darkTheme = darkTheme) {
                SigmaApp(
                    browserViewModel = browserViewModel,
                    viewport = { tabId, modifier ->
                        EngineViewport(sigmaApp.engine, tabId, modifier)
                    },
                    historyRepository = sigmaApp.historyRepository,
                    bookmarkRepository = sigmaApp.bookmarkRepository,
                    collectionRepository = sigmaApp.collectionRepository,
                    permissionMemory = sigmaApp.permissionMemory,
                    blocklistUpdater = sigmaApp.blocklistUpdater,
                    adBlockingAvailable = sigmaApp.engine.supportsAdBlocking,
                    strictDataSaverAvailable = sigmaApp.engine.supportsStrictDataSaver,
                    settings = sigmaApp.settings,
                )
            }

            // Cold start ends when the home screen is actually on screen, not
            // when the activity is created. Play Vitals and `adb shell am
            // start -W` both read this marker, so it must mean "drawn".
            LaunchedEffect(Unit) {
                withFrameNanos { }
                withFrameNanos { }
                reportFullyDrawn()
            }
        }

        handleIntent(intent)
    }

    override fun onStop() {
        super.onStop()
        if (this::browserViewModel.isInitialized) {
            browserViewModel.saveTabs()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    /** Opens links sent from other apps (VIEW http/https). */
    private fun handleIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val url = intent.data?.toString() ?: return
        browserViewModel.navigate(url)
    }
}
