package app.sigma.browser

import android.app.Application
import android.os.Build
import android.os.StrictMode
import app.sigma.data.BookmarkRepository
import app.sigma.data.CollectionRepository
import app.sigma.data.HistoryRepository
import app.sigma.data.AndroidDownloadRepository
import app.sigma.data.AndroidPermissionMemory
import app.sigma.data.DownloadRepository
import app.sigma.data.PermissionMemory
import app.sigma.data.SigmaDatabase
import app.sigma.data.BlocklistUpdater
import app.sigma.data.SqliteBookmarkRepository
import app.sigma.data.SqliteCollectionRepository
import app.sigma.data.SqliteHistoryRepository
import app.sigma.data.SqliteTabSessionRepository
import app.sigma.data.TabSessionRepository
import app.sigma.data.UserSettings
import app.sigma.engine.BrowserEngine

/**
 * Process-wide singletons. The engine must outlive every Activity so the
 * runtime is created once and tabs survive configuration changes.
 *
 * Manual DI keeps the build free of annotation processors; see docs/BUILD.md.
 */
class SigmaApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        // Installed first: if anything below throws, the next launch can say so.
        CrashGuard.install(this)
        if (BuildConfig.DEBUG) {
            // Loud in debug, absent in release: any disk or network call that
            // sneaks onto the main thread shows up in logcat during development
            // instead of becoming a frozen frame in production.
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder()
                    .detectDiskReads()
                    .detectDiskWrites()
                    .detectNetwork()
                    .penaltyLog()
                    .build(),
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                StrictMode.setVmPolicy(
                    StrictMode.VmPolicy.Builder()
                        .detectUnsafeIntentLaunch()
                        .penaltyLog()
                        .build(),
                )
            }
        }
    }

    /** GeckoView in the "gecko" flavor, the system WebView in "lite". */
    val engine: BrowserEngine by lazy { createBrowserEngine(this).also { it.preWarm() } }

    private val database: SigmaDatabase by lazy { SigmaDatabase(this) }

    val historyRepository: HistoryRepository by lazy { SqliteHistoryRepository(database) }

    val bookmarkRepository: BookmarkRepository by lazy { SqliteBookmarkRepository(database) }

    val tabSessionRepository: TabSessionRepository by lazy { SqliteTabSessionRepository(database) }

    val collectionRepository: CollectionRepository by lazy { SqliteCollectionRepository(database) }

    val downloadRepository: DownloadRepository by lazy { AndroidDownloadRepository(this) }

    val permissionMemory: PermissionMemory by lazy { AndroidPermissionMemory(this) }

    val settings: UserSettings by lazy { UserSettings(this) }

    /**
     * Signed blocklist source, compiled in from Gradle properties. When the
     * build supplies neither a URL nor a key this stays unconfigured, and the
     * settings screen says exactly that rather than pretending to check.
     */
    val blocklistUpdater: BlocklistUpdater by lazy {
        BlocklistUpdater(this, BuildConfig.BLOCKLIST_URL, BuildConfig.BLOCKLIST_PUBLIC_KEY)
    }
}
