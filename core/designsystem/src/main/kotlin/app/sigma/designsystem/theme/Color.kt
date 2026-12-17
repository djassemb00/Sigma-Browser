package app.sigma.designsystem.theme

import androidx.compose.ui.graphics.Color

// Sigma brand palette.
//
// One deliberate hue family (deep emerald) plus a single warm accent, and a
// "paper" neutral stack that stays calm in both modes. Every screen reads from
// MaterialTheme.colorScheme and SigmaColors, never from raw hex, so a future
// re-brand is a one-file change.

internal val SigmaTeal10 = Color(0xFF00201C)
internal val SigmaTeal20 = Color(0xFF003730)
internal val SigmaTeal30 = Color(0xFF005047)
internal val SigmaTeal40 = Color(0xFF006B5E)
internal val SigmaTeal60 = Color(0xFF2B8C7C)
internal val SigmaTeal80 = Color(0xFF58DBC4)
internal val SigmaTeal90 = Color(0xFFC7F5EA)
internal val SigmaTeal95 = Color(0xFFE4FBF4)

internal val SigmaAmber10 = Color(0xFF2A1700)
internal val SigmaAmber20 = Color(0xFF452B00)
internal val SigmaAmber30 = Color(0xFF624000)
internal val SigmaAmber40 = Color(0xFF8A5A00)
internal val SigmaAmber80 = Color(0xFFFFB960)
internal val SigmaAmber90 = Color(0xFFFFDDB8)
internal val SigmaAmber95 = Color(0xFFFFF1DE)

internal val Paper0 = Color(0xFFFFFFFF)
internal val Paper50 = Color(0xFFF4F8F6)
internal val Paper100 = Color(0xFFE7EFEB)
internal val Paper200 = Color(0xFFD3DEDA)
internal val Ink900 = Color(0xFF0C1513)
internal val Ink800 = Color(0xFF15201D)
internal val Ink700 = Color(0xFF22302C)
internal val Ink500 = Color(0xFF3F4946)
internal val Ink300 = Color(0xFF6F7975)
internal val Ink100 = Color(0xFFC6D0CB)

internal val Night0 = Color(0xFF080E0D)
internal val Night50 = Color(0xFF0D1513)
internal val Night100 = Color(0xFF131E1C)
internal val Night200 = Color(0xFF1C2A27)
internal val Night300 = Color(0xFF2A3A36)
internal val Mist100 = Color(0xFFE2E9E6)
internal val Mist300 = Color(0xFFA9B6B1)

internal val Error40 = Color(0xFFB3261E)
internal val Error80 = Color(0xFFFFB4AB)
internal val ErrorContainerLight = Color(0xFFFFDAD5)
internal val ErrorContainerDark = Color(0xFF5F1412)

internal val PrivateLight = Color(0xFF5B4BC4)
internal val PrivateDark = Color(0xFFBDB1FF)
internal val SuccessLight = Color(0xFF1B7F4B)
internal val SuccessDark = Color(0xFF5BD69A)

/**
 * Brand colours that Material 3 has no slot for: hero gradients, floating
 * cards, bars and the private-browsing accent.
 */
data class SigmaColors(
    val isDark: Boolean,
    val heroTop: Color,
    val heroGlow: Color,
    val cardSurface: Color,
    val cardBorder: Color,
    val barSurface: Color,
    val chipSurface: Color,
    val success: Color,
    val privateAccent: Color,
)

internal val LightSigmaColors = SigmaColors(
    isDark = false,
    heroTop = SigmaTeal95,
    heroGlow = Color(0xFFB8EFE1),
    cardSurface = Paper0,
    cardBorder = Paper200,
    barSurface = Paper0,
    chipSurface = Paper50,
    success = SuccessLight,
    privateAccent = PrivateLight,
)

internal val DarkSigmaColors = SigmaColors(
    isDark = true,
    heroTop = Color(0xFF0B2420),
    heroGlow = Color(0xFF11403A),
    cardSurface = Night100,
    cardBorder = Night300,
    barSurface = Night50,
    chipSurface = Night200,
    success = SuccessDark,
    privateAccent = PrivateDark,
)

/**
 * Deterministic site colours. Browsers normally fetch favicons from the site;
 * Sigma never does — that would leak every visited domain to a third party.
 * A hashed initial keeps the same site recognisable without any network call.
 */
private val avatarPalette = listOf(
    Color(0xFF2E7D6F),
    Color(0xFF3A6EA5),
    Color(0xFF8E5572),
    Color(0xFF8A5A1F),
    Color(0xFF5B5FB5),
    Color(0xFF2F7D4F),
    Color(0xFF9C463B),
    Color(0xFF43707E),
)

fun avatarColorFor(key: String): Color {
    if (key.isBlank()) return avatarPalette[0]
    var hash = 7
    for (char in key.lowercase()) {
        hash = (hash * 31 + char.code) and 0x7FFFFFFF
    }
    return avatarPalette[hash % avatarPalette.size]
}

/** "https://www.example.com/x" -> "example.com" */
fun siteHostOf(url: String): String = url
    .removePrefix("https://")
    .removePrefix("http://")
    .substringBefore('/')
    .substringBefore('?')
    .substringBefore('#')
    .removePrefix("www.")

/** First visible letter used inside [SiteAvatar]. */
fun siteInitialOf(url: String): String {
    val host = siteHostOf(url)
    val letter = host.firstOrNull { it.isLetterOrDigit() } ?: return "•"
    return letter.uppercase()
}
