package app.sigma.designsystem

/**
 * Breakpoints for tablets, foldables and desktop windows.
 *
 * Deliberately constants instead of a window-size-class dependency: the browser
 * has exactly two layouts, and a library would add an artifact for a comparison.
 *
 * Widths are in dp, the same unit Compose measures in.
 */
object AdaptiveLayout {

    /** Material's "expanded" threshold: roughly a 7-inch tablet in portrait. */
    const val WIDE_BREAKPOINT_DP = 600

    /** Vertical navigation rail width, wide enough for 48 dp touch targets. */
    const val RAIL_WIDTH_DP = 76

    /** Reading column: above ~72 characters the eye loses the line. */
    const val READING_MAX_WIDTH_DP = 720

    /** Home and settings columns should not stretch across a 1024 dp window. */
    const val CONTENT_MAX_WIDTH_DP = 620

    fun isWide(widthDp: Int): Boolean = widthDp >= WIDE_BREAKPOINT_DP

    /**
     * A reading column never exceeds [READING_MAX_WIDTH_DP] and never exceeds
     * the window, so a 480 dp phone gets no artificial inset.
     */
    fun readingWidthLimit(widthDp: Int): Int = minOf(widthDp, READING_MAX_WIDTH_DP)

    fun contentWidthLimit(widthDp: Int): Int = minOf(widthDp, CONTENT_MAX_WIDTH_DP)
}
