package app.sigma.data

import android.app.DownloadManager
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The in-app view of downloads.
 *
 * Files are still written by the system `DownloadManager` — that is what keeps
 * downloads alive when the app is killed and what makes them appear in the
 * standard Downloads folder. What we keep is only the list of ids we enqueued,
 * so the app can show its own screen instead of throwing the user into the
 * system UI.
 */
interface DownloadRepository {

    /** Newest first. Ids the system no longer knows are dropped. */
    suspend fun entries(): List<DownloadEntry>

    /** Called right after the engine enqueues a request. */
    suspend fun remember(id: Long)

    /** Stops a pending/running download and deletes the partial file. */
    suspend fun cancel(id: Long)

    /** Removes the record (and the file) from the system download store. */
    suspend fun remove(id: Long)
}

class AndroidDownloadRepository(context: Context) : DownloadRepository {

    private val appContext = context.applicationContext

    private val downloadManager: DownloadManager by lazy {
        appContext.getSystemService(DownloadManager::class.java)
    }

    private val prefs by lazy {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    override suspend fun entries(): List<DownloadEntry> = withContext(Dispatchers.IO) {
        val ids = storedIds()
        if (ids.isEmpty()) return@withContext emptyList()
        val manager = downloadManager ?: return@withContext emptyList()

        val query = DownloadManager.Query().setFilterById(*ids.toLongArray())
        val result = runCatching {
            manager.query(query).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        add(
                            DownloadEntry(
                                id = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_ID)),
                                fileName = cursor.getString(
                                    cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE),
                                ).orEmpty().ifBlank { DEFAULT_NAME },
                                mimeType = cursor.getString(
                                    cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_MEDIA_TYPE),
                                ),
                                bytesDownloaded = cursor.getLong(
                                    cursor.getColumnIndexOrThrow(
                                        DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR,
                                    ),
                                ),
                                totalBytes = cursor.getLong(
                                    cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES),
                                ),
                                status = Downloads.statusFor(
                                    statusCode = cursor.getInt(
                                        cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS),
                                    ),
                                    reasonCode = cursor.getInt(
                                        cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON),
                                    ),
                                ),
                            ),
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())

        // The user may clear downloads in the system UI; forget what vanished.
        val present = result.map { it.id }.toSet()
        val stale = ids.filterNot { it in present }
        if (stale.isNotEmpty()) writeIds(ids.filter { it in present })
        result.sortedByDescending { it.id }
    }

    override suspend fun remember(id: Long) = withContext(Dispatchers.IO) {
        if (id <= 0L) return@withContext
        val ids = storedIds().filterNot { it == id } + id
        writeIds(ids.takeLast(MAX_TRACKED))
    }

    override suspend fun cancel(id: Long) = withContext(Dispatchers.IO) {
        runCatching { downloadManager?.remove(id) }
        writeIds(storedIds().filterNot { it == id })
    }

    override suspend fun remove(id: Long) = cancel(id)

    private fun storedIds(): List<Long> = prefs.getString(KEY_IDS, null)
        ?.split(',')
        ?.mapNotNull { it.trim().toLongOrNull() }
        .orEmpty()

    private fun writeIds(ids: List<Long>) {
        prefs.edit().putString(KEY_IDS, ids.joinToString(",")).apply()
    }

    private companion object {
        const val PREFS_NAME = "sigma_downloads"
        const val KEY_IDS = "ids"
        const val MAX_TRACKED = 200
        const val DEFAULT_NAME = "download"
    }
}
