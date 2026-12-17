package app.sigma.designsystem.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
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
    background = Neutral99,
    onBackground = Neutral10,
    surface = Neutral99,
    onSurface = Neutral10,
    surfaceVariant = Neutral95,
    onSurfaceVariant = Neutral20,
    outline = Color(0xFF6F7975),
    error = Error40,
    onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = SigmaTeal80,
    onPrimary = SigmaTeal20,
    primaryContainer = SigmaTeal30,
    onPrimaryContainer = SigmaTeal90,
    secondary = SigmaAmber80,
    onSecondary = SigmaAmber20,
    secondaryContainer = SigmaAmber30,
    onSecondaryContainer = SigmaAmber90,
    background = Neutral10,
    onBackground = Neutral90,
    surface = Neutral10,
    onSurface = Neutral90,
    surfaceVariant = Neutral20,
    onSurfaceVariant = Neutral90,
    outline = Color(0xFF89938F),
    error = Error80,
    onError = Neutral10,
)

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
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colors,
        typography = SigmaTypography,
        content = content,
    )
}
