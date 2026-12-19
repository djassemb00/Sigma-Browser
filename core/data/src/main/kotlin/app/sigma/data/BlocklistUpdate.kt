package app.sigma.data

/**
 * A blocklist release, as the server describes it.
 *
 * The list itself is a plain text file (one host or `||host^` pattern per line)
 * and the manifest is the small document that says which version it is and what
 * its hash should be. Nothing here is trusted until the signature over the
 * manifest bytes verifies — see `BlocklistUpdater`.
 */
data class BlocklistManifest(
    val version: Int,
    val listSha256: String,
    val listBytes: Int,
)

/**
 * The rules of a self-updating blocklist, kept free of Android and of network
 * code so every decision can be tested on the JVM.
 *
 * Design constraints, chosen before any code:
 *  - **Signed or nothing.** A blocklist that arrives unsigned is a remote
 *    control for what the browser blocks. Only a signature made with the
 *    project's offline key is accepted, and the key is compiled into the APK.
 *  - **HTTPS only.** No plain HTTP, no redirects: a redirect is how a signed
 *    first hop turns into an unsigned second one.
 *  - **Bounded.** A manifest over 64 KiB or a list over 4 MiB is rejected before
 *    it is read into memory, so a hostile server cannot exhaust the phone.
 *  - **Monotonic.** A list older than the installed one is ignored, so a replay
 *    of an old signed release cannot roll protection back.
 */
object BlocklistUpdate {

    const val MAX_MANIFEST_BYTES = 64 * 1024
    const val MAX_LIST_BYTES = 4 * 1024 * 1024
    const val MAX_SIGNATURE_BYTES = 1024

    /** One attempt per day is enough for a list that changes weekly at most. */
    const val MIN_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L

    /**
     * Ceiling on rules handed to the blocker. A list is matched on every request
     * of every page, on phones with 2 GB of RAM: 50k hosts is already a lot of
     * memory for a matcher, and the seed list is under a hundred entries.
     */
    const val MAX_HOST_RULES = 50_000

    /** `https://host/path` with a host, no credentials, no spaces. */
    fun isHttps(url: String): Boolean {
        val trimmed = url.trim()
        if (!trimmed.startsWith("https://")) return false
        val rest = trimmed.removePrefix("https://")
        if (rest.isEmpty()) return false
        if (rest.any { it.isWhitespace() }) return false
        if (rest.contains('@')) return false
        val host = rest.substringBefore('/').substringBefore('?')
        if (host.isEmpty()) return false
        return host.contains('.') || host == "localhost"
    }

    /** Lower-case hex SHA-256, or null when the string is not one. */
    fun normalizeSha256(value: String): String? {
        val trimmed = value.trim().lowercase()
        if (trimmed.length != 64) return null
        if (!trimmed.all { it in '0'..'9' || it in 'a'..'f' }) return null
        return trimmed
    }

    fun checksumMatches(expected: String, actual: String): Boolean {
        val left = normalizeSha256(expected) ?: return false
        val right = normalizeSha256(actual) ?: return false
        // Constant-time comparison: the hashes are public, but a timing side
        // channel here would be free to remove.
        var difference = 0
        for (index in 0 until 64) {
            difference = difference or (left[index].code xor right[index].code)
        }
        return difference == 0
    }

    /** A manifest is worth downloading only if it is new and well formed. */
    fun isAcceptable(remote: BlocklistManifest, installedVersion: Int?): Boolean {
        if (remote.version < 1) return false
        if (remote.version <= (installedVersion ?: 0)) return false
        if (normalizeSha256(remote.listSha256) == null) return false
        if (remote.listBytes !in 1..MAX_LIST_BYTES) return false
        return true
    }

    /** True when the declared size matches what arrived, and fits the cap. */
    fun listSizeIsValid(manifest: BlocklistManifest, actualBytes: Int): Boolean =
        actualBytes in 1..MAX_LIST_BYTES && actualBytes == manifest.listBytes

    /**
     * Turns a downloaded list into host rules the blocker can match.
     *
     * Accepts one host per line and the EasyList `||host^` form, rejects
     * everything else. The list is signed, but signing says who wrote it, not
     * that it is well formed — and a rule like `../` is nonsense to a matcher.
     */
    fun parseHosts(text: String, maxRules: Int = MAX_HOST_RULES): List<String> {
        val rules = LinkedHashSet<String>()
        for (line in text.lineSequence()) {
            if (rules.size >= maxRules) break
            val host = normalizeHost(line) ?: continue
            rules.add(host)
        }
        return rules.toList()
    }

    /** `ads.example`, `||ads.example^`, `  ADS.Example  ` → `ads.example`; else null. */
    private fun normalizeHost(raw: String): String? {
        var line = raw.trim()
        if (line.isEmpty() || line.startsWith("#") || line.startsWith("!")) return null
        if (line.startsWith("||")) {
            line = line.removePrefix("||")
            if (line.endsWith("^")) line = line.dropLast(1)
        }
        if (line.length > 253) return null
        val value = line.lowercase()
        if (value.length < 3) return null
        if (value.indexOf('.') <= 0 || value.endsWith('.')) return null
        if (!value.all { it in 'a'..'z' || it in '0'..'9' || it == '.' || it == '-' }) return null
        // Per label, not per string: "bad-.example" starts with a letter and ends
        // with one, yet its middle label is invalid — a rule the matcher cannot
        // reason about is a rule that silently never fires.
        val labels = value.split('.')
        if (labels.any { it.isEmpty() || it.length > 63 }) return null
        if (labels.any { it.startsWith('-') || it.endsWith('-') }) return null
        return value
    }

    /**
     * Whether an automatic attempt is due. A clock that moved backwards counts
     * as "due", because the alternative is waiting for a date that may be years
     * away on a device whose clock was wrong once.
     */
    fun shouldCheck(lastCheckedAtMillis: Long?, nowMillis: Long): Boolean {
        if (lastCheckedAtMillis == null || lastCheckedAtMillis <= 0L) return true
        if (nowMillis < lastCheckedAtMillis) return true
        return nowMillis - lastCheckedAtMillis >= MIN_CHECK_INTERVAL_MS
    }
}
