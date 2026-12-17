package app.sigma.data

import android.content.ContentValues
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class HistoryEntry(
    val id: Long,
    val url: String,
    val title: String,
    val visitedAt: Long,
)

interface HistoryRepository {

    suspend fun record(url: String, title: String)

    suspend fun recent(limit: Int = DEFAULT_LIMIT): List<HistoryEntry>

    suspend fun search(query: String, limit: Int = DEFAULT_LIMIT): List<HistoryEntry>

    suspend fun delete(id: Long)

    suspend fun clear()

    companion object {
        const val DEFAULT_LIMIT = 500
    }
}

class SqliteHistoryRepository(
    private val database: SigmaDatabase,
) : HistoryRepository {

    override suspend fun record(url: String, title: String) = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put("url", url)
            put("title", title)
            put("visited_at", System.currentTimeMillis())
        }
        database.writableDatabase.insert("history", null, values)

        // Keep the database bounded: browsers accumulate history fast.
        database.writableDatabase.execSQL(
            "DELETE FROM history WHERE id NOT IN " +
                "(SELECT id FROM history ORDER BY visited_at DESC LIMIT ${HistoryRepository.DEFAULT_LIMIT})",
        )
    }

    override suspend fun recent(limit: Int): List<HistoryEntry> = query(
        selection = null,
        selectionArgs = null,
        limit = limit,
    )

    override suspend fun search(query: String, limit: Int): List<HistoryEntry> {
        val like = "%${query.trim()}%"
        return query(
            selection = "url LIKE ? OR title LIKE ?",
            selectionArgs = arrayOf(like, like),
            limit = limit,
        )
    }

    private suspend fun query(
        selection: String?,
        selectionArgs: Array<String>?,
        limit: Int,
    ): List<HistoryEntry> = withContext(Dispatchers.IO) {
        database.readableDatabase.query(
            "history",
            arrayOf("id", "url", "title", "visited_at"),
            selection,
            selectionArgs,
            null,
            null,
            "visited_at DESC",
            limit.toString(),
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        HistoryEntry(
                            id = cursor.getLong(0),
                            url = cursor.getString(1),
                            title = cursor.getString(2),
                            visitedAt = cursor.getLong(3),
                        ),
                    )
                }
            }
        }
    }

    override suspend fun delete(id: Long) = withContext(Dispatchers.IO) {
        database.writableDatabase.delete("history", "id = ?", arrayOf(id.toString()))
        Unit
    }

    override suspend fun clear() = withContext(Dispatchers.IO) {
        database.writableDatabase.delete("history", null, null)
        Unit
    }
}
