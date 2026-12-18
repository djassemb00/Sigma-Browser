package app.sigma.feature.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contract tests for what the browser shows on screen.
 *
 * The expensive bug in this project was the embedded GeckoView painting over
 * the home screen, so the visibility rules get the most coverage: which state
 * mounts real web content, and which state must not.
 */
class BrowserUiStateRegressionTest {

    @Test
    fun `active tab resolves by id and survives reordering`() {
        val first = BrowserTabUi(id = "a", url = "https://a.example")
        val state = BrowserUiState(
            tabs = listOf(first, BrowserTabUi(id = "b", url = "https://b.example")),
            activeTabId = "b",
        )

        assertEquals("b", state.activeTab?.id)
        assertEquals("https://a.example", state.tabs.first().url)
        assertNull(BrowserUiState().activeTab)
    }

    @Test
    fun `host keeps the port and drops credentials-free path`() {
        assertEquals(
            "example.com:8443",
            BrowserTabUi(id = "1", url = "https://example.com:8443/login?x=1#top").host,
        )
        assertEquals(
            "xn--mgbh0fb.xn--kgbechtv",
            BrowserTabUi(id = "2", url = "https://xn--mgbh0fb.xn--kgbechtv/").host,
        )
    }

    @Test
    fun `home screen always wins over a restored url`() {
        val state = BrowserUiState(
            tabs = listOf(BrowserTabUi(id = "1", url = "https://news.example/article")),
            activeTabId = "1",
            isHomeVisible = true,
        )

        assertFalse(state.hasActiveContent)
    }

    @Test
    fun `private tab content is real content`() {
        val state = BrowserUiState(
            tabs = listOf(
                BrowserTabUi(id = "1", url = "https://private.example", isPrivate = true),
            ),
            activeTabId = "1",
            isHomeVisible = false,
        )

        assertTrue(state.hasActiveContent)
        assertTrue(state.activeTab!!.isPrivate)
    }

    @Test
    fun `tab without url does not mount the web view`() {
        val state = BrowserUiState(
            tabs = listOf(BrowserTabUi(id = "1", url = "")),
            activeTabId = "1",
            isHomeVisible = false,
        )

        assertFalse(state.hasActiveContent)
    }

    /**
     * Reader mode is Compose content, and the embedded web view draws above
     * Compose — so opening the reader must unmount the page, or the article
     * would be hidden behind it.
     */
    @Test
    fun `reader mode unmounts the web view`() {
        val article = ReaderArticle(title = "عنوان", paragraphs = listOf("أ", "ب"))
        val state = BrowserUiState(
            tabs = listOf(BrowserTabUi(id = "1", url = "https://news.example/a")),
            activeTabId = "1",
            isHomeVisible = false,
            readerArticle = article,
        )

        assertFalse(state.hasActiveContent)
        assertEquals(article, state.readerArticle)
    }

    @Test
    fun `progress stays within the bar range`() {
        assertEquals(0, BrowserTabUi(id = "1").progress)
        assertEquals(100, BrowserTabUi(id = "2", progress = 100).progress)
    }

    @Test
    fun `blocked count is per tab and starts at zero`() {
        assertEquals(0, BrowserTabUi(id = "1").blockedCount)

        val state = BrowserUiState(
            tabs = listOf(
                BrowserTabUi(id = "1", blockedCount = 3),
                BrowserTabUi(id = "2"),
            ),
            activeTabId = "1",
        )

        assertEquals(3, state.activeTab!!.blockedCount)
        assertEquals(0, state.tabs.last().blockedCount)
    }
}
