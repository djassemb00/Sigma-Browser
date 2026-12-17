package app.sigma.designsystem.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val LightColors = lightColorScheme(
    primary = SigmaTeal40,
    onPrimary = Color.White,
    primaryContainer = SigmaTeal90,
    onPrimaryContainer = SigmaTeal10,
    secondary = SigmaAmber40,
    onSecondary = Color.White,
    secondaryContainer = SigmaAmber90,
    onSecondaryContainer = SigmaAmber10,
    tertiary = PrivateLight,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE5E0FF),
    onTertiaryContainer = Color(0xFF190064),
    background = Paper50,
    onBackground = Ink900,
    surface = Paper0,
    onSurface = Ink900,
    surfaceVariant = Paper100,
    onSurfaceVariant = Ink500,
    surfaceContainerLowest = Paper0,
    surfaceContainerLow = Paper0,
    surfaceContainer = Paper50,
    surfaceContainerHigh = Paper100,
    surfaceContainerHighest = Paper100,
    outline = Ink300,
    outlineVariant = Ink100,
    error = Error40,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = Color(0xFF410E0B),
)

private val DarkColors = darkColorScheme(
    primary = SigmaTeal80,
    onPrimary = SigmaTeal20,
    primaryContainer = SigmaTeal30,
    onPrimaryContainer = SigmaTeal90,
    secondary = SigmaAmber80,
    onSecondary = SigmaAmber20,
    secondaryContainer = SigmaAmber30,
    onSecondaryContainer = SigmaAmber95,
    tertiary = PrivateDark,
    onTertiary = Color(0xFF2A1A6B),
    tertiaryContainer = Color(0xFF3B2C8F),
    onTertiaryContainer = Color(0xFFE5E0FF),
    background = Night50,
    onBackground = Mist100,
    surface = Night100,
    onSurface = Mist100,
    surfaceVariant = Night200,
    onSurfaceVariant = Mist300,
    surfaceContainerLowest = Night0,
    surfaceContainerLow = Night50,
    surfaceContainer = Night100,
    surfaceContainerHigh = Night200,
    surfaceContainerHighest = Night300,
    outline = Mist300,
    outlineVariant = Night300,
    error = Error80,
    onError = Night0,
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFFDAD5),
)

/** Rounded, friendly geometry: 28dp cards, 22dp pills, 16dp tiles. */
val SigmaShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(30.dp),
)

val LocalSigmaColors = staticCompositionLocalOf { LightSigmaColors }

/** Brand tokens the Material scheme has no slot for. */
val SigmaThemeColors: SigmaColors
    @Composable get() = LocalSigmaColors.current

/**
 * App-wide theme. Edge-to-edge is applied here because Android 16 (API 36)
 * enforces it and opting out is no longer possible.
 */
@Composable
fun SigmaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkColors else LightColors
    val extras = remember(darkTheme) {
        if (darkTheme) DarkSigmaColors else LightSigmaColors
    }
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalSigmaColors provides extras) {
        MaterialTheme(
            colorScheme = colors,
            typography = SigmaTypography,
            shapes = SigmaShapes,
            content = content,
        )
    }
}
