package app.sigma.feature.browser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.sigma.designsystem.theme.SigmaThemeColors
import app.sigma.designsystem.theme.SiteAvatar

/**
 * Unified address + search bar.
 *
 * Reads as a page identity (site initial, lock, progress) rather than a text
 * box, which is what makes a browser feel trustworthy: the user can tell where
 * they are before reading a single character of the URL.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun AddressBar(
    text: String,
    isSecure: Boolean,
    isLoading: Boolean,
    isBookmarked: Boolean,
    progress: Int,
    suggestions: List<String>,
    onTextChange: (String) -> Unit,
    onSuggestionClick: (String) -> Unit,
    onSubmit: () -> Unit,
    onReloadOrStop: () -> Unit,
    onToggleBookmark: () -> Unit,
    dataSaver: Boolean = false,
    onDataSaverClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    val palette = SigmaThemeColors
    // TalkBack reads the field as "address and search", not as a bare edit box.
    val addressLabel = stringResource(R.string.browser_address_hint)

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = palette.barSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp),
                    shape = RoundedCornerShape(23.dp),
                    color = palette.chipSurface,
                    border = BorderStroke(1.dp, palette.cardBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (text.startsWith("http")) {
                            SiteAvatar(
                                url = text,
                                size = 22.dp,
                                cornerRadius = 8.dp,
                                textStyle = MaterialTheme.typography.labelSmall,
                            )
                        } else {
                            Icon(
                                imageVector = if (isSecure) Icons.Default.Lock else Icons.Default.Search,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                                tint = if (isSecure) colors.primary else colors.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(9.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (text.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.browser_address_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = text,
                                onValueChange = onTextChange,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics {
                                        contentDescription = addressLabel
                                    },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = colors.onSurface,
                                ),
                                cursorBrush = SolidColor(colors.primary),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = ImeAction.Go,
                                ),
                                keyboardActions = KeyboardActions(
                                    onGo = {
                                        onSubmit()
                                        keyboard?.hide()
                                        focusManager.clearFocus()
                                    },
                                ),
                            )
                        }
                    }
                }

                IconButton(onClick = onToggleBookmark, enabled = text.isNotBlank()) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = stringResource(
                            if (isBookmarked) {
                                R.string.browser_bookmark_remove
                            } else {
                                R.string.browser_bookmark_add
                            },
                        ),
                        modifier = Modifier.size(21.dp),
                        tint = if (isBookmarked) colors.primary else colors.onSurfaceVariant,
                    )
                }

                IconButton(onClick = onReloadOrStop) {
                    Icon(
                        imageVector = if (isLoading) Icons.Default.Close else Icons.Default.Refresh,
                        contentDescription = stringResource(
                            if (isLoading) R.string.browser_stop else R.string.browser_reload,
                        ),
                        modifier = Modifier.size(20.dp),
                        tint = colors.onSurfaceVariant,
                    )
                }
            }

            if (dataSaver) {
                // Always visible, never a toast: a browser that silently drops
                // images looks broken unless it says so. The tap area is 48 dp
                // even though the chip itself is small.
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button, onClick = onDataSaverClick),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.primary.copy(alpha = 0.12f),
                    ) {
                        Text(
                            text = stringResource(R.string.browser_data_saver_chip),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = suggestions.isNotEmpty(),
                enter = fadeIn(tween(150)) + expandVertically(tween(180)),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(150)),
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = palette.cardSurface,
                    border = BorderStroke(1.dp, palette.cardBorder),
                    shadowElevation = 6.dp,
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        suggestions.forEach { suggestion ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .semantics(mergeDescendants = true) {}
                                    .clickable(
                                        role = Role.Button,
                                        onClick = { onSuggestionClick(suggestion) },
                                    )
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SiteAvatar(
                                    url = suggestion,
                                    size = 26.dp,
                                    cornerRadius = 9.dp,
                                    textStyle = MaterialTheme.typography.labelSmall,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = suggestion,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            val animatedProgress by animateFloatAsState(
                targetValue = (progress / 100f).coerceIn(0f, 1f),
                animationSpec = tween(220),
                label = "loadProgress",
            )
            if (isLoading) {
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(50)),
                    color = colors.primary,
                    trackColor = palette.chipSurface,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
            }
        }
    }
}
