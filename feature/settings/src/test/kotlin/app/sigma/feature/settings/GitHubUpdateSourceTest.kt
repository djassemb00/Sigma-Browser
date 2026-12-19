package app.sigma.feature.settings

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The JSON half of the update check.
 *
 * This is the only part of the feature that talks to a server, so it is tested
 * against the shape GitHub actually returns rather than a shape invented here:
 * the payload below is a trimmed copy of a real response from
 * `releases/latest`, keeping every field the app reads.
 */
class GitHubUpdateSourceTest {

    private val realShape = """
        {
          "tag_name": "v0.36.0",
          "html_url": "https://github.com/djassemb00/Sigma-Browser/releases/tag/v0.36.0",
          "assets": [
            {
              "name": "sigma-gecko-arm64-v8a.apk",
              "browser_download_url": "https://github.com/djassemb00/Sigma-Browser/releases/download/v0.36.0/sigma-gecko-arm64-v8a.apk"
            },
            {
              "name": "sigma-lite.apk",
              "browser_download_url": "https://github.com/djassemb00/Sigma-Browser/releases/download/v0.36.0/sigma-lite.apk"
            }
          ]
        }
    """.trimIndent()

    @Test
    fun `the payload github actually returns is read`() {
        val release = GitHubUpdateSource.parse(realShape)
        requireNotNull(release)
        assertEquals("v0.36.0", release.tagName)
        assertTrue(release.htmlUrl.endsWith("/releases/tag/v0.36.0"))
        assertEquals(
            setOf("sigma-gecko-arm64-v8a.apk", "sigma-lite.apk"),
            release.assets.keys,
        )
        assertTrue(release.assets.getValue("sigma-lite.apk").startsWith("https://github.com/"))
    }

    @Test
    fun `an insecure asset url is dropped, not offered to the user`() {
        val release = GitHubUpdateSource.parse(
            """
            {"tag_name":"v1.0.0","html_url":"https://github.com/x/y/releases/tag/v1.0.0",
             "assets":[{"name":"sigma-lite.apk","browser_download_url":"http://example.test/lite.apk"}]}
            """.trimIndent(),
        )
        requireNotNull(release)
        assertTrue(release.assets.isEmpty())
    }

    @Test
    fun `a release with no assets still reports its tag`() {
        val release = GitHubUpdateSource.parse(
            """{"tag_name":"v1.0.0","html_url":"https://github.com/x/y/releases/tag/v1.0.0"}""",
        )
        requireNotNull(release)
        assertEquals("v1.0.0", release.tagName)
        assertTrue(release.assets.isEmpty())
    }

    @Test
    fun `a blank tag is a failed parse, not an empty version`() {
        assertNull(GitHubUpdateSource.parse("""{"tag_name":"  ","html_url":"https://github.com/x/y"}"""))
        assertNull(GitHubUpdateSource.parse("""{"html_url":"https://github.com/x/y"}"""))
    }

    @Test
    fun `html that is not json, or json that is not a release, fails quietly`() {
        assertNull(GitHubUpdateSource.parse("<html>rate limited</html>"))
        assertNull(GitHubUpdateSource.parse(""))
        assertNull(GitHubUpdateSource.parse("[]"))
    }

    @Test
    fun `a foreign html_url falls back to the releases page`() {
        val release = GitHubUpdateSource.parse(
            """{"tag_name":"v1.0.0","html_url":"https://evil.example/tag"}""",
        )
        requireNotNull(release)
        assertEquals(UpdateCheck.RELEASES_LATEST_PAGE, release.htmlUrl)
    }

    @Test
    fun `the parsed release drives the decision end to end`() {
        // Parse exactly what GitHub sends, then let the pure logic decide: this
        // is the seam where a wrong field name would otherwise only show up on
        // a user's phone.
        val release = requireNotNull(GitHubUpdateSource.parse(realShape))
        val status = UpdateCheck.evaluate(
            current = "0.35.0",
            latestTag = release.tagName,
            assetUrls = release.assets,
            isLite = true,
            deviceAbis = listOf("arm64-v8a"),
            releasePageUrl = release.htmlUrl,
        )
        val available = status as UpdateStatus.Available
        assertEquals("0.36.0", available.latest)
        assertEquals(
            "https://github.com/djassemb00/Sigma-Browser/releases/download/v0.36.0/sigma-lite.apk",
            available.apkUrl,
        )
    }

    @Test
    fun `an unknown extra field does not break the parse`() {
        val json = JSONObject(realShape).put("draft", false).put("prerelease", false).toString()
        requireNotNull(GitHubUpdateSource.parse(json))
    }
}
