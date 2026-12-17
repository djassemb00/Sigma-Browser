package app.sigma.feature.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserUiStateTest {

    @Test
    fun `host drops scheme path query and fragment`() {
        assertEquals(
            "example.com",
            BrowserTabUi(id = "1", url = "https://example.com/path?q=1#frag").host,
        )
        assertEquals(
            "example.com",
            BrowserTabUi(id = "2", url = "http://example.com").host,
        )
        assertEquals("", BrowserTabUi(id = "3").host)
    }

    @Test
    fun `displayTitle falls back to the url`() {
        assertEquals("العنوان", BrowserTabUi(id = "1", title = "العنوان", url = "https://x").displayTitle)
        assertEquals("https://x", BrowserTabUi(id = "2", url = "https://x").displayTitle)
        assertEquals("", BrowserTabUi(id = "3").displayTitle)
    }

    @Test
    fun `hasActiveContent needs a non blank url in the active tab`() {
        val blank = BrowserUiState(tabs = listOf(BrowserTabUi(id = "1")), activeTabId = "1")
        val loaded = BrowserUiState(
            tabs = listOf(BrowserTabUi(id = "2", url = "https://example.com")),
            activeTabId = "2",
        )
        val noActive = BrowserUiState(tabs = listOf(BrowserTabUi(id = "3", url = "https://a")))

        assertFalse(blank.hasActiveContent)
        assertTrue(loaded.hasActiveContent)
        assertFalse(noActive.hasActiveContent)
    }
}
