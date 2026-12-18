package app.sigma.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivateTabLockTest {

    @Test
    fun `the lock is off for a fresh install`() {
        assertFalse(PrivateTabLock.DEFAULT_ENABLED)
        assertFalse(PrivateTabLock.fromStored(null))
    }

    @Test
    fun `a saved choice wins over the default`() {
        assertTrue(PrivateTabLock.fromStored(true))
        assertFalse(PrivateTabLock.fromStored(false))
    }

    @Test
    fun `a private tab stays locked until the session is unlocked`() {
        assertTrue(
            PrivateTabLock.shouldLock(
                lockEnabled = true,
                isPrivateTab = true,
                unlockedThisSession = false,
            ),
        )
        assertFalse(
            PrivateTabLock.shouldLock(
                lockEnabled = true,
                isPrivateTab = true,
                unlockedThisSession = true,
            ),
        )
    }

    @Test
    fun `normal tabs and a disabled setting never lock`() {
        assertFalse(
            PrivateTabLock.shouldLock(
                lockEnabled = true,
                isPrivateTab = false,
                unlockedThisSession = false,
            ),
        )
        assertFalse(
            PrivateTabLock.shouldLock(
                lockEnabled = false,
                isPrivateTab = true,
                unlockedThisSession = false,
            ),
        )
    }

    @Test
    fun `without a device screen lock the setting cannot be enforced`() {
        assertFalse(PrivateTabLock.canEnforce(deviceSecure = false))
        assertTrue(PrivateTabLock.canEnforce(deviceSecure = true))
    }
}
