package app.sigma.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.sigma.designsystem.R

/**
 * Bundled IBM Plex Sans Arabic (SIL OFL, see docs/licenses).
 *
 * Why bundle instead of the platform font: Arabic UI text otherwise changes
 * shape on every OEM skin (Samsung vs Xiaomi vs Pixel), so screens never look
 * the same twice. Plex Arabic has matching Latin glyphs, which keeps a URL and
 * an Arabic label on the same line visually consistent.
 */
private val SigmaFamily = FontFamily(
    Font(R.font.ibm_plex_arabic_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_arabic_semibold, FontWeight.Medium),
    Font(R.font.ibm_plex_arabic_semibold, FontWeight.SemiBold),
    Font(R.font.ibm_plex_arabic_bold, FontWeight.Bold),
)

private fun style(
    size: Int,
    lineHeight: Int,
    weight: FontWeight = FontWeight.Normal,
    letterSpacing: Double = 0.0,
) = TextStyle(
    fontFamily = SigmaFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = letterSpacing.sp,
)

/**
 * Arabic needs more vertical room than Latin: every line height here is ~1.35x
 * the font size so diacritics and descenders never clip.
 */
val SigmaTypography = Typography(
    displayLarge = style(52, 64, FontWeight.Bold),
    displayMedium = style(42, 54, FontWeight.Bold),
    displaySmall = style(34, 46, FontWeight.SemiBold, letterSpacing = (-0.2)),
    headlineLarge = style(30, 42, FontWeight.SemiBold),
    headlineMedium = style(26, 37, FontWeight.SemiBold),
    headlineSmall = style(22, 33, FontWeight.SemiBold),
    titleLarge = style(20, 30, FontWeight.SemiBold),
    titleMedium = style(17, 26, FontWeight.Medium),
    titleSmall = style(15, 24, FontWeight.Medium),
    bodyLarge = style(16, 26),
    bodyMedium = style(14, 23),
    bodySmall = style(13, 21),
    labelLarge = style(14, 22, FontWeight.Medium),
    labelMedium = style(12, 20, FontWeight.Medium),
    labelSmall = style(11, 17, FontWeight.Medium),
)
