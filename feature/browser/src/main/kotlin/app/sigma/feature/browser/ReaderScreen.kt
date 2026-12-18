package app.sigma.feature.browser

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.sigma.designsystem.AdaptiveLayout
import app.sigma.designsystem.theme.SigmaThemeColors

/**
 * Reader mode: the article alone, at a size the reader chooses.
 *
 * It is Compose content, so the embedded web view must be unmounted while it is
 * on screen — which is also the reason it replaces the page rather than floating
 * above it.
 */
@Composable
fun ReaderScreen(
    article: ReaderArticle,
    host: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var step by rememberSaveable { mutableIntStateOf(1) }
    val bodySize = when (step) {
        0 -> 16.sp
        2 -> 22.sp
        else -> 19.sp
    }
    val colors = MaterialTheme.colorScheme
    val palette = SigmaThemeColors

    Surface(modifier = modifier.fillMaxSize(), color = colors.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = article.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = stringResource(R.string.browser_reader_meta, host, article.wordCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val smaller = stringResource(R.string.browser_reader_smaller)
                val larger = stringResource(R.string.browser_reader_larger)
                TextButton(
                    onClick = { step = (step - 1).coerceAtLeast(0) },
                    modifier = Modifier.semantics { contentDescription = smaller },
                ) {
                    Text("A−", color = colors.onSurfaceVariant)
                }
                TextButton(
                    onClick = { step = (step + 1).coerceAtMost(2) },
                    modifier = Modifier.semantics { contentDescription = larger },
                ) {
                    Text("A+", color = colors.onSurfaceVariant)
                }
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.browser_reader_close),
                        modifier = Modifier.size(21.dp),
                        tint = colors.onSurface,
                    )
                }
            }

            HorizontalDivider(color = palette.cardBorder)

            Column(
                modifier = Modifier
                    // A 1024 dp line of text is unreadable: cap the column and
                    // centre it, so a tablet reads like a book, not like a banner.
                    .widthIn(max = AdaptiveLayout.READING_MAX_WIDTH_DP.dp)
                    .align(Alignment.CenterHorizontally)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 18.dp),
            ) {
                article.paragraphs.forEach { paragraph ->
                    Text(
                        text = paragraph,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = bodySize,
                            lineHeight = bodySize * 1.8f,
                        ),
                        color = colors.onBackground,
                    )
                    Spacer(Modifier.height(16.dp))
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}
