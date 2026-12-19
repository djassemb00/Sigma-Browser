package app.sigma.data

import android.content.ContentValues
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A tab restored on the next cold start. Private tabs are never stored. */
data class SavedTab(
    val url: String,
    val title: String,
    val position: Int,
    /**
     * Engine-serialized session state (history, scroll, form data). Null when
     * the engine cannot produce one, or when the row predates this column.
     */
    val sessionState: String? = null,
)

/**
 * Which tabs may carry a session state.
 *
 * Whether the URL still has to be loaded is decided by the engine itself: it
 * applies the state while the session is closed and falls back to the URL when
 * that fails. Keeping a second copy of that rule here is how the two drift apart.
 */
object TabRestore {

    fun stateFor(isPrivate: Boolean, sessionState: String?): String? =
        if (isPrivate) null else sessionState?.takeIf { it.isNotBlank() }
}

interface TabSessionRepository {

    suspend fun save(tabs: List<SavedTab>)

    suspend fun load(): List<SavedTab>

    suspend fun clear()
}

class SqliteTabSessionRepository(
    private val database: SigmaDatabase,
) : TabSessionRepository {

    override suspend fun save(tabs: List<SavedTab>) = withContext(Dispatchers.IO) {
        val db = database.writableDatabase
        db.beginTransaction()
        try {
            db.delete("saved_tabs", null, null)
            tabs.forEach { tab ->
                val values = ContentValues().apply {
                    put("position", tab.position)
                    put("url", tab.url)
                    put("title", tab.title)
                    put("session_state", tab.sessionState.orEmpty())
                    put("saved_at", System.currentTimeMillis())
                }
                db.insert("saved_tabs", null, values)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    override suspend fun load(): List<SavedTab> = withContext(Dispatchers.IO) {
        database.readableDatabase.query(
            "saved_tabs",
            arrayOf("url", "title", "position", "session_state"),
            null,
            null,
            null,
            null,
            "position ASC",
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        SavedTab(
                            url = cursor.getString(0),
                            title = cursor.getString(1),
                            position = cursor.getInt(2),
                            sessionState = cursor.getString(3)?.takeIf { it.isNotBlank() },
                        ),
                    )
                }
            }
        }
    }

    override suspend fun clear() = withContext(Dispatchers.IO) {
        database.writableDatabase.delete("saved_tabs", null, null)
        Unit
    }
}
