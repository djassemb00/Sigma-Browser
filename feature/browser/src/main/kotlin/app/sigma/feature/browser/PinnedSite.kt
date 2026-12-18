package app.sigma.feature.browser

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.net.Uri

/**
 * Adds the current site to the launcher as a pinned shortcut.
 *
 * The shortcut carries a plain VIEW intent with our own package set, so tapping
 * it lands in MainActivity through the same filter that already opens links
 * from other apps: no second activity, no second entry point to maintain.
 *
 * The label helpers take plain strings (no `Uri`, no resources) so they can be
 * unit-tested on the JVM; everything that needs the platform lives in [add].
 */
object PinnedSite {

    /** Host for the icon label: no scheme, no `www.`, no path. */
    fun hostOf(url: String): String {
        val withoutScheme = url.substringAfter("://", url)
        return withoutScheme
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
            .removePrefix("www.")
    }

    /**
     * Short label under the icon. Launchers show a handful of characters, so the
     * host wins over the page title: "github.com" stays readable where
     * "GitHub · Build software…" would be cut to nothing useful.
     */
    fun shortLabelFor(url: String): String {
        val host = hostOf(url)
        return (if (host.isEmpty()) url else host).take(MAX_SHORT_LABEL)
    }

    /** Long label in the launcher's tooltip: the title, else the host, else the URL. */
    fun longLabelFor(title: String?, url: String): String {
        val clean = title?.trim().orEmpty()
        if (clean.isNotEmpty()) return clean.take(MAX_LONG_LABEL)
        return shortLabelFor(url).ifEmpty { url.take(MAX_LONG_LABEL) }
    }

    /**
     * Stable per URL, so asking twice updates the same shortcut instead of
     * stacking duplicates on the home screen.
     */
    fun shortcutId(url: String): String = "site-" + Integer.toHexString(url.hashCode())

    /** True for URLs a launcher can actually open: a page, not about:blank. */
    fun canPin(url: String?): Boolean =
        !url.isNullOrBlank() && (url.startsWith("http://") || url.startsWith("https://"))

    /**
     * Returns false when the launcher has no pin support, so the caller can say
     * so instead of claiming an icon appeared.
     */
    fun add(context: Context, url: String, title: String?): Boolean {
        val manager = context.getSystemService(ShortcutManager::class.java) ?: return false
        if (!manager.isRequestPinShortcutSupported) return false
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .setPackage(context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        // A launcher that rejects the request must surface as "false", not as a
        // crash on the UI thread, so the build and the request share one guard.
        return runCatching {
            val shortcut = ShortcutInfo.Builder(context, shortcutId(url))
                .setShortLabel(shortLabelFor(url))
                .setLongLabel(longLabelFor(title, url))
                .setIcon(Icon.createWithResource(context, context.applicationInfo.icon))
                .setIntent(intent)
                .build()
            manager.requestPinShortcut(shortcut, null)
        }.getOrDefault(false)
    }

    private const val MAX_SHORT_LABEL = 16
    private const val MAX_LONG_LABEL = 64
}
