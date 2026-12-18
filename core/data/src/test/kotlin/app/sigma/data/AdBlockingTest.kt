package app.sigma.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdBlockingTest {

    @Test
    fun `the blocker is on for a fresh install`() {
        assertTrue(AdBlocking.DEFAULT_ENABLED)
        assertTrue(AdBlocking.fromStored(null))
    }

    @Test
    fun `a saved choice wins over the default`() {
        assertFalse(AdBlocking.fromStored(false))
        assertTrue(AdBlocking.fromStored(true))
    }

    @Test
    fun `an engine without a blocker never reports it as active`() {
        // The lite engine has no extension support; a "true" here would show a
        // switch that cannot do anything.
        assertFalse(AdBlocking.isActive(supported = false, stored = true))
        assertFalse(AdBlocking.isActive(supported = false, stored = false))
    }

    @Test
    fun `with a capable engine the user choice decides`() {
        assertTrue(AdBlocking.isActive(supported = true, stored = true))
        assertFalse(AdBlocking.isActive(supported = true, stored = false))
    }
}
