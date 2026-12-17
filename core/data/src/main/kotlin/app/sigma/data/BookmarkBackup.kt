package app.sigma.data

/**
 * Netscape bookmark files: the one format every desktop browser still imports
 * and exports. No JSON dependency, no vendor lock-in, and the user can read the
 * file themselves.
 */
object BookmarkBackup {

    fun toHtml(bookmarks: List<BookmarkEntry>): String = buildString {
        appendLine("<!DOCTYPE NETSCAPE-Bookmark-file-1>")
        appendLine("<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">")
        appendLine("<TITLE>Bookmarks</TITLE>")
        appendLine("<H1>Bookmarks</H1>")
        appendLine("<DL><p>")
        bookmarks.forEach { bookmark ->
            append("    <DT><A HREF=\"")
            append(escape(bookmark.url))
            append("\" ADD_DATE=\"")
            append(bookmark.createdAt / 1000)
            append("\">")
            append(escape(bookmark.title.ifBlank { bookmark.url }))
            appendLine("</A>")
        }
        appendLine("</DL><p>")
    }

    /** Returns URL/title pairs for every http(s) link found in the file. */
    fun parse(html: String): List<Pair<String, String>> = LINK.findAll(html)
        .mapNotNull { match ->
            val url = unescape(match.groupValues[1]).trim()
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                null
            } else {
                url to unescape(match.groupValues[2]).trim()
            }
        }
        .distinctBy { it.first }
        .toList()

    private fun escape(value: String): String = value
        .replace("&", "&amp;")
        .replace("\"", "&quot;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")

    private fun unescape(value: String): String = value
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")

    private val LINK = Regex(
        """<A\s[^>]*HREF\s*=\s*"([^"]*)"[^>]*>(.*?)</A>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
}
