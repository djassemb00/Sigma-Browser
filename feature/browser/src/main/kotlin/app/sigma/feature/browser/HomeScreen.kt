package app.sigma.feature.browser

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.sigma.data.HistoryEntry
import app.sigma.data.SearchEngine
import app.sigma.designsystem.theme.SigmaThemeColors
import app.sigma.designsystem.theme.SiteAvatar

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
 * The three things a browser start page must answer instantly: where am I
 * going (one search field), where do I usually go (shortcuts), and what did I
 * leave open (recent visits). Everything else is decoration, so the screen
 * carries a single accent colour and no clutter.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun HomeScreen(
    recent: List<HistoryEntry>,
    engines: List<SearchEngine>,
    selectedEngine: SearchEngine,
    onSelectEngine: (SearchEngine) -> Unit,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    var engineMenuOpen by remember { mutableStateOf(false) }

    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val palette = SigmaThemeColors
    val colors = MaterialTheme.colorScheme

    val submit: (String) -> Unit = { value ->
        val trimmed = value.trim()
        if (trimmed.isNotEmpty()) {
            onNavigate(trimmed)
            query = ""
            keyboard?.hide()
            focusManager.clearFocus()
        }
    }

    val heroBrush = Brush.verticalGradient(
        colors = listOf(palette.heroTop, colors.background),
        startY = 0f,
        endY = 1200f,
    )

    Surface(modifier = modifier.fillMaxSize(), color = colors.background) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(heroBrush),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(top = 18.dp, bottom = 28.dp),
            ) {
                BrandRow()
                Spacer(Modifier.height(26.dp))

                Text(
                    text = stringResource(R.string.browser_home_greeting),
                    style = MaterialTheme.typography.displaySmall,
                    color = colors.onBackground,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.browser_home_tagline),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(20.dp))

                SearchCard(
                    query = query,
                    onQueryChange = { query = it },
                    engine = selectedEngine,
                    engines = engines,
                    engineMenuOpen = engineMenuOpen,
                    onEngineMenuOpenChange = { engineMenuOpen = it },
                    onSelectEngine = onSelectEngine,
                    onSubmit = { submit(query) },
                )

                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.browser_search_switch_hint),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier.padding(start = 6.dp),
                )

                Spacer(Modifier.height(28.dp))
                SectionHeader(stringResource(R.string.browser_speed_dial))
                Spacer(Modifier.height(14.dp))
                ShortcutGrid(onNavigate = onNavigate)

                if (recent.isNotEmpty()) {
                    Spacer(Modifier.height(28.dp))
                    SectionHeader(stringResource(R.string.browser_recent))
                    Spacer(Modifier.height(10.dp))
                    RecentCard(recent = recent, onNavigate = onNavigate)
                }

                Spacer(Modifier.height(26.dp))
                PrivacyNote()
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
                .size(46.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(
                    Brush.linearGradient(
                        listOf(colors.primary, palette.success),
                    ),
                ),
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
            )
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = colors.primaryContainer.copy(alpha = 0.85f),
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
    query: String,
    onQueryChange: (String) -> Unit,
    engine: SearchEngine,
    engines: List<SearchEngine>,
    engineMenuOpen: Boolean,
    onEngineMenuOpenChange: (Boolean) -> Unit,
    onSelectEngine: (SearchEngine) -> Unit,
    onSubmit: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val palette = SigmaThemeColors

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = palette.cardSurface,
        border = BorderStroke(1.dp, palette.cardBorder),
        shadowElevation = 8.dp,
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = colors.primary,
                )
                Spacer(Modifier.width(10.dp))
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
                        onValueChange = onQueryChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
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
                if (query.isNotBlank()) {
                    Spacer(Modifier.width(8.dp))
                    FilledIconButton(
                        onClick = onSubmit,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = stringResource(R.string.browser_search_hint),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    Surface(
                        onClick = { onEngineMenuOpenChange(true) },
                        shape = RoundedCornerShape(50),
                        color = colors.primaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = engine.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onPrimaryContainer,
                            )
                            Spacer(Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.browser_engine_change),
                                modifier = Modifier.size(16.dp),
                                tint = colors.onPrimaryContainer,
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = engineMenuOpen,
                        onDismissRequest = { onEngineMenuOpenChange(false) },
                    ) {
                        engines.forEach { candidate ->
                            DropdownMenuItem(
                                text = { Text(candidate.displayName) },
                                onClick = {
                                    onSelectEngine(candidate)
                                    onEngineMenuOpenChange(false)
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
                    text = stringResource(R.string.browser_search_via, engine.displayName),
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
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        shortcuts.chunked(4).forEach { rowItems ->
            Row(modifier = Modifier.fillMaxWidth()) {
                rowItems.forEach { shortcut ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onNavigate(shortcut.url) }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        SiteAvatar(
                            url = shortcut.url,
                            size = 52.dp,
                            cornerRadius = 18.dp,
                            textStyle = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(Modifier.height(7.dp))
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigate(entry.url) }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SiteAvatar(url = entry.url, size = 34.dp, cornerRadius = 11.dp)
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
                        tint = colors.onSurfaceVariant.copy(alpha = 0.6f),
                    )
                }
                if (index != recent.lastIndex) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 60.dp, end = 14.dp)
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
    )
}
