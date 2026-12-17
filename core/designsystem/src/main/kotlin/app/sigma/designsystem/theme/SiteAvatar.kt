package app.sigma.designsystem.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Site identity without favicons.
 *
 * A browser normally loads `favicon.ico` from every visited host, which tells
 * that host (and any third-party icon service) when and where you browsed.
 * Sigma draws a coloured initial instead: recognisable, instant, and it leaks
 * nothing. The colour is a stable hash of the host, so a site always looks the
 * same on the home screen, in tabs and in history.
 */
@Composable
fun SiteAvatar(
    url: String,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    cornerRadius: Dp = 12.dp,
    background: Color = avatarColorFor(siteHostOf(url)),
    textStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleSmall,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = siteInitialOf(url),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            style = textStyle,
            maxLines = 1,
        )
    }
}
