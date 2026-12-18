package app.sigma.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TabRestoreTest {

    @Test
    fun `private tabs never carry a session state to disk`() {
        assertNull(TabRestore.stateFor(isPrivate = true, sessionState = "{\"history\":[]}"))
    }

    @Test
    fun `normal tabs keep a non-empty state and drop blanks`() {
        assertEquals("{\"history\":[]}", TabRestore.stateFor(isPrivate = false, sessionState = "{\"history\":[]}"))
        assertNull(TabRestore.stateFor(isPrivate = false, sessionState = ""))
        assertNull(TabRestore.stateFor(isPrivate = false, sessionState = null))
    }

    @Test
    fun `a restored tab must not load its url again`() {
        assertFalse(TabRestore.shouldLoadUrl(restored = true))
    }

    @Test
    fun `a failed restore still loads the url`() {
        assertTrue(TabRestore.shouldLoadUrl(restored = false))
    }

    @Test
    fun `saved tabs default to no state so old rows stay valid`() {
        val legacy = SavedTab(url = "https://example.com", title = "Example", position = 0)
        assertNull(legacy.sessionState)
    }
}
