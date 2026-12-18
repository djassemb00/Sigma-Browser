package app.sigma.data

/**
 * Turns a crash into a short, shareable report that cannot leak browsing data.
 *
 * A browser's stack trace is unusually revealing: exception messages routinely
 * contain the URL that failed ("Failed to load https://bank.example/login").
 * Nothing here is ever uploaded — the report is offered to the user, who may
 * copy it — but it must still be safe by construction. URLs, e-mail addresses
 * and long opaque tokens are replaced with placeholders before the text leaves
 * the process, and the whole report is capped so a runaway stack cannot write a
 * megabyte to disk.
 */
object CrashReport {

    /** Hard cap on what can be stored or shown. */
    const val MAX_REPORT_CHARS = 4000

    /** Enough to identify the code path, short enough to read on a phone. */
    const val MAX_FRAMES = 12

    private val URL = Regex("""(?:https?|file|data|ftp)://\S+""", RegexOption.IGNORE_CASE)
    private val EMAIL = Regex("""[\w.+-]+@[\w-]+\.[\w.-]+""")
    private val LONG_TOKEN = Regex("""\b[A-Za-z0-9_-]{40,}\b""")

    /**
     * Removes anything that could tell a third party what the user was doing.
     * Kept deliberately aggressive: over-redacting a crash report costs nothing,
     * under-redacting leaks a domain.
     */
    fun sanitize(text: String): String = text
        .replace(URL, "[link]")
        .replace(EMAIL, "[email]")
        .replace(LONG_TOKEN, "[token]")
        .replace(Regex("""\s+"""), " ")
        .trim()
        .take(MAX_REPORT_CHARS)

    /** The text shown to the user and copied to the clipboard. */
    fun format(throwable: Throwable, atMillis: Long): String = buildString {
        appendLine("Sigma Browser — crash report")
        appendLine("time: $atMillis")
        appendLine("type: ${throwable::class.java.name}")
        appendLine("message: ${sanitize(throwable.message ?: "-")}")
        appendLine("thread: ${Thread.currentThread().name}")
        appendLine("--- stack ---")
        throwable.stackTrace.take(MAX_FRAMES).forEach { frame ->
            appendLine("at $frame")
        }
        throwable.cause?.takeIf { it !== throwable }?.let { cause ->
            appendLine("--- caused by ---")
            appendLine("type: ${cause::class.java.name}")
            appendLine("message: ${sanitize(cause.message ?: "-")}")
        }
    }.take(MAX_REPORT_CHARS)

    /** A one-line summary, used when the full report would not fit. */
    fun summary(report: String): String = report
        .lineSequence()
        .firstOrNull { it.startsWith("type: ") }
        ?.removePrefix("type: ")
        ?.substringAfterLast('.')
        ?.take(80)
        ?: "unknown"
}
