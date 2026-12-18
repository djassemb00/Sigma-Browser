package app.sigma.feature.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.sigma.designsystem.theme.SigmaThemeColors

/**
 * Browser menu.
 *
 * Grouped into three sections so a long list still reads in one glance, with
 * icons in tinted circles for rhythm instead of a wall of identical rows.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserMenu(
    onDismiss: () -> Unit,
    onHome: () -> Unit,
    onNewPrivateTab: () -> Unit,
    isDesktopMode: Boolean,
    onToggleDesktopMode: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenProtection: () -> Unit,
    blockedCount: Int,
    onOpenCollections: () -> Unit,
    canSaveToCollection: Boolean,
    onCopyLink: () -> Unit,
    onOpenReader: () -> Unit,
    onShare: () -> Unit,
    onOpenInApp: (() -> Unit)?,
    onAddToHome: (() -> Unit)?,
    onOpenHistory: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenCollectionsList: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val palette = SigmaThemeColors

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            MenuRow(
                icon = Icons.Default.Home,
                label = stringResource(R.string.browser_home),
                onClick = onHome,
            )
            MenuRow(
                icon = Icons.Default.Lock,
                label = stringResource(R.string.browser_new_private_tab),
                subtitle = stringResource(R.string.browser_menu_private_hint),
                tint = palette.privateAccent,
                onClick = onNewPrivateTab,
            )

            MenuSection(stringResource(R.string.browser_section_tools))
            MenuRow(
                icon = Icons.Default.Settings,
                label = stringResource(
                    if (isDesktopMode) R.string.browser_mobile_site else R.string.browser_desktop_site,
                ),
                onClick = onToggleDesktopMode,
            )
            MenuRow(
                icon = Icons.Default.List,
                label = stringResource(R.string.browser_downloads),
                onClick = onOpenDownloads,
            )
            MenuRow(
                icon = Icons.Default.Lock,
                label = stringResource(R.string.browser_protection),
                subtitle = stringResource(R.string.browser_protection_row_hint, blockedCount),
                onClick = onOpenProtection,
            )
            if (canSaveToCollection) {
                MenuRow(
                    icon = Icons.Default.Star,
                    label = stringResource(R.string.browser_save_to_collection),
                    onClick = onOpenCollections,
                )
            }
            MenuRow(
                icon = Icons.Default.List,
                label = stringResource(R.string.browser_copy_link),
                onClick = onCopyLink,
            )
            MenuRow(
                icon = Icons.Default.List,
                label = stringResource(R.string.browser_reader),
                subtitle = stringResource(R.string.browser_reader_hint),
                onClick = onOpenReader,
            )
            MenuRow(
                icon = Icons.Default.Share,
                label = stringResource(R.string.browser_share),
                onClick = onShare,
            )
            if (onOpenInApp != null) {
                MenuRow(
                    icon = Icons.Default.Share,
                    label = stringResource(R.string.browser_open_in_app),
                    onClick = onOpenInApp,
                )
            }
            if (onAddToHome != null) {
                MenuRow(
                    icon = Icons.Default.Add,
                    label = stringResource(R.string.browser_add_to_home),
                    subtitle = stringResource(R.string.browser_add_to_home_hint),
                    onClick = onAddToHome,
                )
            }

            MenuSection(stringResource(R.string.browser_section_library))
            MenuRow(
                icon = Icons.Default.DateRange,
                label = stringResource(R.string.browser_history),
                onClick = onOpenHistory,
            )
            MenuRow(
                icon = Icons.Default.Star,
                label = stringResource(R.string.browser_bookmarks),
                onClick = onOpenBookmarks,
            )
            MenuRow(
                icon = Icons.Default.Star,
                label = stringResource(R.string.browser_collections),
                onClick = onOpenCollectionsList,
            )
            MenuRow(
                icon = Icons.Default.Settings,
                label = stringResource(R.string.browser_settings),
                onClick = onOpenSettings,
            )
        }
    }
}

@Composable
private fun MenuSection(title: String) {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
    )
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 6.dp, bottom = 2.dp),
    )
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    subtitle: String? = null,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            // Label and subtitle are one node, so TalkBack says the whole row.
            .semantics(mergeDescendants = true) {}
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(19.dp),
                tint = tint,
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
