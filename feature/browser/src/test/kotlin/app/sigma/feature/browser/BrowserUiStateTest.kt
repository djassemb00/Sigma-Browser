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
    fun `hasActiveContent needs a page and a hidden home screen`() {
        val blank = BrowserUiState(
            tabs = listOf(BrowserTabUi(id = "1")),
            activeTabId = "1",
            isHomeVisible = false,
        )
        val loaded = BrowserUiState(
            tabs = listOf(BrowserTabUi(id = "2", url = "https://example.com")),
            activeTabId = "2",
            isHomeVisible = false,
        )
        val noActive = BrowserUiState(
            tabs = listOf(BrowserTabUi(id = "3", url = "https://a")),
            isHomeVisible = false,
        )

        assertFalse(blank.hasActiveContent)
        assertTrue(loaded.hasActiveContent)
        assertFalse(noActive.hasActiveContent)
    }

    /**
     * Regression: the GeckoView used to be composed over the home screen on
     * cold start, so the redesign never appeared.
     */
    @Test
    fun `home hides the viewport even when the active tab has a url`() {
        val state = BrowserUiState(
            tabs = listOf(BrowserTabUi(id = "1", url = "https://example.com")),
            activeTabId = "1",
        )

        assertTrue(state.isHomeVisible)
        assertFalse(state.hasActiveContent)
    }

    @Test
    fun `about blank is not content`() {
        val state = BrowserUiState(
            tabs = listOf(BrowserTabUi(id = "1", url = "about:blank")),
            activeTabId = "1",
            isHomeVisible = false,
        )

        assertFalse(state.hasActiveContent)
    }
}
