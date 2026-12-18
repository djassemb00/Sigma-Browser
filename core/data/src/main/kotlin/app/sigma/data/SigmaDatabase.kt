package app.sigma.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Local, private storage for browsing data. Nothing here is ever uploaded.
 *
 * Raw SQLite is intentional for this milestone: it keeps the build free of
 * annotation processors. Everything goes through the repository interfaces in
 * this package, so migrating to Room later is an internal change.
 */
class SigmaDatabase(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION,
) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE history (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                url TEXT NOT NULL,
                title TEXT NOT NULL,
                visited_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX idx_history_visited ON history(visited_at DESC)")

        db.execSQL(
            """
            CREATE TABLE bookmarks (
                id TEXT PRIMARY KEY,
                url TEXT NOT NULL UNIQUE,
                title TEXT NOT NULL,
                created_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX idx_bookmarks_created ON bookmarks(created_at DESC)")

        createSavedTabs(db)
        createCollections(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Migrations are additive; browsing data is never dropped here.
        if (oldVersion < 2) {
            createSavedTabs(db)
        }
        if (oldVersion < 3) {
            createCollections(db)
        }
        if (oldVersion < 4) {
            // Additive: old rows keep working with an empty state.
            db.execSQL("ALTER TABLE saved_tabs ADD COLUMN session_state TEXT NOT NULL DEFAULT ''")
        }
    }

    private fun createSavedTabs(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE saved_tabs (
                position INTEGER NOT NULL,
                url TEXT NOT NULL,
                title TEXT NOT NULL,
                saved_at INTEGER NOT NULL,
                session_state TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent(),
        )
    }

    private fun createCollections(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE collections (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                created_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE collection_items (
                id TEXT PRIMARY KEY,
                collection_id TEXT NOT NULL,
                url TEXT NOT NULL,
                title TEXT NOT NULL,
                added_at INTEGER NOT NULL,
                UNIQUE(collection_id, url)
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE INDEX idx_collection_items ON collection_items(collection_id, added_at DESC)",
        )
    }

    companion object {
        const val DATABASE_NAME = "sigma.db"
        const val DATABASE_VERSION = 4
    }
}
