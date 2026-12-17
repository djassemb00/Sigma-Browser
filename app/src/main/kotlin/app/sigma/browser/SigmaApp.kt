package app.sigma.browser

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.sigma.data.BookmarkRepository
import app.sigma.data.HistoryRepository
import app.sigma.data.UserSettings
import app.sigma.engine.GeckoBrowserEngine
import app.sigma.feature.browser.BrowserRoute
import app.sigma.feature.browser.BrowserViewModel
import app.sigma.feature.library.LibraryRoute
import app.sigma.feature.library.LibraryTab
import app.sigma.feature.settings.SettingsRoute

private enum class AppDestination { BROWSER, HISTORY, BOOKMARKS, SETTINGS }

/**
 * Minimal state-based navigation: three destinations plus the browser. The
 * browser ViewModel lives in the Activity, so leaving and returning keeps tabs
 * and scroll position intact.
 */
@Composable
fun SigmaApp(
    browserViewModel: BrowserViewModel,
    engine: GeckoBrowserEngine,
    historyRepository: HistoryRepository,
    bookmarkRepository: BookmarkRepository,
    settings: UserSettings,
) {
    var destinationName by rememberSaveable { mutableStateOf(AppDestination.BROWSER.name) }
    val destination = AppDestination.valueOf(destinationName)

    when (destination) {
        AppDestination.BROWSER -> BrowserRoute(
            viewModel = browserViewModel,
            engine = engine,
            onOpenHistory = { destinationName = AppDestination.HISTORY.name },
            onOpenBookmarks = { destinationName = AppDestination.BOOKMARKS.name },
            onOpenSettings = { destinationName = AppDestination.SETTINGS.name },
        )

        AppDestination.HISTORY, AppDestination.BOOKMARKS -> LibraryRoute(
            historyRepository = historyRepository,
            bookmarkRepository = bookmarkRepository,
            initialTab = if (destination == AppDestination.HISTORY) {
                LibraryTab.HISTORY
            } else {
                LibraryTab.BOOKMARKS
            },
            onBack = { destinationName = AppDestination.BROWSER.name },
            onOpenUrl = { url ->
                browserViewModel.navigate(url)
                destinationName = AppDestination.BROWSER.name
            },
        )

        AppDestination.SETTINGS -> SettingsRoute(
            settings = settings,
            historyRepository = historyRepository,
            bookmarkRepository = bookmarkRepository,
            onBack = { destinationName = AppDestination.BROWSER.name },
        )
    }
}
