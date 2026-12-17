package app.sigma.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlParserTest {

    @Test
    fun `blank input returns null`() {
        assertNull(UrlParser.normalize(""))
        assertNull(UrlParser.normalize("   "))
    }

    @Test
    fun `blank page detection`() {
        assertTrue(UrlParser.isBlankPage(null))
        assertTrue(UrlParser.isBlankPage(""))
        assertTrue(UrlParser.isBlankPage("   "))
        assertTrue(UrlParser.isBlankPage("about:blank"))
        assertTrue(UrlParser.isBlankPage("ABOUT:BLANK"))
        assertFalse(UrlParser.isBlankPage("https://example.com"))
        assertFalse(UrlParser.isBlankPage("about:config"))
    }

    @Test
    fun `scheme is preserved`() {
        assertEquals("https://example.com/a?b=c", UrlParser.normalize("https://example.com/a?b=c"))
        assertEquals("http://example.com", UrlParser.normalize("http://example.com"))
        assertEquals("about:blank", UrlParser.normalize("about:blank"))
        assertEquals("file:///sdcard/test.html", UrlParser.normalize("file:///sdcard/test.html"))
        assertEquals("data:text/plain,hi", UrlParser.normalize("data:text/plain,hi"))
        assertEquals("mailto:a@b.c", UrlParser.normalize("mailto:a@b.c"))
    }

    @Test
    fun `bare domain gets https`() {
        assertEquals("https://example.com", UrlParser.normalize("example.com"))
        assertEquals("https://sub.example.co.uk/path", UrlParser.normalize("sub.example.co.uk/path"))
        assertEquals("https://sigma.app", UrlParser.normalize("  sigma.app  "))
        assertTrue(UrlParser.normalize("sigma.app/?q=1")!!.startsWith("https://"))
    }

    @Test
    fun `ip and localhost use http`() {
        assertEquals("http://192.168.1.1", UrlParser.normalize("192.168.1.1"))
        assertEquals("http://localhost:8080", UrlParser.normalize("localhost:8080"))
        assertEquals("https://example.com:8443", UrlParser.normalize("example.com:8443"))
    }

    @Test
    fun `plain words become a search`() {
        val result = UrlParser.normalize("متصفح عربي")!!
        assertTrue(result.startsWith(UrlParser.DEFAULT_SEARCH_TEMPLATE))
        assertTrue(result.endsWith("%D9%85%D8%AA%D8%B5%D9%81%D8%AD+%D8%B9%D8%B1%D8%A8%D9%8A"))
    }

    @Test
    fun `custom search template is honoured`() {
        val result = UrlParser.normalize("kotlin", "https://www.bing.com/search?q=")!!
        assertTrue(result.startsWith("https://www.bing.com/search?q=kotlin"))
    }

    @Test
    fun `internationalised domain is not treated as a search`() {
        val result = UrlParser.normalize("مثال.إختبار")!!
        assertTrue(result.startsWith("https://"))
        assertTrue(result.contains("xn--"))
    }
}
