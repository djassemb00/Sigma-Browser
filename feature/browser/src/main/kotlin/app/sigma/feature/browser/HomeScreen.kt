package app.sigma.feature.browser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import app.sigma.data.HistoryEntry
import app.sigma.data.SearchEngine
import app.sigma.designsystem.AdaptiveLayout
import app.sigma.designsystem.theme.SigmaThemeColors
import app.sigma.designsystem.theme.rememberReduceMotion
import app.sigma.designsystem.theme.SiteAvatar
import app.sigma.designsystem.theme.pressScale

private data class Shortcut(val labelRes: Int, val url: String)

private val shortcuts = listOf(
    Shortcut(R.string.browser_quick_wikipedia, "https://ar.wikipedia.org"),
    Shortcut(R.string.browser_quick_youtube, "https://m.youtube.com"),
    Shortcut(R.string.browser_quick_aljazeera, "https://www.aljazeera.net"),
    Shortcut(R.string.browser_quick_github, "https://github.com"),
    Shortcut(R.string.browser_quick_x, "https://x.com"),
    Shortcut(R.string.browser_quick_reddit, "https://www.reddit.com"),
    Shortcut(R.string.browser_quick_stackoverflow, "https://stackoverflow.com"),
    Shortcut(R.string.browser_quick_maps, "https://maps.google.com"),
)

/**
 * New-tab page.
 *
 * Reading order is deliberate: identity (who am I using), intent (one field),
 * habit (shortcuts with real site icons), then memory (recent visits). Each
 * block fades in one after another, and every tappable tile answers the finger.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun HomeScreen(
    recent: List<HistoryEntry>,
    engines: List<SearchEngine>,
    selectedEngine: SearchEngine,
    onSelectEngine: (SearchEngine) -> Unit,
    onNavigate: (String) -> Unit,
    crashReport: String? = null,
    onDismissCrash: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    // No state is hoisted here on purpose: typing is confined to SearchCard, so
    // the shortcut grid and the recent list never recompose per keystroke.
    val palette = SigmaThemeColors
    val colors = MaterialTheme.colorScheme

    val heroBrush = Brush.verticalGradient(
        colors = listOf(palette.heroTop, colors.background),
        startY = 0f,
        endY = 1400f,
    )
    val glow = Brush.radialGradient(
        colors = listOf(palette.heroGlow.copy(alpha = 0.55f), Color.Transparent),
        radius = 620f,
    )

    Surface(modifier = modifier.fillMaxSize(), color = colors.background) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(heroBrush),
        ) {
            // Soft light source behind the wordmark; cheap to draw, adds depth.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .background(glow),
            )

            Column(
                modifier = Modifier
                    // Centred column on tablets: a search card stretched across
                    // 1280 dp looks like a mistake, not a design.
                    .widthIn(max = AdaptiveLayout.CONTENT_MAX_WIDTH_DP.dp)
                    .align(Alignment.TopCenter)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 20.dp)
                    .padding(top = 18.dp, bottom = 30.dp),
            ) {
                Reveal(0) { BrandRow() }

                if (crashReport != null) {
                    Spacer(Modifier.height(18.dp))
                    Reveal(30) { CrashBanner(report = crashReport, onDismiss = onDismissCrash) }
                }

                Spacer(Modifier.height(26.dp))

                Reveal(60) {
                    Column {
                        Text(
                            text = stringResource(R.string.browser_home_greeting),
                            style = MaterialTheme.typography.displaySmall,
                            color = colors.onBackground,
                            modifier = Modifier.semantics { heading() },
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.browser_home_tagline),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))

                Reveal(120) {
                    SearchCard(
                        engine = selectedEngine,
                        engines = engines,
                        onSelectEngine = onSelectEngine,
                        onNavigate = onNavigate,
                    )
                }

                Spacer(Modifier.height(28.dp))
                Reveal(180) {
                    Column {
                        SectionHeader(stringResource(R.string.browser_speed_dial))
                        Spacer(Modifier.height(16.dp))
                        ShortcutGrid(onNavigate = onNavigate)
                    }
                }

                if (recent.isNotEmpty()) {
                    Spacer(Modifier.height(28.dp))
                    Reveal(240) {
                        Column {
                            SectionHeader(stringResource(R.string.browser_recent))
                            Spacer(Modifier.height(12.dp))
                            RecentCard(recent = recent, onNavigate = onNavigate)
                        }
                    }
                }

                Spacer(Modifier.height(28.dp))
                Reveal(300) { PrivacyNote() }
            }
        }
    }
}

@Composable
private fun Reveal(delayMs: Int, content: @Composable () -> Unit) {
    // "Remove animations" in system settings wins over the choreography.
    if (rememberReduceMotion()) {
        content()
        return
    }
    val state = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = state,
        enter = fadeIn(animationSpec = tween(durationMillis = 420, delayMillis = delayMs)) +
            slideInVertically(
                animationSpec = tween(durationMillis = 420, delayMillis = delayMs),
            ) { height -> height / 14 },
    ) {
        content()
    }
}

/**
 * Shown once after a crash. The report is already redacted on disk; this card
 * lets the user copy it, and says plainly that nothing was uploaded.
 */
@Composable
private fun CrashBanner(report: String, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val copiedMessage = stringResource(R.string.browser_crash_copied)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.errorContainer,
        border = BorderStroke(1.dp, colors.error.copy(alpha = 0.35f)),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(
                text = stringResource(R.string.browser_crash_title),
                style = MaterialTheme.typography.titleSmall,
                color = colors.onErrorContainer,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.browser_crash_body),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onErrorContainer.copy(alpha = 0.85f),
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = {
                        context.getSystemService(ClipboardManager::class.java)
                            ?.setPrimaryClip(ClipData.newPlainText("crash", report))
                        Toast.makeText(context, copiedMessage, Toast.LENGTH_SHORT).show()
                    },
                ) {
                    Text(stringResource(R.string.browser_crash_copy))
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.browser_crash_dismiss))
                }
            }
        }
    }
}

@Composable
private fun BrandRow() {
    val colors = MaterialTheme.colorScheme
    val palette = SigmaThemeColors

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(colors.primary, palette.success))),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Σ",
                color = colors.onPrimary,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.browser_brand_name),
                style = MaterialTheme.typography.titleMedium,
                color = colors.onBackground,
            )
            Text(
                text = stringResource(R.string.browser_brand_subtitle),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Surface(
            shape = CircleShape,
            color = colors.primaryContainer.copy(alpha = 0.9f),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = colors.onPrimaryContainer,
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = stringResource(R.string.browser_privacy_pill),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onPrimaryContainer,
                )
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun SearchCard(
    engine: SearchEngine,
    engines: List<SearchEngine>,
    onSelectEngine: (SearchEngine) -> Unit,
    onNavigate: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val palette = SigmaThemeColors
    var focused by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var engineMenuOpen by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    // Trimmed, cleared and unfocused in one place, so the field never submits
    // the same text twice.
    val onSubmit: () -> Unit = {
        val trimmed = query.trim()
        if (trimmed.isNotEmpty()) {
            onNavigate(trimmed)
            query = ""
            keyboard?.hide()
            focusManager.clearFocus()
        }
    }
    val onClear: () -> Unit = { query = "" }

    val elevation by animateDpAsState(
        targetValue = if (focused) 16.dp else 8.dp,
        animationSpec = tween(220),
        label = "searchElevation",
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = palette.cardSurface,
        border = BorderStroke(
            width = if (focused) 1.5.dp else 1.dp,
            color = if (focused) colors.primary.copy(alpha = 0.6f) else palette.cardBorder,
        ),
        shadowElevation = elevation,
    ) {
        Column(modifier = Modifier.padding(start = 18.dp, end = 10.dp, top = 10.dp, bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    modifier = Modifier.size(21.dp),
                    tint = if (focused) colors.primary else colors.onSurfaceVariant,
                )
                Spacer(Modifier.width(11.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.browser_search_in, engine.displayName),
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                            .onFocusChanged { focused = it.isFocused },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                        cursorBrush = SolidColor(colors.primary),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Search,
                        ),
                        keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                    )
                }
                if (query.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.browser_cancel),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = onClear)
                            .padding(15.dp),
                        tint = colors.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(6.dp))
                }
                FilledIconButton(
                    onClick = onSubmit,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = stringResource(R.string.browser_search_hint),
                        modifier = Modifier.size(19.dp),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    Surface(
                        onClick = { engineMenuOpen = true },
                        shape = CircleShape,
                        color = colors.secondaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 11.dp, end = 7.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = engine.displayName,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onSecondaryContainer,
                            )
                            Spacer(Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.browser_engine_change),
                                modifier = Modifier.size(16.dp),
                                tint = colors.onSecondaryContainer,
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = engineMenuOpen,
                        onDismissRequest = { engineMenuOpen = false },
                    ) {
                        engines.forEach { candidate ->
                            DropdownMenuItem(
                                text = { Text(candidate.displayName) },
                                onClick = {
                                    onSelectEngine(candidate)
                                    engineMenuOpen = false
                                },
                                trailingIcon = {
                                    if (candidate == engine) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = colors.primary,
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.browser_search_switch_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ShortcutGrid(onNavigate: (String) -> Unit) {
    val haptics = LocalHapticFeedback.current

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        shortcuts.chunked(4).forEach { rowItems ->
            Row(modifier = Modifier.fillMaxWidth()) {
                rowItems.forEach { shortcut ->
                    val interaction = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .pressScale(interaction)
                            .clip(RoundedCornerShape(18.dp))
                            .semantics(mergeDescendants = true) {}
                            .clickable(
                                interactionSource = interaction,
                                indication = LocalIndication.current,
                                role = Role.Button,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onNavigate(shortcut.url)
                                },
                            )
                            .padding(vertical = 9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        SiteAvatar(
                            url = shortcut.url,
                            size = 56.dp,
                            cornerRadius = 19.dp,
                            textStyle = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(shortcut.labelRes),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                repeat(4 - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun RecentCard(recent: List<HistoryEntry>, onNavigate: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val palette = SigmaThemeColors

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = palette.cardSurface,
        border = BorderStroke(1.dp, palette.cardBorder),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            recent.forEachIndexed { index, entry ->
                val interaction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {}
                        .clickable(
                            interactionSource = interaction,
                            indication = LocalIndication.current,
                            role = Role.Button,
                            onClick = { onNavigate(entry.url) },
                        )
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SiteAvatar(url = entry.url, size = 36.dp, cornerRadius = 12.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.title.ifBlank { entry.url },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = entry.url,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = colors.onSurfaceVariant.copy(alpha = 0.55f),
                    )
                }
                if (index != recent.lastIndex) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 62.dp, end = 14.dp)
                            .height(1.dp)
                            .background(palette.cardBorder.copy(alpha = 0.7f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun PrivacyNote() {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Default.Lock,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = colors.primary,
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = stringResource(R.string.browser_privacy_note),
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.semantics { heading() },
    )
}
