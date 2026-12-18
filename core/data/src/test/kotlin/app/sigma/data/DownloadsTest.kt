package app.sigma.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadsTest {

    @Test
    fun `platform status codes map to a small closed set`() {
        // The literals are DownloadManager.STATUS_* — pinned here so a change in
        // our mapping breaks a test instead of a user download.
        assertEquals(DownloadStatus.PENDING, Downloads.statusFor(1, 0))
        assertEquals(DownloadStatus.RUNNING, Downloads.statusFor(2, 0))
        assertEquals(DownloadStatus.PAUSED, Downloads.statusFor(4, 0))
        assertEquals(DownloadStatus.SUCCESSFUL, Downloads.statusFor(8, 0))
        assertEquals(DownloadStatus.FAILED, Downloads.statusFor(16, 1006))
    }

    @Test
    fun `unknown status codes are treated as pending not as failure`() {
        assertEquals(DownloadStatus.PENDING, Downloads.statusFor(0, 0))
        assertEquals(DownloadStatus.PENDING, Downloads.statusFor(64, 0))
    }

    @Test
    fun `only pending and running entries are active`() {
        assertTrue(entry(DownloadStatus.PENDING).isActive)
        assertTrue(entry(DownloadStatus.RUNNING).isActive)
        assertFalse(entry(DownloadStatus.PAUSED).isActive)
        assertFalse(entry(DownloadStatus.SUCCESSFUL).isActive)
        assertFalse(entry(DownloadStatus.FAILED).isActive)
    }

    @Test
    fun `fraction is clamped and refuses to divide by an unknown size`() {
        assertEquals(0f, Downloads.fraction(500, 0), 0f)
        assertEquals(0f, Downloads.fraction(0, 1000), 0f)
        assertEquals(0.5f, Downloads.fraction(500, 1000), 0.0001f)
        assertEquals(1f, Downloads.fraction(2000, 1000), 0f)
        assertEquals(0f, Downloads.fraction(-5, 1000), 0f)
    }

    @Test
    fun `sizes use binary units with one decimal below ten`() {
        assertEquals("0 B", Downloads.formatSize(0))
        assertEquals("1023 B", Downloads.formatSize(1023))
        assertEquals("1.0 KB", Downloads.formatSize(1024))
        assertEquals("1.5 KB", Downloads.formatSize(1536))
        assertEquals("10 KB", Downloads.formatSize(10 * 1024))
        assertEquals("1.4 MB", Downloads.formatSize((1.44 * 1024 * 1024).toLong()))
        assertEquals("89 MB", Downloads.formatSize((89.3 * 1024 * 1024).toLong()))
    }

    @Test
    fun `an unknown size is an em dash never a fake zero`() {
        assertEquals("—", Downloads.formatSize(-1))
        val (done, total) = Downloads.formatProgress(2048, 0)
        assertEquals("2.0 KB", done)
        assertEquals("—", total)
    }

    @Test
    fun `progress pair reports done and total once the size is known`() {
        val (done, total) = Downloads.formatProgress(1024, 4096)
        assertEquals("1.0 KB", done)
        assertEquals("4.0 KB", total)
    }
}

private fun entry(status: DownloadStatus, bytes: Long = 0L, total: Long = 0L) = DownloadEntry(
    id = 1L,
    fileName = "file",
    mimeType = null,
    bytesDownloaded = bytes,
    totalBytes = total,
    status = status,
)
