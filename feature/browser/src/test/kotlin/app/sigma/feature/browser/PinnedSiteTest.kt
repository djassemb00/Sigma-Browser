package app.sigma.feature.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinnedSiteTest {

    @Test
    fun `host drops scheme www and path`() {
        assertEquals("github.com", PinnedSite.hostOf("https://www.github.com/sigma/browser?tab=1"))
        assertEquals("example.org", PinnedSite.hostOf("http://example.org"))
    }

    @Test
    fun `short label prefers the host over a long title`() {
        assertEquals("github.com", PinnedSite.shortLabelFor("https://www.github.com/djassemb00/Sigma-Browser"))
        assertTrue(PinnedSite.shortLabelFor("https://a.very.long.subdomain.example.com/x").length <= 16)
    }

    @Test
    fun `long label uses the trimmed title`() {
        assertEquals("GitHub", PinnedSite.longLabelFor("  GitHub  ", "https://github.com"))
    }

    @Test
    fun `long label falls back to the host`() {
        assertEquals("example.org", PinnedSite.longLabelFor("", "https://www.example.org/a/b"))
        assertEquals("example.org", PinnedSite.longLabelFor(null, "https://example.org"))
    }

    @Test
    fun `shortcut id is stable per url and differs between sites`() {
        val a = PinnedSite.shortcutId("https://example.org")
        assertEquals(a, PinnedSite.shortcutId("https://example.org"))
        assertNotEquals(a, PinnedSite.shortcutId("https://example.com"))
    }

    @Test
    fun `only real pages can be pinned`() {
        assertTrue(PinnedSite.canPin("https://example.org"))
        assertTrue(PinnedSite.canPin("http://example.org"))
        assertFalse(PinnedSite.canPin("about:blank"))
        assertFalse(PinnedSite.canPin(""))
        assertFalse(PinnedSite.canPin(null))
    }
}
