package app.sigma.feature.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AboutInfoTest {

    @Test
    fun `every component names a license and a reason to be listed`() {
        assertTrue(AboutInfo.components.isNotEmpty())
        AboutInfo.components.forEach { component ->
            assertTrue(component.name.isNotBlank())
            // A resource, not a hardcoded Arabic sentence: the screen is translated.
            assertTrue(component.noteRes != 0)
            assertTrue(
                "unexpected license for ${component.name}: ${component.license}",
                component.license in AboutInfo.knownLicenses,
            )
        }
    }

    @Test
    fun `the app lists itself with the license the repository ships`() {
        assertEquals(AboutInfo.APP_LICENSE, AboutInfo.componentFor("Sigma Web")?.license)
        assertEquals("MPL 2.0", AboutInfo.APP_LICENSE)
        assertTrue(AboutInfo.LICENSE_URL.endsWith("/LICENSE"))
    }

    @Test
    fun `the engine is credited with the license it actually ships under`() {
        val gecko = AboutInfo.componentFor("GeckoView")
        assertEquals("MPL 2.0", gecko?.license)
    }

    @Test
    fun `only the bundled font carries a full license text`() {
        // The font is the one component whose license must travel inside the
        // APK; a component without text here must not pretend otherwise.
        val withText = AboutInfo.components.filter { it.licenseText != null }
        assertEquals(1, withText.size)
        assertEquals("SIL OFL 1.1", withText.single().license)
    }

    @Test
    fun `the shipped ofl text is the real license`() {
        val text = AboutInfo.componentFor("IBM Plex Sans Arabic")?.licenseText.orEmpty()
        assertTrue(text.contains("SIL OPEN FONT LICENSE Version 1.1"))
        assertTrue(text.contains("Copyright"))
        assertTrue(text.contains("Reserved Font Name"))
        assertTrue(text.length > 3000)
    }

    @Test
    fun `every component can be read from the dialog`() {
        // A row that shows a license but cannot open it is a dead end: each one
        // either carries its full text or points at where it is published.
        AboutInfo.components.forEach { component ->
            assertTrue(
                "${component.name} has neither a license text nor a link",
                component.licenseText != null || component.linkUrl != null,
            )
        }
        assertEquals(AboutInfo.LICENSE_URL, AboutInfo.componentFor("Sigma Web")?.linkUrl)
        AboutInfo.components.mapNotNull { it.linkUrl }.forEach { url ->
            assertTrue("not https: $url", url.startsWith("https://"))
        }
    }

    @Test
    fun `version label shows the version and the build number`() {
        assertEquals("0.30.0 (31)", AboutInfo.versionLabel("0.30.0", 31))
    }

    @Test
    fun `contact links point at the real repository over https`() {
        listOf(AboutInfo.SOURCE_URL, AboutInfo.ISSUES_URL, AboutInfo.SECURITY_URL).forEach { url ->
            assertTrue(url.startsWith("https://github.com/djassemb00/Sigma-Browser"))
        }
    }
}
