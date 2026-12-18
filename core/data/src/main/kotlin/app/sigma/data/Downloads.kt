package app.sigma.data

/** Where a download stands, independent of how the platform encodes it. */
enum class DownloadStatus { PENDING, RUNNING, PAUSED, SUCCESSFUL, FAILED }

data class DownloadEntry(
    val id: Long,
    val fileName: String,
    val mimeType: String?,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val status: DownloadStatus,
) {
    val isActive: Boolean
        get() = status == DownloadStatus.PENDING || status == DownloadStatus.RUNNING
}

/**
 * Pure helpers for the downloads screen.
 *
 * No Android types here on purpose: the screen must be testable on the JVM, and
 * the mapping from `DownloadManager` codes is exactly the part that silently
 * breaks when a platform constant is misread.
 */
object Downloads {

    // Mirrors DownloadManager.STATUS_* and the reason codes we care about.
    const val STATUS_PENDING = 1
    const val STATUS_RUNNING = 2
    const val STATUS_PAUSED = 4
    const val STATUS_SUCCESSFUL = 8
    const val STATUS_FAILED = 16

    fun statusFor(statusCode: Int, reasonCode: Int): DownloadStatus = when (statusCode) {
        STATUS_SUCCESSFUL -> DownloadStatus.SUCCESSFUL
        // A failure always carries a reason; a bare FAILED with no reason is
        // still a failure, so status wins over reason.
        STATUS_FAILED -> DownloadStatus.FAILED
        STATUS_PAUSED -> DownloadStatus.PAUSED
        STATUS_RUNNING -> DownloadStatus.RUNNING
        else -> DownloadStatus.PENDING
    }

    /** 0f..1f, or 0f when the server never told us the size. */
    fun fraction(bytesDownloaded: Long, totalBytes: Long): Float {
        if (totalBytes <= 0L || bytesDownloaded <= 0L) return 0f
        return (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
    }

    /**
     * Binary units with Western digits, matching what the system Downloads UI
     * shows. Unknown sizes are an em dash, never "0 B" — that would claim we
     * know something we do not.
     */
    fun formatSize(bytes: Long): String {
        if (bytes < 0L) return "—"
        if (bytes < 1024L) return "$bytes B"
        val units = listOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble() / 1024.0
        var index = 0
        while (value >= 1024.0 && index < units.lastIndex) {
            value /= 1024.0
            index++
        }
        val rounded = if (value >= 10.0 || index == units.lastIndex) {
            String.format(java.util.Locale.US, "%.0f", value)
        } else {
            String.format(java.util.Locale.US, "%.1f", value)
        }
        return "$rounded ${units[index]}"
    }

    /** "1.2 MB من 3.4 MB" style pair; total may be unknown. */
    fun formatProgress(bytesDownloaded: Long, totalBytes: Long): Pair<String, String> =
        formatSize(bytesDownloaded.coerceAtLeast(0L)) to
            if (totalBytes > 0L) formatSize(totalBytes) else formatSize(-1L)
}
