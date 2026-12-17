package app.sigma.data

import android.content.ContentValues
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

data class BookmarkEntry(
    val id: String,
    val url: String,
    val title: String,
    val createdAt: Long,
)

interface BookmarkRepository {

    suspend fun all(): List<BookmarkEntry>

    suspend fun isBookmarked(url: String): Boolean

    /** Adds the bookmark if absent, removes it otherwise. Returns true when added. */
    suspend fun toggle(url: String, title: String): Boolean

    suspend fun delete(id: String)

    suspend fun clear()
}

class SqliteBookmarkRepository(
    private val database: SigmaDatabase,
) : BookmarkRepository {

    override suspend fun all(): List<BookmarkEntry> = withContext(Dispatchers.IO) {
        database.readableDatabase.query(
            "bookmarks",
            arrayOf("id", "url", "title", "created_at"),
            null,
            null,
            null,
            null,
            "created_at DESC",
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        BookmarkEntry(
                            id = cursor.getString(0),
                            url = cursor.getString(1),
                            title = cursor.getString(2),
                            createdAt = cursor.getLong(3),
                        ),
                    )
                }
            }
        }
    }

    override suspend fun isBookmarked(url: String): Boolean = withContext(Dispatchers.IO) {
        database.readableDatabase.query(
            "bookmarks",
            arrayOf("id"),
            "url = ?",
            arrayOf(url),
            null,
            null,
            null,
            "1",
        ).use { it.moveToFirst() }
    }

    override suspend fun toggle(url: String, title: String): Boolean = withContext(Dispatchers.IO) {
        val db = database.writableDatabase
        val exists = db.query(
            "bookmarks",
            arrayOf("id"),
            "url = ?",
            arrayOf(url),
            null,
            null,
            null,
            "1",
        ).use { it.moveToFirst() }

        if (exists) {
            db.delete("bookmarks", "url = ?", arrayOf(url))
            false
        } else {
            val values = ContentValues().apply {
                put("id", UUID.randomUUID().toString())
                put("url", url)
                put("title", title)
                put("created_at", System.currentTimeMillis())
            }
            db.insertWithOnConflict("bookmarks", null, values, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
            true
        }
    }

    override suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        database.writableDatabase.delete("bookmarks", "id = ?", arrayOf(id))
        Unit
    }

    override suspend fun clear() = withContext(Dispatchers.IO) {
        database.writableDatabase.delete("bookmarks", null, null)
        Unit
    }
}
