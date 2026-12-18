package app.sigma.designsystem.theme

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Whether the system asks for animations to be turned off.
 *
 * Android's "Remove animations" accessibility setting (and the developer
 * animator scale) is a real user need: vestibular disorders, slow devices, and
 * battery savers. Compose does not read it for us, so it is read here once and
 * every enter transition, crossfade and press effect checks it.
 */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        val scale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        }.getOrDefault(1f)
        scale == 0f
    }
}
