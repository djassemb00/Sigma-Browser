package app.sigma.feature.browser

/**
 * One article, stripped of everything that is not the article.
 *
 * Paragraphs arrive as plain text on purpose: reader mode must never render
 * page HTML in the app process, so anything the site put in the markup is left
 * behind with the ads and the navigation.
 */
data class ReaderArticle(
    val title: String,
    val paragraphs: List<String>,
) {
    val wordCount: Int
        get() = paragraphs.sumOf { paragraph ->
            paragraph.count { it == ' ' } + 1
        }
}

/**
 * Extracts readable text from the current page.
 *
 * The script is deliberately conservative: it picks the largest text container,
 * keeps real paragraphs and sub-headings, drops anything shorter than a line of
 * prose, copies nothing from links, and gives up (returns an empty string)
 * rather than showing a page of menu labels as if it were an article.
 *
 * Transport is plain text instead of JSON: a title line followed by
 * blank-line separated paragraphs. GeckoView's native extractor and the WebView
 * script both produce it, so this parser is engine-agnostic.
 */
object ReaderExtractor {

    /** Below this many paragraphs the extraction is considered a failure. */
    const val MIN_PARAGRAPHS = 2

    /** Hard cap: ~60 KB of text is far beyond any article a phone should hold. */
    const val MAX_CHARS = 60_000


    /** Returns null when the page is not an article (or extraction failed). */
    fun parse(raw: String?): ReaderArticle? {
        val text = raw?.replace("\r\n", "\n")?.trim().orEmpty()
        if (text.isEmpty()) return null

        val chunks = splitParagraphs(text.take(MAX_CHARS))
        // title + at least MIN_PARAGRAPHS of prose
        if (chunks.size < MIN_PARAGRAPHS + 1) return null

        return ReaderArticle(
            title = chunks.first(),
            paragraphs = chunks.drop(1),
        )
    }

    /**
     * GeckoView returns blank-line separated prose; the WebView script uses the
     * same shape, but a page that produced single newlines still has to work.
     */
    private fun splitParagraphs(text: String): List<String> {
        val byBlankLine = text.split("\n\n")
            .map(::clean)
            .filter { it.isNotEmpty() }
        if (byBlankLine.size >= MIN_PARAGRAPHS + 1) return byBlankLine

        return text.split("\n")
            .map(::clean)
            .filter { it.isNotEmpty() }
    }

    /** Markdown emphasis and headings are noise once the text is already split. */
    private fun clean(line: String): String = line
        .replace("**", "")
        .replace(Regex("^#{1,6}\\s*"), "")
        .trim()
}
