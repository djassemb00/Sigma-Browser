package app.sigma.engine

/**
 * Maps Gecko permission strings to product-level permissions.
 *
 * Gecko's content-permission values are stable API strings; keeping the mapping
 * in pure Kotlin makes it unit-testable without an emulator.
 */
internal object PermissionMapper {

    const val GEOLOCATION = "geolocation"
    const val DESKTOP_NOTIFICATION = "desktop-notification"

    fun toSitePermission(raw: String?): SitePermission? = when (raw) {
        GEOLOCATION -> SitePermission.LOCATION
        DESKTOP_NOTIFICATION -> SitePermission.NOTIFICATIONS
        else -> null
    }

    fun isAutoplay(raw: String?): Boolean = raw?.startsWith("autoplay") == true
}
