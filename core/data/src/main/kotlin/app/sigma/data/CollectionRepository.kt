package app.sigma.data

import android.content.ContentValues
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

data class Collection(
    val id: String,
    val name: String,
    val itemCount: Int,
    val createdAt: Long,
)

data class CollectionItem(
    val id: String,
    val collectionId: String,
    val url: String,
    val title: String,
    val addedAt: Long,
)

/** Named sets of pages, kept locally like bookmarks but grouped by intent. */
interface CollectionRepository {

    suspend fun collections(): List<Collection>

    suspend fun create(name: String): String

    suspend fun delete(id: String)

    suspend fun items(collectionId: String): List<CollectionItem>

    /** Returns false when the URL is already part of the collection. */
    suspend fun addItem(collectionId: String, url: String, title: String): Boolean

    suspend fun removeItem(id: String)
}

/** Pure helpers so the rules are unit-testable without an Android device. */
object CollectionNames {

    const val MAX_LENGTH = 60

    /** Collapses whitespace, trims, and truncates. Returns null when empty. */
    fun normalize(raw: String): String? {
        val collapsed = raw.trim().replace(Regex("\\s+"), " ")
        if (collapsed.isEmpty()) return null
        return collapsed.take(MAX_LENGTH)
    }
}

class SqliteCollectionRepository(
    private val database: SigmaDatabase,
) : CollectionRepository {

    override suspend fun collections(): List<Collection> = withContext(Dispatchers.IO) {
        database.readableDatabase.rawQuery(
            """
            SELECT c.id, c.name, c.created_at, COUNT(i.id) AS item_count
            FROM collections c
            LEFT JOIN collection_items i ON i.collection_id = c.id
            GROUP BY c.id
            ORDER BY c.created_at DESC
            """.trimIndent(),
            null,
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        Collection(
                            id = cursor.getString(0),
                            name = cursor.getString(1),
                            createdAt = cursor.getLong(2),
                            itemCount = cursor.getInt(3),
                        ),
                    )
                }
            }
        }
    }

    override suspend fun create(name: String): String = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val values = ContentValues().apply {
            put("id", id)
            put("name", CollectionNames.normalize(name) ?: name)
            put("created_at", System.currentTimeMillis())
        }
        database.writableDatabase.insertWithOnConflict(
            "collections",
            null,
            values,
            android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
        )
        id
    }

    override suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        val db = database.writableDatabase
        db.delete("collection_items", "collection_id = ?", arrayOf(id))
        db.delete("collections", "id = ?", arrayOf(id))
        Unit
    }

    override suspend fun items(collectionId: String): List<CollectionItem> =
        withContext(Dispatchers.IO) {
            database.readableDatabase.query(
                "collection_items",
                arrayOf("id", "collection_id", "url", "title", "added_at"),
                "collection_id = ?",
                arrayOf(collectionId),
                null,
                null,
                "added_at DESC",
            ).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        add(
                            CollectionItem(
                                id = cursor.getString(0),
                                collectionId = cursor.getString(1),
                                url = cursor.getString(2),
                                title = cursor.getString(3),
                                addedAt = cursor.getLong(4),
                            ),
                        )
                    }
                }
            }
        }

    override suspend fun addItem(
        collectionId: String,
        url: String,
        title: String,
    ): Boolean = withContext(Dispatchers.IO) {
        val db = database.writableDatabase
        val exists = db.query(
            "collection_items",
            arrayOf("id"),
            "collection_id = ? AND url = ?",
            arrayOf(collectionId, url),
            null,
            null,
            null,
            "1",
        ).use { it.moveToFirst() }

        if (exists) {
            false
        } else {
            val values = ContentValues().apply {
                put("id", UUID.randomUUID().toString())
                put("collection_id", collectionId)
                put("url", url)
                put("title", title)
                put("added_at", System.currentTimeMillis())
            }
            db.insertWithOnConflict(
                "collection_items",
                null,
                values,
                android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
            )
            true
        }
    }

    override suspend fun removeItem(id: String) = withContext(Dispatchers.IO) {
        database.writableDatabase.delete("collection_items", "id = ?", arrayOf(id))
        Unit
    }
}
