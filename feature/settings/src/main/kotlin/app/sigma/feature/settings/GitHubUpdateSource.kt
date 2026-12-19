package app.sigma.feature.settings

import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * The only network call the app makes that is not a web page the user asked
 * for: one GET to `api.github.com` when the user presses "check for updates".
 *
 * Rules this file keeps, because the privacy screen promises them:
 *  - It runs only from that button. Nothing schedules it, nothing repeats it.
 *  - No identifier of any kind is sent: no account, no device id, no install
 *    id. The headers are the API's own contract plus a User-Agent naming the
 *    app version, which GitHub requires.
 *  - No cookie jar, no redirect to anywhere but GitHub, no logging of the body.
 *  - Failures are silent: the caller reports "could not check" and nothing else.
 */
internal object GitHubUpdateSource {

    /** Parsed subset of GitHub's release object that the check needs. */
    data class LatestRelease(
        val tagName: String,
        val htmlUrl: String,
        /** Asset file name → direct download URL, for `https://` entries only. */
        val assets: Map<String, String>,
    )

    /** Blocking: call from `Dispatchers.IO`. Returns null instead of throwing. */
    fun fetchLatest(userAgent: String, timeoutMs: Int = 8000): LatestRelease? {
        val connection = try {
            URL(UpdateCheck.RELEASES_LATEST_API).openConnection() as HttpURLConnection
        } catch (e: IOException) {
            return null
        }
        return try {
            connection.requestMethod = "GET"
            connection.connectTimeout = timeoutMs
            connection.readTimeout = timeoutMs
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", userAgent)
            connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            parse(body)
        } catch (e: IOException) {
            null
        } finally {
            connection.disconnect()
        }
    }

    /** Visible for the shape of the JSON it accepts; returns null on any surprise. */
    internal fun parse(body: String): LatestRelease? = try {
        val json = JSONObject(body)
        val tag = json.optString("tag_name").trim()
        if (tag.isEmpty()) {
            null
        } else {
            val html = json.optString("html_url")
                .takeIf { it.startsWith("https://github.com/") }
                ?: UpdateCheck.RELEASES_LATEST_PAGE
            LatestRelease(tagName = tag, htmlUrl = html, assets = assets(json))
        }
    } catch (e: JSONException) {
        null
    }

    private fun assets(json: JSONObject): Map<String, String> {
        val array = json.optJSONArray("assets") ?: return emptyMap()
        val result = LinkedHashMap<String, String>()
        for (index in 0 until array.length()) {
            val asset = array.optJSONObject(index) ?: continue
            val name = asset.optString("name").trim()
            val url = asset.optString("browser_download_url").trim()
            if (name.isNotEmpty() && url.startsWith("https://")) {
                result[name] = url
            }
        }
        return result
    }
}
