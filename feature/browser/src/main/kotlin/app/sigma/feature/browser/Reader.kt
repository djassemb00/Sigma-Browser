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
 * Transport is a single newline-delimited string instead of JSON so the same
 * contract works for GeckoView (`evaluateJS`) and WebView
 * (`evaluateJavascript`), which encode results differently.
 */
object ReaderExtractor {

    /** Below this many paragraphs the extraction is considered a failure. */
    const val MIN_PARAGRAPHS = 2

    /** Hard cap: ~60 KB of text is far beyond any article a phone should hold. */
    const val MAX_CHARS = 60_000

    val SCRIPT: String = """
        (function () {
          try {
            var candidates = document.querySelectorAll('article, main, [role="main"], section, div');
            var best = document.body, bestLen = 0;
            for (var i = 0; i < candidates.length; i++) {
              var size = (candidates[i].innerText || '').length;
              if (size > bestLen) { bestLen = size; best = candidates[i]; }
            }
            var heading = document.querySelector('h1');
            var title = ((heading && heading.innerText) || document.title || '');
            var parts = [];
            var blocks = best.querySelectorAll('p, h2, h3, li, blockquote');
            for (var j = 0; j < blocks.length; j++) {
              var tag = blocks[j].tagName.toLowerCase();
              var line = (blocks[j].innerText || '').replace(/\s+/g, ' ').trim();
              if (!line) continue;
              if (line.length < 40 && tag !== 'h2' && tag !== 'h3') continue;
              if (parts.length && parts[parts.length - 1] === line) continue;
              parts.push(line);
              if (parts.length >= 300) break;
            }
            if (parts.length < 2) return '';
            var out = title.replace(/\s+/g, ' ').trim() + '\n\n' + parts.join('\n\n');
            return out.length > 60000 ? out.substring(0, 60000) : out;
          } catch (e) {
            return '';
          }
        })();
    """.trimIndent()

    /** Returns null when the page is not an article (or the script failed). */
    fun parse(raw: String?): ReaderArticle? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null

        val chunks = text
            .take(MAX_CHARS)
            .split("\n\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        // title + at least MIN_PARAGRAPHS of prose
        if (chunks.size < MIN_PARAGRAPHS + 1) return null

        return ReaderArticle(
            title = chunks.first(),
            paragraphs = chunks.drop(1),
        )
    }
}
