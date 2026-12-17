package app.sigma.browser

import android.app.Application
import app.sigma.data.BookmarkRepository
import app.sigma.data.CollectionRepository
import app.sigma.data.HistoryRepository
import app.sigma.data.SigmaDatabase
import app.sigma.data.SqliteBookmarkRepository
import app.sigma.data.SqliteCollectionRepository
import app.sigma.data.SqliteHistoryRepository
import app.sigma.data.SqliteTabSessionRepository
import app.sigma.data.TabSessionRepository
import app.sigma.data.UserSettings
import app.sigma.engine.GeckoBrowserEngine

/**
 * Process-wide singletons. The engine must outlive every Activity so the
 * GeckoRuntime is created once and tabs survive configuration changes.
 *
 * Manual DI keeps the build free of annotation processors; see docs/BUILD.md.
 */
class SigmaApplication : Application() {

    val engine: GeckoBrowserEngine by lazy { GeckoBrowserEngine(this) }

    private val database: SigmaDatabase by lazy { SigmaDatabase(this) }

    val historyRepository: HistoryRepository by lazy { SqliteHistoryRepository(database) }

    val bookmarkRepository: BookmarkRepository by lazy { SqliteBookmarkRepository(database) }

    val tabSessionRepository: TabSessionRepository by lazy { SqliteTabSessionRepository(database) }

    val collectionRepository: CollectionRepository by lazy { SqliteCollectionRepository(database) }

    val settings: UserSettings by lazy { UserSettings(this) }
}
