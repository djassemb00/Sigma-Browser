package app.sigma.designsystem.theme

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Semaphore

/**
 * First-party favicons.
 *
 * Chrome-style favicons normally come from a third-party icon service, which
 * learns every domain you visit. Sigma asks the site itself for
 * `/favicon.ico` — the same request the page already implies — and keeps the
 * result in memory only. Nothing is uploaded, nothing is shared, and a site
 * that does not answer simply falls back to the coloured initial.
 */
object FaviconCache {

    private val icons = LruCache<String, ImageBitmap>(96)

    /** Hosts that failed, with the time they failed, so we retry rarely. */
    private val misses = mutableMapOf<String, Long>()
    private val missingTtlMs = 10 * 60 * 1000L

    /**
     * At most four icons in flight. The home screen plus the tab sheet can ask
     * for dozens of icons at once; opening a socket for each of them competes
     * with the page the user is actually waiting for.
     */
    private val gate = Semaphore(4)

    private const val TARGET_PX = 96
    private const val CONNECT_TIMEOUT_MS = 4000
    private const val READ_TIMEOUT_MS = 4000

    /**
     * Data saver turns this off: the icons are a network request per host, and
     * on a metered connection the coloured initial is good enough.
     */
    @Volatile
    var networkEnabled: Boolean = true

    fun cached(host: String): ImageBitmap? = icons.get(host)

    /** Returns null when the site has no usable icon (or is offline). */
    suspend fun load(host: String): ImageBitmap? {
        cached(host)?.let { return it }
        if (host.isBlank() || !networkEnabled) return null
        val missedAt = misses[host]
        if (missedAt != null && System.currentTimeMillis() - missedAt < missingTtlMs) return null

        val bitmap = withContext(Dispatchers.IO) {
            // Blocking is fine here: this already runs on the IO dispatcher.
            gate.acquire()
            try {
                download(host)
            } finally {
                gate.release()
            }
        }
        if (bitmap == null) {
            misses[host] = System.currentTimeMillis()
            return null
        }
        val image: ImageBitmap = bitmap
        icons.put(host, image)
        misses.remove(host)
        return image
    }

    private fun download(host: String): ImageBitmap? {
        val raw = runCatching { fetch("https://$host/favicon.ico") }.getOrNull()
            ?: runCatching { fetch("https://$host/apple-touch-icon.png") }.getOrNull()
            ?: return null
        return scaleDown(raw)?.asImageBitmap()
    }

    private fun fetch(url: String): ByteArray? {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty("Accept", "image/*")
        }
        return try {
            if (connection.responseCode !in 200..299) return null
            val bytes = connection.inputStream.use { it.readBytes() }
            // Anything above 256 KB is not a favicon.
            if (bytes.size <= 256 * 1024) bytes else null
        } finally {
            runCatching { connection.disconnect() }
        }
    }

    private fun scaleDown(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / sample > TARGET_PX * 2) sample *= 2

        val decoded = BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: return null

        val side = minOf(decoded.width, decoded.height)
        val square = Bitmap.createBitmap(
            decoded,
            (decoded.width - side) / 2,
            (decoded.height - side) / 2,
            side,
            side,
        )
        val scaled = Bitmap.createScaledBitmap(square, TARGET_PX, TARGET_PX, true)
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }
}
