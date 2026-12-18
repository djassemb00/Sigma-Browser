package app.sigma.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression suite for the omnibox contract.
 *
 * These cases are the ones a browser breaks in public: Arabic domains, ports,
 * protocol-relative URLs, and inputs that must never be turned into a fake
 * HTTPS request. Assertions stay on the observable shape of the result so a
 * future rewrite can change internals without deleting the guarantees.
 */
class UrlParserRegressionTest {

    @Test
    fun `arabic domain becomes a resolvable https url`() {
        val result = UrlParser.normalize("مثال.إختبار")
        assertNotNull(result)
        assertTrue(result!!.startsWith("https://xn--"))
    }

    @Test
    fun `arabic path is preserved after the punycode host`() {
        val result = UrlParser.normalize("موقع.شبكة/صفحة")
        assertNotNull(result)
        assertTrue(result!!.startsWith("https://xn--"))
        assertTrue(result.endsWith("/صفحة"))
    }

    @Test
    fun `protocol relative input is upgraded to https`() {
        assertEquals("https://cdn.example.com/x.js", UrlParser.normalize("//cdn.example.com/x.js"))
    }

    @Test
    fun `explicit scheme is never rewritten`() {
        assertEquals("HTTPS://EXAMPLE.COM", UrlParser.normalize("HTTPS://EXAMPLE.COM"))
        assertEquals("javascript:alert(1)", UrlParser.normalize("javascript:alert(1)"))
        assertEquals("tel:+213000000000", UrlParser.normalize("tel:+213000000000"))
    }

    @Test
    fun `numeric host with a non numeric port falls back to search`() {
        val result = UrlParser.normalize("example.com:notaport")
        assertNotNull(result)
        assertTrue(result!!.startsWith(UrlParser.DEFAULT_SEARCH_TEMPLATE))
    }

    @Test
    fun `local network addresses with a path and port stay on http`() {
        assertEquals("http://192.168.1.1/admin", UrlParser.normalize("192.168.1.1/admin"))
        assertEquals("http://10.0.0.7:8080", UrlParser.normalize("10.0.0.7:8080"))
    }

    @Test
    fun `caller supplied search template wins`() {
        val template = "https://search.example/?q="
        val result = UrlParser.normalize("متصفح سريع", template)
        assertNotNull(result)
        assertTrue(result!!.startsWith(template))
    }

    @Test
    fun `normalising twice changes nothing`() {
        val once = UrlParser.normalize("example.com/a?b=c")!!
        assertEquals(once, UrlParser.normalize(once))
    }

    @Test
    fun `absurdly long input does not throw`() {
        val long = "a".repeat(4096)
        assertNotNull(UrlParser.normalize(long))
    }

    @Test
    fun `padded blank page still counts as blank`() {
        assertTrue(UrlParser.isBlankPage("  about:blank  "))
        assertNull(UrlParser.normalize(" \n\t "))
    }
}
