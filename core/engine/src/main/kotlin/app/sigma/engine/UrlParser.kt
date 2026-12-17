package app.sigma.engine

import java.net.IDN
import java.net.URLEncoder

/**
 * Decides whether omnibox input is a URL or a search query, and normalises it.
 *
 * Pure Kotlin on purpose: fully unit-testable without Android, and shared by
 * the address bar, quick links and intent handling.
 */
object UrlParser {

    const val DEFAULT_SEARCH_TEMPLATE = "https://duckduckgo.com/?q="

    private val SCHEME = Regex("^[a-zA-Z][a-zA-Z0-9+.\\-]*:")

    /** Schemes that are valid without "//" (about:blank, data:, mailto:, ...). */
    private val OPAQUE_SCHEMES = setOf(
        "about", "data", "file", "blob", "javascript", "mailto", "tel", "intent", "view-source",
    )

    private val HOST = Regex(
        "^[a-zA-Z0-9](?:[a-zA-Z0-9\\-]{0,61}[a-zA-Z0-9])?" +
            "(?:\\.[a-zA-Z0-9](?:[a-zA-Z0-9\\-]{0,61}[a-zA-Z0-9])?)+" +
            "(?::\\d{1,5})?$",
    )

    private val IPV4 = Regex("^\\d{1,3}(?:\\.\\d{1,3}){3}(?::\\d{1,5})?(?:[/?#].*)?$")

    /**
     * True for "nothing is displayed yet": empty input and the placeholder page
     * Gecko attaches to a fresh session. The home screen shows in that state.
     */
    fun isBlankPage(url: String?): Boolean {
        val trimmed = url?.trim().orEmpty()
        return trimmed.isEmpty() || trimmed.equals("about:blank", ignoreCase = true)
    }

    /** Returns a loadable URL, or null for blank input. */
    fun normalize(
        input: String,
        searchTemplate: String = DEFAULT_SEARCH_TEMPLATE,
    ): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null

        // Already has a scheme: http, https, about, file, data, ...
        if (hasScheme(trimmed)) return trimmed

        // Protocol-relative input.
        if (trimmed.startsWith("//")) return "https:$trimmed"

        if (IPV4.matches(trimmed) || isLocalhost(trimmed)) {
            return "http://$trimmed"
        }

        asDomainUrl(trimmed)?.let { return it }

        return searchTemplate + URLEncoder.encode(trimmed, "UTF-8")
    }

    /**
     * "localhost:8080" and "example.com:8443" must not be mistaken for schemes,
     * so a bare "scheme:" only counts for known opaque schemes or with "//".
     */
    private fun hasScheme(input: String): Boolean {
        val match = SCHEME.find(input) ?: return false
        val scheme = match.value.dropLast(1).lowercase()
        val rest = input.substring(match.value.length)
        return scheme in OPAQUE_SCHEMES || rest.startsWith("//")
    }

    private fun isLocalhost(input: String): Boolean {
        val host = input.substringBefore('/').substringBefore('?').substringBefore('#')
        return host == "localhost" || host.startsWith("localhost:")
    }

    /**
     * Accepts ASCII domains and internationalised ones ("مثال.إختبار") by
     * converting the host to punycode. Returns null for anything that is not a
     * plausible domain, so the caller can fall back to search.
     */
    private fun asDomainUrl(input: String): String? {
        if (input.any { it.isWhitespace() }) return null

        val hostEnd = input.indexOfFirst { it == '/' || it == '?' || it == '#' }
            .let { if (it == -1) input.length else it }
        val hostAndPort = input.substring(0, hostEnd)
        if (!hostAndPort.contains('.')) return null

        val (host, port) = splitPort(hostAndPort)
        val asciiHost = runCatching { IDN.toASCII(host) }.getOrNull() ?: return null
        if (!HOST.matches(asciiHost + port)) return null

        return "https://$asciiHost$port" + input.substring(hostEnd)
    }

    private fun splitPort(hostAndPort: String): Pair<String, String> {
        val colon = hostAndPort.lastIndexOf(':')
        if (colon <= 0) return hostAndPort to ""
        val port = hostAndPort.substring(colon)
        return if (port.drop(1).all(Char::isDigit)) {
            hostAndPort.substring(0, colon) to port
        } else {
            hostAndPort to ""
        }
    }
}
