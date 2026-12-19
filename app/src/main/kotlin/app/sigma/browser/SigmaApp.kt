package app.sigma.browser

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.sigma.data.BlocklistUpdater
import app.sigma.data.BookmarkRepository
import app.sigma.data.CollectionRepository
import app.sigma.data.HistoryRepository
import app.sigma.data.SearchEngine
import app.sigma.data.PermissionMemory
import app.sigma.data.UserSettings
import app.sigma.feature.browser.BrowserRoute
import app.sigma.feature.browser.BrowserViewModel
import app.sigma.feature.library.LibraryRoute
import app.sigma.feature.library.LibraryTab
import app.sigma.feature.settings.SettingsRoute

private enum class AppDestination { BROWSER, HISTORY, BOOKMARKS, COLLECTIONS, SETTINGS }

/**
 * Minimal state-based navigation: three destinations plus the browser. The
 * browser ViewModel lives in the Activity, so leaving and returning keeps tabs
 * and scroll position intact.
 */
@Composable
fun SigmaApp(
    browserViewModel: BrowserViewModel,
    viewport: @Composable (tabId: String?, modifier: Modifier) -> Unit,
    historyRepository: HistoryRepository,
    bookmarkRepository: BookmarkRepository,
    collectionRepository: CollectionRepository,
    settings: UserSettings,
    blocklistUpdater: BlocklistUpdater,
    permissionMemory: PermissionMemory,
    adBlockingAvailable: Boolean,
    strictDataSaverAvailable: Boolean,
) {
    var destinationName by rememberSaveable { mutableStateOf(AppDestination.BROWSER.name) }
    val searchEngine by settings.searchEngine.collectAsStateWithLifecycle()
    val destination = AppDestination.valueOf(destinationName)

    when (destination) {
        AppDestination.BROWSER -> BrowserRoute(
            viewModel = browserViewModel,
            viewport = viewport,
            onOpenHistory = { destinationName = AppDestination.HISTORY.name },
            onOpenBookmarks = { destinationName = AppDestination.BOOKMARKS.name },
            onOpenCollectionsList = { destinationName = AppDestination.COLLECTIONS.name },
            engines = SearchEngine.entries,
            searchEngine = searchEngine,
            onSelectSearchEngine = settings::setSearchEngine,
            onOpenSettings = { destinationName = AppDestination.SETTINGS.name },
        )

        AppDestination.HISTORY,
        AppDestination.BOOKMARKS,
        AppDestination.COLLECTIONS,
        -> LibraryRoute(
            historyRepository = historyRepository,
            bookmarkRepository = bookmarkRepository,
            collectionRepository = collectionRepository,
            initialTab = when (destination) {
                AppDestination.HISTORY -> LibraryTab.HISTORY
                AppDestination.BOOKMARKS -> LibraryTab.BOOKMARKS
                else -> LibraryTab.COLLECTIONS
            },
            onBack = { destinationName = AppDestination.BROWSER.name },
            onOpenUrl = { url ->
                browserViewModel.navigate(url)
                destinationName = AppDestination.BROWSER.name
            },
        )

        AppDestination.SETTINGS -> SettingsRoute(
            settings = settings,
            permissionMemory = permissionMemory,
            adBlockingAvailable = adBlockingAvailable,
            strictDataSaverAvailable = strictDataSaverAvailable,
            historyRepository = historyRepository,
            bookmarkRepository = bookmarkRepository,
            // Single source of truth for the version, straight from Gradle.
            blocklistUpdater = blocklistUpdater,
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            // The flavor decides which APK the update check offers; the ABI
            // list is what this device can actually install.
            isLite = BuildConfig.FLAVOR == "lite",
            deviceAbis = Build.SUPPORTED_ABIS.toList(),
            onBack = { destinationName = AppDestination.BROWSER.name },
        )
    }
}
