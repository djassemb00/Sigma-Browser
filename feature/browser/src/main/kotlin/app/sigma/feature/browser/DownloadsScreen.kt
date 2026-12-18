package app.sigma.feature.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.sigma.data.DownloadEntry
import app.sigma.data.DownloadStatus
import app.sigma.data.Downloads
import app.sigma.designsystem.theme.SigmaThemeColors

/**
 * Downloads live inside the browser now.
 *
 * The transfer is still the system's job — that is what keeps it alive when the
 * app dies — but the list, the progress and the actions are ours, so a user who
 * taps a PDF is not thrown into another app to find out what happened.
 */
@Composable
fun DownloadsScreen(
    entries: List<DownloadEntry>,
    onClose: () -> Unit,
    onOpen: (DownloadEntry) -> Unit,
    onCancel: (Long) -> Unit,
    onRemove: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme

    Surface(modifier = modifier.fillMaxSize(), color = colors.background) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 22.dp, end = 8.dp, top = 14.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.downloads_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onBackground,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.downloads_close),
                        tint = colors.onSurfaceVariant,
                    )
                }
            }

            if (entries.isEmpty()) {
                EmptyDownloads()
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = 28.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(entries, key = { it.id }) { entry ->
                        DownloadRow(
                            entry = entry,
                            onOpen = { onOpen(entry) },
                            onCancel = { onCancel(entry.id) },
                            onRemove = { onRemove(entry.id) },
                        )
                    }
                    item {
                        Text(
                            text = stringResource(R.string.downloads_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyDownloads() {
    val colors = MaterialTheme.colorScheme
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 36.dp),
        ) {
            Text(
                text = stringResource(R.string.downloads_empty),
                style = MaterialTheme.typography.titleMedium,
                color = colors.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.downloads_empty_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun DownloadRow(
    entry: DownloadEntry,
    onOpen: () -> Unit,
    onCancel: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val palette = SigmaThemeColors

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.cardSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, palette.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = entry.fileName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = statusLabel(entry.status),
                    style = MaterialTheme.typography.labelMedium,
                    color = statusColor(entry.status),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = sizeLabel(entry),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
            }

            if (entry.isActive) {
                Spacer(Modifier.height(10.dp))
                val fraction = Downloads.fraction(entry.bytesDownloaded, entry.totalBytes)
                if (fraction > 0f) {
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp),
                        color = colors.primary,
                        trackColor = palette.cardBorder,
                    )
                } else {
                    // Unknown size: an indeterminate bar is honest, a fake
                    // percentage is not.
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp),
                        color = colors.primary,
                        trackColor = palette.cardBorder,
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            HorizontalDivider(color = palette.cardBorder)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (entry.status == DownloadStatus.SUCCESSFUL) {
                    TextButton(onClick = onOpen) {
                        Text(stringResource(R.string.downloads_open))
                    }
                }
                if (entry.isActive) {
                    TextButton(onClick = onCancel) {
                        Text(
                            text = stringResource(R.string.downloads_cancel),
                            color = colors.error,
                        )
                    }
                } else {
                    TextButton(onClick = onRemove) {
                        Text(
                            text = stringResource(R.string.downloads_remove),
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun statusLabel(status: DownloadStatus): String = stringResource(
    when (status) {
        DownloadStatus.PENDING -> R.string.downloads_status_pending
        DownloadStatus.RUNNING -> R.string.downloads_status_running
        DownloadStatus.PAUSED -> R.string.downloads_status_paused
        DownloadStatus.SUCCESSFUL -> R.string.downloads_status_successful
        DownloadStatus.FAILED -> R.string.downloads_status_failed
    },
)

@Composable
private fun statusColor(status: DownloadStatus) = when (status) {
    DownloadStatus.FAILED -> MaterialTheme.colorScheme.error
    DownloadStatus.SUCCESSFUL -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
private fun sizeLabel(entry: DownloadEntry): String {
    if (entry.status == DownloadStatus.SUCCESSFUL) {
        val size = if (entry.totalBytes > 0L) entry.totalBytes else entry.bytesDownloaded
        return Downloads.formatSize(size)
    }
    val done = Downloads.formatSize(entry.bytesDownloaded)
    if (entry.totalBytes <= 0L) return stringResource(R.string.downloads_size_unknown, done)
    return stringResource(R.string.downloads_progress, done, Downloads.formatSize(entry.totalBytes))
}
