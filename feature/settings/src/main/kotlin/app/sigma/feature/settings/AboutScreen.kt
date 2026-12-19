package app.sigma.feature.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import app.sigma.designsystem.AdaptiveLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "About" screen: version, privacy summary, licenses, and the real contact
 * channels.
 *
 * Nothing here is decorative. The privacy paragraphs match what the code does
 * (no account, no server, no analytics, INTERNET the only permission); the
 * license list is what the APK actually contains; the contact rows open the
 * repository's issue tracker because that is the channel that exists.
 */
@Composable
fun AboutScreen(
    versionName: String,
    versionCode: Int,
    /** True in the `lite` flavor: the update check then offers the lite APK. */
    isLite: Boolean,
    /** `Build.SUPPORTED_ABIS`: which Gecko APK this phone can actually install. */
    deviceAbis: List<String>,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var privacyVisible by remember { mutableStateOf(false) }
    var licensesVisible by remember { mutableStateOf(false) }
    var licenseText by remember { mutableStateOf<AboutComponent?>(null) }
    val openFailed = stringResource(R.string.about_open_failed)

    val openLink: (String) -> Unit = { url ->
        val opened = runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.isSuccess
        if (!opened) {
            // No browser installed to show the source: say so instead of a tap
            // that silently does nothing.
            Toast.makeText(context, openFailed, Toast.LENGTH_SHORT).show()
        }
    }

    // Update check: one request, only when the user presses the row. The
    // result is kept on screen until dismissed so the version can be read and
    // quoted, and nothing is stored or repeated in the background.
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<UpdateStatus?>(null) }
    val checkForUpdate: () -> Unit = {
        if (!checking) {
            updateResult = null
            checking = true
            scope.launch {
                val release = withContext(Dispatchers.IO) {
                    runCatching { GitHubUpdateSource.fetchLatest("SigmaWeb/$versionName") }
                        .getOrNull()
                }
                updateResult = if (release == null) {
                    UpdateStatus.Unknown(UpdateStatus.Reason.NETWORK)
                } else {
                    UpdateCheck.evaluate(
                        current = versionName,
                        latestTag = release.tagName,
                        assetUrls = release.assets,
                        isLite = isLite,
                        deviceAbis = deviceAbis,
                        // The page for that exact release, used only when the
                        // release ships no APK this phone can install.
                        releasePageUrl = release.htmlUrl,
                    )
                }
                checking = false
            }
        }
    }

    Scaffold(contentWindowInsets = WindowInsets(0, 0, 0, 0)) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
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
                        text = stringResource(R.string.about_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                }

                Text(
                    text = stringResource(R.string.about_app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
                Text(
                    text = stringResource(
                        R.string.about_build,
                        versionName,
                        versionCode,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                Text(
                    text = stringResource(R.string.about_tagline),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                SectionHeader(stringResource(R.string.about_section_legal))
                AboutRow(
                    icon = Icons.Default.Lock,
                    label = stringResource(R.string.about_privacy),
                    subtitle = stringResource(R.string.about_privacy_hint),
                    onClick = { privacyVisible = true },
                )
                AboutRow(
                    icon = Icons.Default.Star,
                    label = stringResource(R.string.about_licenses),
                    subtitle = stringResource(R.string.about_licenses_hint),
                    onClick = { licensesVisible = true },
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                SectionHeader(stringResource(R.string.about_section_contact))
                AboutRow(
                    icon = Icons.Default.Share,
                    label = stringResource(R.string.about_contact),
                    subtitle = stringResource(R.string.about_contact_hint),
                    onClick = { openLink(AboutInfo.ISSUES_URL) },
                )
                AboutRow(
                    icon = Icons.Default.Info,
                    label = stringResource(R.string.about_security),
                    subtitle = AboutInfo.SECURITY_URL.removePrefix("https://github.com/"),
                    onClick = { openLink(AboutInfo.SECURITY_URL) },
                )
                AboutRow(
                    icon = Icons.Default.Info,
                    label = stringResource(R.string.about_source),
                    subtitle = AboutInfo.SOURCE_URL.removePrefix("https://"),
                    onClick = { openLink(AboutInfo.SOURCE_URL) },
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                SectionHeader(stringResource(R.string.about_section_update))
                AboutRow(
                    icon = Icons.Default.Refresh,
                    label = stringResource(R.string.about_update),
                    subtitle = if (checking) {
                        stringResource(R.string.about_update_checking)
                    } else {
                        stringResource(R.string.about_update_hint)
                    },
                    onClick = checkForUpdate,
                )
                Text(
                    text = stringResource(R.string.about_update_note),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )

                Spacer(Modifier.height(32.dp))
            }
        }
    }

    if (privacyVisible) {
        AlertDialog(
            onDismissRequest = { privacyVisible = false },
            title = { Text(stringResource(R.string.about_privacy_title)) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = stringResource(R.string.about_privacy_body),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { privacyVisible = false }) {
                    Text(stringResource(R.string.about_close))
                }
            },
        )
    }

    if (licensesVisible) {
        AlertDialog(
            onDismissRequest = { licensesVisible = false },
            title = { Text(stringResource(R.string.about_licenses_title)) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    AboutInfo.components.forEach { component ->
                        val readable = component.licenseText != null || component.linkUrl != null
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = readable) {
                                    val text = component.licenseText
                                    if (text != null) {
                                        licenseText = component
                                    } else {
                                        // Too long to ship inside the APK, so it
                                        // opens where it is published.
                                        component.linkUrl?.let(openLink)
                                    }
                                }
                                .padding(vertical = 8.dp),
                        ) {
                            Text(
                                text = component.name,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = "${component.license} · ${stringResource(component.noteRes)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (readable) {
                                Text(
                                    text = stringResource(R.string.about_license_open),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { licensesVisible = false }) {
                    Text(stringResource(R.string.about_close))
                }
            },
        )
    }

    val shownLicense = licenseText
    if (shownLicense?.licenseText != null) {
        AlertDialog(
            onDismissRequest = { licenseText = null },
            title = { Text(shownLicense.name) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = shownLicense.licenseText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { licenseText = null }) {
                    Text(stringResource(R.string.about_close))
                }
            },
        )
    }

    val shownUpdate = updateResult
    if (shownUpdate != null) {
        val body = when (shownUpdate) {
            is UpdateStatus.UpToDate -> stringResource(
                R.string.about_update_uptodate_body,
                shownUpdate.current,
            )

            is UpdateStatus.Available -> stringResource(
                R.string.about_update_available_body,
                shownUpdate.current,
                shownUpdate.latest,
            )

            is UpdateStatus.Unknown -> when (shownUpdate.reason) {
                UpdateStatus.Reason.NETWORK -> stringResource(R.string.about_update_failed_network)
                UpdateStatus.Reason.UNREADABLE_VERSION ->
                    stringResource(R.string.about_update_failed_version)
            }
        }
        AlertDialog(
            onDismissRequest = { updateResult = null },
            title = {
                Text(
                    text = when (shownUpdate) {
                        is UpdateStatus.UpToDate -> stringResource(R.string.about_update_uptodate_title)
                        is UpdateStatus.Available -> stringResource(R.string.about_update_available_title)
                        is UpdateStatus.Unknown -> stringResource(R.string.about_update_failed_title)
                    },
                )
            },
            text = { Text(text = body, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                if (shownUpdate is UpdateStatus.Available) {
                    TextButton(
                        onClick = {
                            updateResult = null
                            openLink(shownUpdate.apkUrl ?: shownUpdate.releasePageUrl)
                        },
                    ) {
                        Text(stringResource(R.string.about_update_download))
                    }
                }
                TextButton(onClick = { updateResult = null }) {
                    Text(stringResource(R.string.about_close))
                }
            },
        )
    }
}

@Composable
private fun AboutRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    subtitle: String?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null)
        Column(modifier = Modifier.padding(start = 16.dp)) {
            Text(text = label, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 4.dp),
    )
}
