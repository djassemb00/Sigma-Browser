package app.sigma.feature.settings

import android.app.KeyguardManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sigma.data.BookmarkBackup
import app.sigma.data.BookmarkRepository
import app.sigma.data.HistoryRepository
import app.sigma.data.PermissionMemory
import app.sigma.data.SearchEngine
import app.sigma.data.ThemeMode
import app.sigma.data.UserSettings
import app.sigma.data.BlocklistUpdater
import app.sigma.designsystem.AdaptiveLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val BACKUP_FILE_NAME = "sigma-bookmarks.html"

private enum class ConfirmAction { CLEAR_HISTORY, CLEAR_BOOKMARKS }

@Composable
fun SettingsRoute(
    settings: UserSettings,
    adBlockingAvailable: Boolean,
    historyRepository: HistoryRepository,
    bookmarkRepository: BookmarkRepository,
    permissionMemory: PermissionMemory,
    blocklistUpdater: BlocklistUpdater,
    versionName: String,
    versionCode: Int,
    isLite: Boolean,
    deviceAbis: List<String>,
    strictDataSaverAvailable: Boolean,
    onBack: () -> Unit,
) {
    // The About screen replaces settings rather than stacking on it: one back
    // gesture returns to settings, and the launchers below are not recomposed
    // while it is open.
    var aboutVisible by remember { mutableStateOf(false) }
    if (aboutVisible) {
        AboutScreen(
            versionName = versionName,
            versionCode = versionCode,
            isLite = isLite,
            deviceAbis = deviceAbis,
            onBack = { aboutVisible = false },
        )
        return
    }

    BackHandler(onBack = onBack)

    val selectedEngine by settings.searchEngine.collectAsStateWithLifecycle()
    val selectedTheme by settings.theme.collectAsStateWithLifecycle()
    val dataSaver by settings.dataSaver.collectAsStateWithLifecycle()
    val blockMedia by settings.blockMedia.collectAsStateWithLifecycle()
    val blockScripts by settings.blockScripts.collectAsStateWithLifecycle()
    val adBlocking by settings.adBlocking.collectAsStateWithLifecycle()
    val privateLock by settings.privateTabLock.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf<ConfirmAction?>(null) }
    // Blocklist source state: the version that is installed, whether an attempt
    // is running, and what the last attempt answered.
    var blocklistVisible by remember { mutableStateOf(false) }
    var blocklistBusy by remember { mutableStateOf(false) }
    var blocklistVersion by remember { mutableStateOf(blocklistUpdater.installedVersion()) }
    var blocklistResult by remember { mutableStateOf<BlocklistUpdater.UpdateResult?>(null) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val historyCleared = stringResource(R.string.settings_history_cleared)
    val bookmarksCleared = stringResource(R.string.settings_bookmarks_cleared)
    val permissionsCleared = stringResource(R.string.settings_permissions_cleared)
    val context = LocalContext.current
    val deviceSecure = remember(context) {
        context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/html"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val html = BookmarkBackup.toHtml(bookmarkRepository.all())
                val bytes = html.toByteArray(Charsets.UTF_8)
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } != null
                    }.getOrDefault(false)
                }
                feedbackMessage = context.getString(
                    if (ok) R.string.settings_exported else R.string.settings_operation_failed,
                )
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val html = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                }
                if (html == null) {
                    feedbackMessage = context.getString(R.string.settings_operation_failed)
                } else {
                    var added = 0
                    BookmarkBackup.parse(html).forEach { (url, title) ->
                        if (!bookmarkRepository.isBookmarked(url)) {
                            bookmarkRepository.toggle(url, title)
                            added++
                        }
                    }
                    feedbackMessage = context.getString(R.string.settings_imported, added)
                }
            }
        }
    }

    Scaffold(contentWindowInsets = WindowInsets(0, 0, 0, 0)) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                // Centred, capped column: settings rows across a 1280 dp window
                // are unreadable and pointless to stretch.
                .widthIn(max = AdaptiveLayout.CONTENT_MAX_WIDTH_DP.dp)
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.statusBars)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.settings_back),
                    )
                }
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            }

            SectionHeader(stringResource(R.string.settings_search_engine))
            SearchEngine.entries.forEach { engine ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { settings.setSearchEngine(engine) }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = engine == selectedEngine,
                        onClick = { settings.setSearchEngine(engine) },
                    )
                    Text(
                        text = engine.displayName,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            SectionHeader(stringResource(R.string.settings_theme))
            ThemeMode.entries.forEach { mode ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { settings.setTheme(mode) }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = mode == selectedTheme,
                        onClick = { settings.setTheme(mode) },
                    )
                    Text(
                        text = themeLabel(mode),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            SectionHeader(stringResource(R.string.settings_private_lock))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = deviceSecure) { settings.setPrivateTabLock(!privateLock) }
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_private_lock),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(
                            if (deviceSecure) {
                                R.string.settings_private_lock_hint
                            } else {
                                R.string.settings_private_lock_unavailable
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = deviceSecure && privateLock,
                    onCheckedChange = if (deviceSecure) {
                        { settings.setPrivateTabLock(it) }
                    } else {
                        null
                    },
                    enabled = deviceSecure,
                )
            }

            SectionHeader(stringResource(R.string.settings_ad_blocking))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = adBlockingAvailable) {
                        settings.setAdBlocking(!adBlocking)
                    }
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_ad_blocking),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (adBlockingAvailable) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(
                            if (adBlockingAvailable) {
                                R.string.settings_ad_blocking_hint
                            } else {
                                R.string.settings_ad_blocking_unavailable
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = adBlockingAvailable && adBlocking,
                    onCheckedChange = if (adBlockingAvailable) {
                        { settings.setAdBlocking(it) }
                    } else {
                        null
                    },
                    enabled = adBlockingAvailable,
                )
            }

            SectionHeader(stringResource(R.string.settings_data_saver))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { settings.setDataSaver(!dataSaver) }
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_data_saver),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.settings_data_saver_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = dataSaver,
                    onCheckedChange = { settings.setDataSaver(it) },
                )
            }

            // The two layers only exist under the master switch: offering them
            // while it is off would suggest a behaviour that cannot happen.
            if (dataSaver && strictDataSaverAvailable) {
                SubOptionRow(
                    label = stringResource(R.string.settings_block_media),
                    hint = stringResource(R.string.settings_block_media_hint),
                    checked = blockMedia,
                    onCheckedChange = { settings.setBlockMedia(it) },
                )
            }
            if (dataSaver) {
                SubOptionRow(
                    label = stringResource(R.string.settings_block_scripts),
                    hint = stringResource(R.string.settings_block_scripts_hint),
                    checked = blockScripts,
                    onCheckedChange = { settings.setBlockScripts(it) },
                )
                if (!strictDataSaverAvailable) {
                    Text(
                        text = stringResource(R.string.settings_block_media_unavailable),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            SectionHeader(stringResource(R.string.settings_privacy))
            ActionRow(
                icon = { Icon(Icons.Default.Delete, contentDescription = null) },
                label = stringResource(R.string.settings_clear_history),
                onClick = { confirm = ConfirmAction.CLEAR_HISTORY },
            )
            ActionRow(
                icon = { Icon(Icons.Default.Star, contentDescription = null) },
                label = stringResource(R.string.settings_clear_bookmarks),
                onClick = { confirm = ConfirmAction.CLEAR_BOOKMARKS },
            )
            ActionRow(
                icon = { Icon(Icons.Default.Info, contentDescription = null) },
                label = stringResource(R.string.settings_clear_permissions),
                onClick = {
                    permissionMemory.clear()
                    feedbackMessage = permissionsCleared
                },
            )

            SectionHeader(stringResource(R.string.settings_data))
            ActionRow(
                icon = { Icon(Icons.Default.Share, contentDescription = null) },
                label = stringResource(R.string.settings_export_bookmarks),
                onClick = { exportLauncher.launch(BACKUP_FILE_NAME) },
            )
            ActionRow(
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                label = stringResource(R.string.settings_import_bookmarks),
                onClick = { importLauncher.launch(arrayOf("*/*")) },
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            SectionHeader(stringResource(R.string.settings_blocklist))
            ActionRow(
                icon = { Icon(Icons.Default.Lock, contentDescription = null) },
                label = stringResource(R.string.settings_blocklist_row),
                onClick = { blocklistVisible = true },
            )
            Text(
                text = when {
                    !blocklistUpdater.isConfigured ->
                        stringResource(R.string.settings_blocklist_unconfigured)
                    blocklistVersion != null ->
                        stringResource(
                            R.string.settings_blocklist_installed,
                            blocklistVersion.toString(),
                        )
                    else -> stringResource(R.string.settings_blocklist_bundled)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )

            feedbackMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            SectionHeader(stringResource(R.string.settings_about))
            ActionRow(
                icon = { Icon(Icons.Default.Info, contentDescription = null) },
                label = stringResource(R.string.settings_version, versionName),
                onClick = { aboutVisible = true },
            )
            ActionRow(
                icon = { Icon(Icons.Default.Info, contentDescription = null) },
                label = stringResource(R.string.settings_about_open),
                onClick = { aboutVisible = true },
            )
            Text(
                text = stringResource(R.string.settings_about_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )

            Spacer(Modifier.height(32.dp))
        }
    }

    if (blocklistVisible) {
        AlertDialog(
            onDismissRequest = { blocklistVisible = false },
            title = { Text(stringResource(R.string.settings_blocklist_title)) },
            text = {
                Text(
                    text = blocklistMessage(
                        busy = blocklistBusy,
                        result = blocklistResult,
                        configured = blocklistUpdater.isConfigured,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    // Nothing to check in a build with no source and no key:
                    // a button that fails every time is worse than a disabled one.
                    enabled = blocklistUpdater.isConfigured && !blocklistBusy,
                    onClick = {
                        blocklistBusy = true
                        blocklistResult = null
                        scope.launch {
                            blocklistResult = blocklistUpdater.check(force = true)
                            blocklistVersion = blocklistUpdater.installedVersion()
                            blocklistBusy = false
                        }
                    },
                ) {
                    Text(stringResource(R.string.settings_blocklist_check))
                }
                TextButton(onClick = { blocklistVisible = false }) {
                    Text(stringResource(R.string.settings_cancel))
                }
            },
        )
    }

    val action = confirm
    if (action != null) {
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(stringResource(R.string.settings_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        if (action == ConfirmAction.CLEAR_HISTORY) {
                            R.string.settings_clear_history_message
                        } else {
                            R.string.settings_clear_bookmarks_message
                        },
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirm = null
                        scope.launch {
                            if (action == ConfirmAction.CLEAR_HISTORY) {
                                historyRepository.clear()
                                feedbackMessage = historyCleared
                            } else {
                                bookmarkRepository.clear()
                                feedbackMessage = bookmarksCleared
                            }
                        }
                    },
                ) {
                    Text(stringResource(R.string.settings_clear_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirm = null }) {
                    Text(stringResource(R.string.settings_cancel))
                }
            },
        )
        }
    }
}

@Composable
private fun themeLabel(mode: ThemeMode): String = stringResource(
    when (mode) {
        ThemeMode.SYSTEM -> R.string.settings_theme_system
        ThemeMode.LIGHT -> R.string.settings_theme_light
        ThemeMode.DARK -> R.string.settings_theme_dark
    },
)

/**
 * What the blocklist dialog says. One composable so the outcomes and the two
 * "not configured" states cannot drift away from their strings.
 */
@Composable
private fun blocklistMessage(
    busy: Boolean,
    result: BlocklistUpdater.UpdateResult?,
    configured: Boolean,
): String {
    if (busy) return stringResource(R.string.settings_blocklist_checking)
    return when (result) {
        null -> stringResource(
            if (configured) {
                R.string.settings_blocklist_why_ready
            } else {
                R.string.settings_blocklist_why_unconfigured
            },
        )

        is BlocklistUpdater.UpdateResult.Updated -> stringResource(
            R.string.settings_blocklist_updated,
            result.version.toString(),
            result.rules.toString(),
        )

        is BlocklistUpdater.UpdateResult.Failed -> when (result.reason) {
            BlocklistUpdater.Reason.BAD_SIGNATURE ->
                stringResource(R.string.settings_blocklist_failed_signature)

            BlocklistUpdater.Reason.BAD_MANIFEST,
            BlocklistUpdater.Reason.BAD_CHECKSUM,
            BlocklistUpdater.Reason.TOO_LARGE ->
                stringResource(R.string.settings_blocklist_failed_content)

            BlocklistUpdater.Reason.NOT_HTTPS,
            BlocklistUpdater.Reason.NETWORK ->
                stringResource(R.string.settings_blocklist_failed_network)
        }

        is BlocklistUpdater.UpdateResult.UpToDate ->
            stringResource(R.string.settings_blocklist_uptodate)

        is BlocklistUpdater.UpdateResult.NotConfigured ->
            stringResource(R.string.settings_blocklist_why_unconfigured)
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp),
    )
}

/**
 * A setting that only exists under another one: indented, smaller, and with a
 * warning where the choice can break pages.
 */
@Composable
private fun SubOptionRow(
    label: String,
    hint: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(start = 36.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(2.dp))
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ActionRow(
    icon: @Composable () -> Unit,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 16.dp),
        )
    }
}
