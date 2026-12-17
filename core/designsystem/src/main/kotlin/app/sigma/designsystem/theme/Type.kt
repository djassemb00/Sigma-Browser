package app.sigma.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Typography tuned for Arabic first: slightly larger line height, no forced
 * all-caps (meaningless in Arabic), and the platform font so the device can
 * pick the best Arabic face available (Noto Naskh / Samsung Sans Arabic...).
 *
 * A bundled font (IBM Plex Sans Arabic) can replace [FontFamily.Default] later
 * without touching call sites, since every style is defined here.
 */
private val ArabicFriendly = FontFamily.Default

private fun base(size: Int, lineHeight: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = ArabicFriendly,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
)

val SigmaTypography = Typography(
    displaySmall = base(36, 46, FontWeight.SemiBold),
    headlineMedium = base(28, 38, FontWeight.SemiBold),
    headlineSmall = base(24, 34, FontWeight.SemiBold),
    titleLarge = base(20, 30, FontWeight.Medium),
    titleMedium = base(17, 26, FontWeight.Medium),
    bodyLarge = base(16, 26),
    bodyMedium = base(14, 23),
    labelLarge = base(14, 22, FontWeight.Medium),
    labelMedium = base(12, 20, FontWeight.Medium),
)
