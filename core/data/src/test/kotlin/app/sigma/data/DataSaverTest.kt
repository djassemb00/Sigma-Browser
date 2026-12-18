package app.sigma.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DataSaverTest {

    @Test
    fun `data saver is off for a fresh install`() {
        assertEquals(false, DataSaver.DEFAULT_ENABLED)
        assertFalse(DataSaver.fromStored(null))
    }

    @Test
    fun `a stored preference wins over the default`() {
        assertTrue(DataSaver.fromStored(true))
        assertFalse(DataSaver.fromStored(false))
    }

    @Test
    fun `enabling data saver disables image loads`() {
        assertTrue(DataSaver.imagesEnabled(false))
        assertFalse(DataSaver.imagesEnabled(true))
    }

    @Test
    fun `enabling data saver disables favicon fetching`() {
        assertTrue(DataSaver.faviconsEnabled(false))
        assertFalse(DataSaver.faviconsEnabled(true))
    }
}
