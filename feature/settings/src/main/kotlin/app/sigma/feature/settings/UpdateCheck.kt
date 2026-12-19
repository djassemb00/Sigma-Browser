package app.sigma.feature.settings

/**
 * The outcome of asking GitHub Releases whether this device already has the
 * newest build.
 *
 * Deliberately free of Android types: the decision ("is `v0.36.0` newer than
 * `0.35.0-lite`, and which APK belongs to an arm64 phone") is what can be
 * wrong, so it lives in pure code with unit tests. The network call is a thin
 * layer on top ([GitHubUpdateSource]).
 */
sealed interface UpdateStatus {

    /** The running build is the newest published one. */
    data class UpToDate(val current: String) : UpdateStatus

    /**
     * A newer release exists.
     *
     * [apkUrl] is null when the release ships no APK for this build/ABI; the
     * screen then sends the user to [releasePageUrl] instead of guessing a
     * binary that would fail to install.
     */
    data class Available(
        val current: String,
        val latest: String,
        val apkUrl: String?,
        val releasePageUrl: String,
    ) : UpdateStatus

    /** Nothing could be concluded. The reason decides what the screen says. */
    data class Unknown(val reason: Reason) : UpdateStatus

    enum class Reason {
        /** No answer from GitHub: offline, rate-limited, or the request failed. */
        NETWORK,

        /** A version string that is not plain dotted numbers. */
        UNREADABLE_VERSION,
    }
}

/**
 * Version comparison and APK selection for the in-app update check.
 *
 * Versions are dotted numbers with an optional `v` prefix and an optional
 * suffix that is ignored: `0.35.0-lite` is the same version as `0.35.0`,
 * because the lite flavor appends `-lite` through Gradle's
 * `versionNameSuffix`. Anything that is not plain numbers returns null rather
 * than a guess — a wrong "you are up to date" is worse than "could not read".
 */
object UpdateCheck {

    /** The API that reports the newest non-draft, non-prerelease release. */
    const val RELEASES_LATEST_API =
        "https://api.github.com/repos/djassemb00/Sigma-Browser/releases/latest"

    /** Fallback the user opens when no per-ABI APK is identifiable. */
    const val RELEASES_LATEST_PAGE =
        "https://github.com/djassemb00/Sigma-Browser/releases/latest"

    const val LITE_ASSET = "sigma-lite.apk"
    private const val GECKO_PREFIX = "sigma-gecko-"
    private const val APK_SUFFIX = ".apk"

    /** `0.35.0`, `v0.35.0`, `0.35.0-lite` → `[0, 35, 0]`; anything else → null. */
    fun parseVersion(raw: String): List<Int>? {
        val core = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .trim()
        if (core.isEmpty()) return null
        val parts = core.split('.')
        if (parts.isEmpty() || parts.size > 4) return null
        return parts.map { part ->
            if (part.isEmpty() || part.length > 6 || !part.all { it in '0'..'9' }) return null
            part.toInt()
        }
    }

    /** -1, 0 or 1 when both sides parse; null when either does not. */
    fun compare(current: String, latest: String): Int? {
        val left = parseVersion(current) ?: return null
        val right = parseVersion(latest) ?: return null
        val size = maxOf(left.size, right.size)
        for (index in 0 until size) {
            val a = left.getOrElse(index) { 0 }
            val b = right.getOrElse(index) { 0 }
            if (a != b) return if (a < b) -1 else 1
        }
        return 0
    }

    /**
     * The APK file this build should offer, by exact name in [assets].
     *
     * Lite gets the lite APK only. Gecko takes the first file matching the
     * device's ABI order, and returns null when the release has none: an APK
     * for another CPU is not an update, it is a failed install.
     */
    fun downloadAsset(
        isLite: Boolean,
        deviceAbis: List<String>,
        assets: Collection<String>,
    ): String? {
        if (isLite) return assets.firstOrNull { it == LITE_ASSET }
        deviceAbis.forEach { abi ->
            val candidate = "$GECKO_PREFIX$abi$APK_SUFFIX"
            if (assets.any { it == candidate }) return candidate
        }
        return null
    }

    /**
     * The whole decision: current build, newest tag, and the release's assets
     * (`name` to `browser_download_url`).
     */
    fun evaluate(
        current: String,
        latestTag: String,
        assetUrls: Map<String, String>,
        isLite: Boolean,
        deviceAbis: List<String>,
        releasePageUrl: String = RELEASES_LATEST_PAGE,
    ): UpdateStatus {
        val order = compare(current, latestTag)
            ?: return UpdateStatus.Unknown(UpdateStatus.Reason.UNREADABLE_VERSION)
        if (order >= 0) return UpdateStatus.UpToDate(current)

        val asset = downloadAsset(isLite, deviceAbis, assetUrls.keys)
        return UpdateStatus.Available(
            current = current,
            latest = latestTag.trim().removePrefix("v").removePrefix("V"),
            apkUrl = asset?.let { assetUrls[it] },
            releasePageUrl = releasePageUrl,
        )
    }
}
