package app.sigma.feature.browser

import android.app.Activity
import android.app.KeyguardManager
import android.content.ComponentName
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.clickable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sigma.data.DownloadEntry
import app.sigma.designsystem.AdaptiveLayout
import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.widget.Toast
import app.sigma.designsystem.theme.SigmaThemeColors
import app.sigma.engine.PermissionRequest
import app.sigma.engine.SitePermission
import app.sigma.data.SearchEngine

/**
 * Entry point used by :app. Back handling and navigation callbacks live here;
 * [BrowserScreen] stays stateless and preview-friendly.
 */
@Composable
fun BrowserRoute(
    viewModel: BrowserViewModel,
    onOpenHistory: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenCollectionsList: () -> Unit,
    onOpenSettings: () -> Unit,
    engines: List<SearchEngine>,
    searchEngine: SearchEngine,
    onSelectSearchEngine: (SearchEngine) -> Unit,
    viewport: @Composable (tabId: String?, modifier: Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Device credential, not a PIN we invent: the same screen the phone uses to
    // unlock itself, so Sigma never stores or sees the secret.
    val lockTitle = stringResource(R.string.private_lock_system_title)
    val lockDescription = stringResource(R.string.private_lock_system_description)
    val credentialLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) viewModel.unlockPrivateTabs()
    }
    val requestUnlock: () -> Unit = {
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        val intent = keyguard?.createConfirmDeviceCredentialIntent(lockTitle, lockDescription)
        if (intent != null) {
            runCatching { credentialLauncher.launch(intent) }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                // Coming back always re-checks: an unlock is for one stay only.
                Lifecycle.Event.ON_RESUME -> viewModel.onAppResumed()
                Lifecycle.Event.ON_PAUSE -> viewModel.onAppBackgrounded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val shareCurrentUrl: () -> Unit = {
        val url = state.activeTab?.url
        if (!url.isNullOrBlank()) {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, url)
            }
            context.startActivity(Intent.createChooser(send, null))
        }
    }

    // SIG-035: hand the page to another app, or pin the site on the launcher.
    // Both stay in this stateful layer because they need the activity context.
    val openInOtherApp: () -> Unit = {
        val url = state.activeTab?.url
        if (!url.isNullOrBlank()) {
            val view = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolvers = runCatching {
                context.packageManager.queryIntentActivities(view, 0)
            }.getOrDefault(emptyList())
            val others = resolvers.count { it.activityInfo.packageName != context.packageName }
            if (others == 0) {
                Toast.makeText(context, R.string.browser_open_in_app_none, Toast.LENGTH_SHORT).show()
            } else {
                // Our own browser resolves this link too and would only bounce the
                // user back to the page they are already looking at.
                val own = resolvers
                    .filter { it.activityInfo.packageName == context.packageName }
                    .map { ComponentName(it.activityInfo.packageName, it.activityInfo.name) }
                    .toTypedArray()
                val chooser = Intent.createChooser(view, null)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, own)
                val launched = runCatching { context.startActivity(chooser) }.isSuccess
                if (!launched) {
                    Toast.makeText(context, R.string.browser_open_in_app_none, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val pinToHome: () -> Unit = {
        val url = state.activeTab?.url
        if (!url.isNullOrBlank()) {
            // A launcher without pin support returns false here: the toast tells
            // the truth instead of claiming an icon was added.
            val added = PinnedSite.add(context, url, state.activeTab?.title)
            val message = if (added) R.string.browser_add_to_home_sent else R.string.browser_add_to_home_unsupported
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    val copyCurrentUrl: () -> Unit = {
        val url = state.activeTab?.url.orEmpty()
        if (url.isNotBlank()) {
            context.getSystemService(ClipboardManager::class.java)
                ?.setPrimaryClip(ClipData.newPlainText("url", url))
            Toast.makeText(context, R.string.browser_link_copied, Toast.LENGTH_SHORT).show()
        }
    }

    // Opening a finished file needs an activity context, so it stays here in
    // the stateful layer while the screen itself stays pure.
    val openDownloadedFile: (DownloadEntry) -> Unit = { entry ->
        val uri = runCatching {
            context.getSystemService(DownloadManager::class.java)?.getUriForDownloadedFile(entry.id)
        }.getOrNull()
        val intent = uri?.let {
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(it, entry.mimeType ?: "*/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (intent == null || runCatching { context.startActivity(intent) }.isFailure) {
            Toast.makeText(context, R.string.downloads_no_app, Toast.LENGTH_SHORT).show()
        }
    }

    BackHandler(enabled = state.isMenuVisible) {
        viewModel.dismissMenu()
    }
    BackHandler(enabled = state.isTabsSheetVisible) {
        viewModel.dismissTabsSheet()
    }
    BackHandler(enabled = state.readerArticle != null) {
        viewModel.closeReader()
    }
    BackHandler(enabled = state.isDownloadsVisible) {
        viewModel.closeDownloads()
    }
    BackHandler(
        enabled = !state.isTabsSheetVisible &&
            !state.isMenuVisible &&
            !state.isHomeVisible &&
            state.activeTab?.canGoBack == true,
    ) {
        viewModel.goBack()
    }

    BrowserScreen(
        state = state,
        viewport = viewport,
        modifier = modifier,
        onAddressChange = viewModel::onAddressTextChanged,
        onNavigate = viewModel::navigate,
        onReloadOrStop = viewModel::reloadOrStop,
        onToggleBookmark = viewModel::toggleBookmark,
        onBack = viewModel::goBack,
        onForward = viewModel::goForward,
        onHome = viewModel::goHome,
        onOpenTabs = viewModel::openTabsSheet,
        onDismissTabs = viewModel::dismissTabsSheet,
        onOpenMenu = viewModel::openMenu,
        onDismissMenu = viewModel::dismissMenu,
        onNewTab = { isPrivate -> viewModel.openNewTab(isPrivate) },
        onToggleDesktopMode = viewModel::toggleDesktopMode,
        onSelectTab = viewModel::selectTab,
        onCloseTab = viewModel::closeTab,
        onOpenHistory = onOpenHistory,
        onOpenBookmarks = onOpenBookmarks,
        onOpenSettings = onOpenSettings,
        engines = engines,
        searchEngine = searchEngine,
        onSelectSearchEngine = onSelectSearchEngine,
        onShare = shareCurrentUrl,
        onOpenInApp = openInOtherApp,
        onAddToHome = pinToHome,
        onCopyLink = copyCurrentUrl,
        onOpenDownloads = viewModel::openDownloads,
        onCloseDownloads = viewModel::closeDownloads,
        onCancelDownload = viewModel::cancelDownload,
        onRemoveDownload = viewModel::removeDownload,
        onOpenDownload = openDownloadedFile,
        onRequestUnlock = requestUnlock,
        onOpenCollections = viewModel::openCollectionsDialog,
        onOpenCollectionsList = onOpenCollectionsList,
        onSaveToCollection = viewModel::saveActivePageToCollection,
        onCreateCollection = viewModel::createCollectionAndSave,
        onNewCollectionName = viewModel::onNewCollectionNameChanged,
        onDismissCollections = viewModel::dismissCollectionsDialog,
        onDismissSavedNotice = viewModel::dismissSavedNotice,
        onCloseAll = viewModel::closeAllTabs,
        onReopenClosedTab = viewModel::reopenClosedTab,
        onDismissClosedTab = viewModel::dismissClosedTab,
        onRetryLoad = viewModel::retryLoad,
        onDismissLoadError = viewModel::dismissLoadError,
        onPermissionDecision = viewModel::resolvePermission,
        onDismissCrashReport = viewModel::dismissCrashReport,
        onDismissEngineFailure = viewModel::dismissEngineFailure,
        onOpenReader = viewModel::openReader,
        onCloseReader = viewModel::closeReader,
        onDismissReaderFailure = viewModel::dismissReaderFailure,
    )
}

@Composable
fun BrowserScreen(
    state: BrowserUiState,
    viewport: @Composable (tabId: String?, modifier: Modifier) -> Unit,
    onAddressChange: (String) -> Unit,
    onNavigate: (String) -> Unit,
    onReloadOrStop: () -> Unit,
    onToggleBookmark: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onOpenTabs: () -> Unit,
    onDismissTabs: () -> Unit,
    onOpenMenu: () -> Unit,
    onDismissMenu: () -> Unit,
    onNewTab: (Boolean) -> Unit,
    onToggleDesktopMode: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenCollectionsList: () -> Unit,
    onOpenSettings: () -> Unit,
    engines: List<SearchEngine>,
    searchEngine: SearchEngine,
    onSelectSearchEngine: (SearchEngine) -> Unit,
    onShare: () -> Unit,
    onCopyLink: () -> Unit,
    onOpenDownloads: () -> Unit,
    onCloseDownloads: () -> Unit,
    onCancelDownload: (Long) -> Unit,
    onRemoveDownload: (Long) -> Unit,
    onOpenDownload: (DownloadEntry) -> Unit,
    onRequestUnlock: () -> Unit,
    onOpenCollections: () -> Unit,
    onSaveToCollection: (String) -> Unit,
    onCreateCollection: () -> Unit,
    onNewCollectionName: (String) -> Unit,
    onDismissCollections: () -> Unit,
    onDismissSavedNotice: () -> Unit,
    onCloseAll: () -> Unit,
    onReopenClosedTab: () -> Unit,
    onDismissClosedTab: () -> Unit,
    onRetryLoad: () -> Unit,
    onDismissLoadError: () -> Unit,
    onPermissionDecision: (Boolean, Boolean) -> Unit,
    onDismissCrashReport: () -> Unit,
    onDismissEngineFailure: () -> Unit,
    onOpenReader: () -> Unit,
    onCloseReader: () -> Unit,
    onDismissReaderFailure: () -> Unit,
    onOpenInApp: () -> Unit,
    onAddToHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeTab = state.activeTab
    val snackbarHostState = remember { SnackbarHostState() }
    // Pure view state: which sheet is open is not worth a ViewModel round trip.
    var protectionSheetVisible by remember { mutableStateOf(false) }

    val undoLabel = stringResource(R.string.browser_undo)

    LaunchedEffect(state.closedTab) {
        val closed = state.closedTab ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = closed.title.ifBlank { closed.url },
            actionLabel = undoLabel,
            duration = SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed) {
            onReopenClosedTab()
        } else {
            onDismissClosedTab()
        }
    }

    val savedToCollection = state.savedToCollection
    val savedMessage = if (savedToCollection != null) {
        stringResource(R.string.browser_saved_to_collection, savedToCollection)
    } else {
        ""
    }

    LaunchedEffect(savedToCollection) {
        if (savedToCollection == null) return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = savedMessage,
            duration = SnackbarDuration.Short,
        )
        onDismissSavedNotice()
    }

    val readerFailedMessage = stringResource(R.string.browser_reader_failed)
    LaunchedEffect(state.readerFailed) {
        if (!state.readerFailed) return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = readerFailedMessage,
            duration = SnackbarDuration.Short,
        )
        onDismissReaderFailure()
    }

    val engineFailureMessage = stringResource(R.string.browser_engine_start_failed)
    LaunchedEffect(state.engineFailure) {
        if (!state.engineFailure) return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = engineFailureMessage,
            duration = SnackbarDuration.Long,
        )
        onDismissEngineFailure()
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    // Two layouts only: bottom bar for phones, side rail once the window can
    // hold a rail beside a page without squeezing it.
    val isWide = AdaptiveLayout.isWide(maxWidth.value.toInt())

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            // The home screen owns its own search field; the omnibox would
            // only duplicate it and steal vertical space.
            if (state.hasActiveContent) AddressBar(
                text = state.addressText,
                isSecure = activeTab?.isSecure == true,
                isLoading = activeTab?.isLoading == true,
                isBookmarked = state.isBookmarked,
                progress = activeTab?.progress ?: 0,
                suggestions = state.suggestions,
                onTextChange = onAddressChange,
                onSuggestionClick = onNavigate,
                onSubmit = {
                    if (state.addressText.isNotBlank()) onNavigate(state.addressText)
                },
                onReloadOrStop = onReloadOrStop,
                onToggleBookmark = onToggleBookmark,
                dataSaver = state.dataSaver,
                onDataSaverClick = onOpenSettings,
            )
        },
        bottomBar = {
            // Reading is full-screen: no navigation chrome competing with text.
            if (state.readerArticle != null || state.isDownloadsVisible || state.isPrivateLocked) {
                return@Scaffold
            }
            if (isWide) return@Scaffold
            BrowserBottomBar(
                canGoBack = activeTab?.canGoBack == true,
                canGoForward = activeTab?.canGoForward == true,
                tabCount = state.tabs.size,
                onBack = onBack,
                onForward = onForward,
                onHome = onHome,
                isOnHome = state.isHomeVisible,
                onOpenTabs = onOpenTabs,
                onOpenMenu = onOpenMenu,
            )
        },
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        ) {
            // GeckoView is an embedded Android view: it always draws above
            // Compose content, so it must not exist while the home screen
            // shows — otherwise it covers the home screen completely.
            // The error screen is Compose content too, so the view is dropped
            // while it is shown.
            if (state.hasActiveContent &&
                state.loadErrorUrl == null &&
                !state.isDownloadsVisible &&
                !state.isPrivateLocked
            ) {
                viewport(state.activeTabId, Modifier.fillMaxSize())
            }

            state.readerArticle?.let { article ->
                ReaderScreen(
                    article = article,
                    host = state.activeTab?.host.orEmpty(),
                    onClose = onCloseReader,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (state.isHomeVisible) {
                HomeScreen(
                    recent = state.recentHistory,
                    engines = engines,
                    selectedEngine = searchEngine,
                    onSelectEngine = onSelectSearchEngine,
                    onNavigate = onNavigate,
                    crashReport = state.crashReport,
                    onDismissCrash = onDismissCrashReport,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            state.loadErrorUrl?.let { failedUrl ->
                LoadErrorScreen(
                    url = failedUrl,
                    onRetry = onRetryLoad,
                    onDismiss = onDismissLoadError,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (state.isPrivateLocked) {
                PrivateLockScreen(
                    onUnlock = onRequestUnlock,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (state.isDownloadsVisible) {
                DownloadsScreen(
                    entries = state.downloads,
                    onClose = onCloseDownloads,
                    onOpen = onOpenDownload,
                    onCancel = onCancelDownload,
                    onRemove = onRemoveDownload,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        if (isWide && state.readerArticle == null && !state.isDownloadsVisible) {
            BrowserRail(
                canGoBack = activeTab?.canGoBack == true,
                canGoForward = activeTab?.canGoForward == true,
                tabCount = state.tabs.size,
                isOnHome = state.isHomeVisible,
                onBack = onBack,
                onForward = onForward,
                onHome = onHome,
                onOpenTabs = onOpenTabs,
                onOpenMenu = onOpenMenu,
            )
        }
        }
    }
    }

    if (state.isTabsSheetVisible) {
        TabsSheet(
            tabs = state.tabs,
            activeTabId = state.activeTabId,
            onSelect = onSelectTab,
            onClose = onCloseTab,
            onNewTab = onNewTab,
            onCloseAll = onCloseAll,
            onDismiss = onDismissTabs,
        )
    }

    state.permissionRequest?.let { request ->
        PermissionDialog(request = request, onDecision = onPermissionDecision)
    }

    if (state.isCollectionsDialogVisible) {
        CollectionsDialog(
            collections = state.collections,
            newCollectionName = state.newCollectionName,
            onNameChange = onNewCollectionName,
            onSaveExisting = onSaveToCollection,
            onCreateAndSave = onCreateCollection,
            onDismiss = onDismissCollections,
        )
    }

    if (protectionSheetVisible) {
        ProtectionSheet(
            blockedCount = activeTab?.blockedCount ?: 0,
            host = activeTab?.host.orEmpty(),
            adBlockingEnabled = state.adBlockingEnabled,
            onDismiss = { protectionSheetVisible = false },
        )
    }

    if (state.isMenuVisible) {
        BrowserMenu(
            onDismiss = onDismissMenu,
            onHome = {
                onDismissMenu()
                onHome()
            },
            onNewPrivateTab = { onNewTab(true) },
            isDesktopMode = activeTab?.isDesktopMode == true,
            onToggleDesktopMode = {
                onDismissMenu()
                onToggleDesktopMode()
            },
            onOpenDownloads = {
                onDismissMenu()
                onOpenDownloads()
            },
            onOpenProtection = {
                onDismissMenu()
                protectionSheetVisible = true
            },
            blockedCount = activeTab?.blockedCount ?: 0,
            onCopyLink = {
                onDismissMenu()
                onCopyLink()
            },
            onOpenCollections = {
                onDismissMenu()
                onOpenCollections()
            },
            onOpenReader = {
                onDismissMenu()
                onOpenReader()
            },
            canSaveToCollection = activeTab?.isPrivate != true,
            onShare = {
                onDismissMenu()
                onShare()
            },
            onOpenInApp = if (PinnedSite.canPin(activeTab?.url)) {
                {
                    onDismissMenu()
                    onOpenInApp()
                }
            } else {
                null
            },
            // Private tabs leave no trace on the home screen either.
            onAddToHome = if (activeTab?.isPrivate != true && PinnedSite.canPin(activeTab?.url)) {
                {
                    onDismissMenu()
                    onAddToHome()
                }
            } else {
                null
            },
            onOpenHistory = {
                onDismissMenu()
                onOpenHistory()
            },
            onOpenBookmarks = {
                onDismissMenu()
                onOpenBookmarks()
            },
            onOpenCollectionsList = {
                onDismissMenu()
                onOpenCollectionsList()
            },
            onOpenSettings = {
                onDismissMenu()
                onOpenSettings()
            },
        )
    }
}

@Composable
private fun PermissionDialog(
    request: PermissionRequest,
    onDecision: (Boolean, Boolean) -> Unit,
) {
    val permissionLabel = stringResource(
        when (request.permission) {
            SitePermission.LOCATION -> R.string.browser_permission_location
            SitePermission.NOTIFICATIONS -> R.string.browser_permission_notifications
        },
    )
    // Remembering is on by default, as in every mainstream browser; the point
    // is that the choice is visible and revocable, not that it is hidden.
    var remember by remember(request.host, request.permission) { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = { onDecision(false, false) },
        title = { Text(stringResource(R.string.browser_permission_title)) },
        text = {
            Column {
                Text(
                    stringResource(
                        R.string.browser_permission_message,
                        request.host,
                        permissionLabel,
                    ),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { remember = !remember },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = remember, onCheckedChange = { remember = it })
                    Text(
                        text = stringResource(R.string.browser_permission_remember, request.host),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onDecision(true, remember) }) {
                Text(stringResource(R.string.browser_permission_allow))
            }
        },
        dismissButton = {
            TextButton(onClick = { onDecision(false, remember) }) {
                Text(stringResource(R.string.browser_permission_deny))
            }
        },
    )
}

@Composable
private fun BrowserBottomBar(
    canGoBack: Boolean,
    canGoForward: Boolean,
    tabCount: Int,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    isOnHome: Boolean,
    onOpenTabs: () -> Unit,
    onOpenMenu: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val palette = SigmaThemeColors

    Surface(color = palette.barSurface) {
        Column {
            HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.7f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(58.dp)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                BarAction(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.browser_back),
                    enabled = canGoBack,
                    onClick = onBack,
                )
                BarAction(
                    icon = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = stringResource(R.string.browser_forward),
                    enabled = canGoForward,
                    onClick = onForward,
                )
                BarAction(
                    icon = Icons.Default.Home,
                    contentDescription = stringResource(R.string.browser_home),
                    enabled = !isOnHome,
                    onClick = onHome,
                )

                // Tab counter, the way desktop-class browsers show it: the
                // number itself is the button.
                val tabsLabel = stringResource(R.string.browser_tabs_count, tabCount)
                Surface(
                    onClick = onOpenTabs,
                    // One node for TalkBack: "التبويبات · 3", not "3" on its own.
                    modifier = Modifier.semantics { contentDescription = tabsLabel },
                    shape = RoundedCornerShape(12.dp),
                    color = if (tabCount > 1) colors.primaryContainer else palette.chipSurface,
                    border = BorderStroke(
                        1.dp,
                        if (tabCount > 1) colors.primary.copy(alpha = 0.35f) else palette.cardBorder,
                    ),
                ) {
                    Box(
                        modifier = Modifier.size(width = 48.dp, height = 44.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = tabCount.toString(),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (tabCount > 1) colors.onPrimaryContainer else colors.onSurfaceVariant,
                            modifier = Modifier.clearAndSetSemantics {},
                        )
                    }
                }

                BarAction(
                    icon = Icons.Default.MoreVert,
                    contentDescription = stringResource(R.string.browser_menu),
                    enabled = true,
                    onClick = onOpenMenu,
                )
            }
        }
    }
}

/**
 * Tablet / foldable navigation: the same five actions as the bottom bar, moved
 * to the side where a wide window has room and the thumb does not.
 */
@Composable
private fun BrowserRail(
    canGoBack: Boolean,
    canGoForward: Boolean,
    tabCount: Int,
    isOnHome: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenMenu: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val palette = SigmaThemeColors
    val tabsLabel = stringResource(R.string.browser_tabs_count, tabCount)

    Surface(
        color = palette.barSurface,
        modifier = Modifier
            .width(AdaptiveLayout.RAIL_WIDTH_DP.dp)
            .fillMaxHeight(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .navigationBarsPadding()
                .padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            BarAction(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.browser_back),
                enabled = canGoBack,
                onClick = onBack,
            )
            BarAction(
                icon = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = stringResource(R.string.browser_forward),
                enabled = canGoForward,
                onClick = onForward,
            )
            BarAction(
                icon = Icons.Default.Home,
                contentDescription = stringResource(R.string.browser_home),
                enabled = !isOnHome,
                onClick = onHome,
            )

            Spacer(Modifier.weight(1f))

            Surface(
                onClick = onOpenTabs,
                modifier = Modifier.semantics { contentDescription = tabsLabel },
                shape = RoundedCornerShape(12.dp),
                color = if (tabCount > 1) colors.primaryContainer else palette.chipSurface,
                border = BorderStroke(
                    1.dp,
                    if (tabCount > 1) colors.primary.copy(alpha = 0.35f) else palette.cardBorder,
                ),
            ) {
                Box(
                    modifier = Modifier.size(44.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tabCount.toString(),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (tabCount > 1) {
                            colors.onPrimaryContainer
                        } else {
                            colors.onSurfaceVariant
                        },
                        modifier = Modifier.clearAndSetSemantics {},
                    )
                }
            }

            BarAction(
                icon = Icons.Default.MoreVert,
                contentDescription = stringResource(R.string.browser_menu),
                enabled = true,
                onClick = onOpenMenu,
            )
        }
    }
}

@Composable
private fun BarAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(48.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(22.dp),
            tint = if (enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
            },
        )
    }
}
