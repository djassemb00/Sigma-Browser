package app.sigma.feature.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.sigma.designsystem.theme.SigmaThemeColors

/**
 * What the engine actually blocked on this page.
 *
 * The number comes from the engine's tracking protection, not from a counter we
 * invent: a browser that shows "12 trackers blocked" without being able to point
 * at them is lying. The sheet is equally explicit about what it is *not*: our
 * own ad list runs as a separate layer and is not counted here.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProtectionSheet(
    blockedCount: Int,
    host: String,
    adBlockingEnabled: Boolean,
    onDismiss: () -> Unit,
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
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 18.dp),
        ) {
            Text(
                text = stringResource(R.string.browser_protection_title),
                style = MaterialTheme.typography.titleLarge,
                color = colors.onBackground,
                modifier = Modifier.semantics { heading() },
            )
            if (host.isNotBlank()) {
                Text(
                    text = host,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(18.dp))

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = if (blockedCount > 0) colors.primaryContainer else palette.cardSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, palette.cardBorder),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = blockedCount.toString(),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = if (blockedCount > 0) colors.onPrimaryContainer else colors.onSurface,
                    )
                    Text(
                        text = stringResource(
                            if (blockedCount > 0) {
                                R.string.browser_protection_count
                            } else {
                                R.string.browser_protection_zero
                            },
                            blockedCount,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            NoteRow(stringResource(R.string.browser_protection_note_local))
            Spacer(Modifier.height(12.dp))
            NoteRow(
                stringResource(
                    if (adBlockingEnabled) {
                        R.string.browser_protection_note_layers
                    } else {
                        R.string.browser_protection_blocker_off
                    },
                ),
            )

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = palette.cardBorder)
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.browser_protection_close))
            }
        }
    }
}

@Composable
private fun NoteRow(text: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.Start,
    ) {
        Surface(shape = CircleShape, color = colors.primary.copy(alpha = 0.12f)) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                modifier = Modifier
                    .padding(6.dp)
                    .size(14.dp),
                tint = colors.primary,
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
    }
}
