package app.sigma.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveLayoutTest {

    @Test
    fun `phones keep the bottom bar`() {
        assertFalse(AdaptiveLayout.isWide(360))
        assertFalse(AdaptiveLayout.isWide(599))
    }

    @Test
    fun `the breakpoint itself is wide`() {
        assertTrue(AdaptiveLayout.isWide(600))
        assertTrue(AdaptiveLayout.isWide(1024))
    }

    @Test
    fun `reading width is capped but never enlarged`() {
        assertEquals(360, AdaptiveLayout.readingWidthLimit(360))
        assertEquals(720, AdaptiveLayout.readingWidthLimit(1024))
        assertEquals(600, AdaptiveLayout.readingWidthLimit(600))
    }

    @Test
    fun `content width is capped for wide windows`() {
        assertEquals(360, AdaptiveLayout.contentWidthLimit(360))
        assertEquals(620, AdaptiveLayout.contentWidthLimit(1280))
    }
}
