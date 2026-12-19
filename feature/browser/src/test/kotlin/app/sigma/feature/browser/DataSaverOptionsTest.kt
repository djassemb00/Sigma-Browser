package app.sigma.feature.browser

import app.sigma.engine.DataSaverOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The master switch is the only thing that decides whether the data saver is
 * on. Sub-options left enabled while it is off must never resurrect blocking:
 * a page that stopped loading images because of a leftover flag is the kind of
 * bug that looks like a broken browser.
 */
class DataSaverOptionsTest {

    @Test
    fun `master switch off overrides every sub-option`() {
        val options = DataSaverOptions.of(enabled = false, blockMedia = true, blockScripts = true)
        assertEquals(DataSaverOptions.OFF, options)
        assertFalse(options.images)
        assertFalse(options.media)
        assertFalse(options.scripts)
    }

    @Test
    fun `master switch on alone blocks images only`() {
        val options = DataSaverOptions.of(enabled = true, blockMedia = false, blockScripts = false)
        assertTrue(options.images)
        assertFalse(options.media)
        assertFalse(options.scripts)
    }

    @Test
    fun `media and scripts are independent layers`() {
        val mediaOnly = DataSaverOptions.of(enabled = true, blockMedia = true, blockScripts = false)
        assertTrue(mediaOnly.media)
        assertFalse(mediaOnly.scripts)

        val scriptsOnly = DataSaverOptions.of(enabled = true, blockMedia = false, blockScripts = true)
        assertFalse(scriptsOnly.media)
        assertTrue(scriptsOnly.scripts)
    }

    @Test
    fun `everything on keeps all three`() {
        val options = DataSaverOptions.of(enabled = true, blockMedia = true, blockScripts = true)
        assertEquals(DataSaverOptions(images = true, media = true, scripts = true), options)
    }

    @Test
    fun `off is the same object the engines start with`() {
        assertEquals(DataSaverOptions.OFF, DataSaverOptions.of(false, false, false))
        assertFalse(DataSaverOptions.OFF.images)
    }
}
