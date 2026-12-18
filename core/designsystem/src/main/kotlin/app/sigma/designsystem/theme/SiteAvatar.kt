package app.sigma.designsystem.theme

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Site identity: the site's own favicon when it has one, otherwise a coloured
 * initial derived from the host.
 *
 * The icon is fetched from the host itself (never from a third-party icon
 * service), cached in memory, and swapped in with a crossfade so the shortcut
 * grid never jumps while icons arrive.
 */
@Composable
fun SiteAvatar(
    url: String,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    cornerRadius: Dp = 12.dp,
    background: Color = avatarColorFor(siteHostOf(url)),
    textStyle: TextStyle = MaterialTheme.typography.titleSmall,
    showFavicon: Boolean = true,
) {
    val host = siteHostOf(url)
    val icon by produceState<ImageBitmap?>(
        initialValue = FaviconCache.cached(host),
        key1 = host,
    ) {
        if (showFavicon && host.isNotBlank() && value == null) {
            value = FaviconCache.load(host)
        }
    }

    val corner = RoundedCornerShape(cornerRadius)
    val motion = if (rememberReduceMotion()) 0 else 220
    Box(
        modifier = modifier
            .size(size)
            .clip(corner)
            // The icon is decoration: the tile's own label is read instead.
            .clearAndSetSemantics {}
            .background(if (icon == null) background else MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(targetState = icon, animationSpec = androidx.compose.animation.core.tween(motion)) { bitmap ->
            if (bitmap == null) {
                Text(
                    text = siteInitialOf(url),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = textStyle,
                    maxLines = 1,
                )
            } else {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(size * 0.14f),
                    contentScale = ContentScale.Fit,
                )
            }
        }
    }
}

/**
 * Subtle press feedback: the tile dips to 94% and springs back. Without it,
 * taps on cards feel like nothing happened until the next screen appears.
 */
@Composable
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.94f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    if (rememberReduceMotion()) return this
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = 0.55f,
            stiffness = 700f,
        ),
        label = "pressScale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
