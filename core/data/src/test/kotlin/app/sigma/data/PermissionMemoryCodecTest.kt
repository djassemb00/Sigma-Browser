package app.sigma.data

import app.sigma.engine.SitePermission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionMemoryCodecTest {

    @Test
    fun `keys are case and space insensitive`() {
        assertEquals("example.com|location", PermissionMemoryCodec.key("  Example.COM ", SitePermission.LOCATION))
        assertEquals("example.com|notifications", PermissionMemoryCodec.key("example.com", SitePermission.NOTIFICATIONS))
    }

    @Test
    fun `encoding round trips allow and deny`() {
        val decisions = mapOf(
            "example.com|location" to true,
            "news.example|notifications" to false,
        )
        assertEquals(decisions, PermissionMemoryCodec.decode(PermissionMemoryCodec.encode(decisions)))
    }

    @Test
    fun `a deny is not the same as no decision`() {
        val decoded = PermissionMemoryCodec.decode("a.com|location=0")
        assertEquals(false, decoded["a.com|location"])
        assertNull(decoded["a.com|notifications"])
    }

    @Test
    fun `damaged lines are dropped instead of crashing the browser`() {
        val decoded = PermissionMemoryCodec.decode("good.com|location=1\n\nnonsense\nbad|too|many=1\nx.com|location=maybe")
        assertEquals(mapOf("good.com|location" to true), decoded)
    }

    @Test
    fun `an empty store is an empty map`() {
        assertTrue(PermissionMemoryCodec.decode(null).isEmpty())
        assertTrue(PermissionMemoryCodec.decode("").isEmpty())
    }

    @Test
    fun `trimming keeps the newest decisions`() {
        val decisions = (1..5).associate { "site$it.com|location" to true }
        val trimmed = PermissionMemoryCodec.trim(decisions, limit = 3)
        assertEquals(3, trimmed.size)
        assertTrue(trimmed.containsKey("site3.com|location"))
        assertTrue(trimmed.containsKey("site5.com|location"))
    }
}
