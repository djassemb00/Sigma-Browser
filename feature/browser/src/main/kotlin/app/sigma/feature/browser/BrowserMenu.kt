package app.sigma.feature.browser

import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserMenu(
    onDismiss: () -> Unit,
    onHome: () -> Unit,
    onNewPrivateTab: () -> Unit,
    isDesktopMode: Boolean,
    onToggleDesktopMode: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenCollections: () -> Unit,
    canSaveToCollection: Boolean,
    onCopyLink: () -> Unit,
    onShare: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenCollectionsList: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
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
                onClick = onNewPrivateTab,
            )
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
                icon = Icons.Default.Share,
                label = stringResource(R.string.browser_share),
                onClick = onShare,
            )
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
private fun MenuRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}
