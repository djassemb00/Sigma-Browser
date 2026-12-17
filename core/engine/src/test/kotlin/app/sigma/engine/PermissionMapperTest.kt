package app.sigma.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionMapperTest {

    @Test
    fun `known gecko permissions are mapped`() {
        assertEquals(SitePermission.LOCATION, PermissionMapper.toSitePermission("geolocation"))
        assertEquals(
            SitePermission.NOTIFICATIONS,
            PermissionMapper.toSitePermission("desktop-notification"),
        )
    }

    @Test
    fun `unknown permissions are not prompted`() {
        assertNull(PermissionMapper.toSitePermission(null))
        assertNull(PermissionMapper.toSitePermission("camera"))
        assertNull(PermissionMapper.toSitePermission(""))
    }

    @Test
    fun `autoplay permissions are recognised`() {
        assertTrue(PermissionMapper.isAutoplay("autoplay-media"))
        assertTrue(PermissionMapper.isAutoplay("autoplay-inaudible"))
        assertFalse(PermissionMapper.isAutoplay("geolocation"))
        assertFalse(PermissionMapper.isAutoplay(null))
    }
}
