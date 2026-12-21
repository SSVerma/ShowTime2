package com.ssverma.feature.person.ui.details.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.BookmarkRemove
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ssverma.core.ui.theme.spacing
import com.ssverma.feature.person.R
import com.ssverma.feature.person.ui.details.MediaTypeCompletionUiModel

@Composable
fun FilmographyCompletionCard(
    stats: MediaTypeCompletionUiModel,
    isBatchOperationInProgress: Boolean,
    onAddRemainingToWatchlist: () -> Unit,
    onRemoveQueuedFromWatchlist: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = stats.progressFraction,
        animationSpec = tween(
            durationMillis = ProgressAnimationDurationMillis,
            easing = FastOutSlowInEasing
        ),
        label = "FilmographyCompletionProgress"
    )

    val cardBorderColor = if (stats.isComplete) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    }

    Card(
        shape = RoundedCornerShape(CardCornerRadius),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(
            width = CardBorderWidth,
            color = cardBorderColor
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(MaterialTheme.spacing.medium)
        ) {
            CompletionHeaderRow(stats = stats)

            if (stats.hasReleasedTitles) {
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.smallMedium))
                CompletionProgressTrack(
                    progressProvider = { animatedProgress },
                    targetFraction = stats.progressFraction,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
            CompletionSummaryCaption(stats = stats)

            CompletionActionFooter(
                stats = stats,
                isBatchOperationInProgress = isBatchOperationInProgress,
                onAddRemainingToWatchlist = onAddRemainingToWatchlist,
                onRemoveQueuedFromWatchlist = onRemoveQueuedFromWatchlist
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompletionActionFooter(
    stats: MediaTypeCompletionUiModel,
    isBatchOperationInProgress: Boolean,
    onAddRemainingToWatchlist: () -> Unit,
    onRemoveQueuedFromWatchlist: () -> Unit
) {
    val hasPrimaryAction = stats.remainingToQueueCount > 0
    val hasRemoveAction = stats.inWatchlistCount > 0
    val showCompletedPill = !hasPrimaryAction && stats.isComplete
    val showAllQueuedPill = !hasPrimaryAction && !stats.isComplete && stats.hasReleasedTitles

    if (!hasPrimaryAction && !hasRemoveAction && !showCompletedPill && !showAllQueuedPill) {
        return
    }

    Spacer(modifier = Modifier.height(MaterialTheme.spacing.smallMedium))

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
        itemVerticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        when {
            hasPrimaryAction -> {
                FilledTonalButton(
                    onClick = onAddRemainingToWatchlist,
                    enabled = !isBatchOperationInProgress,
                    contentPadding = PaddingValues(
                        horizontal = MaterialTheme.spacing.medium,
                        vertical = MaterialTheme.spacing.small
                    ),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    modifier = Modifier.height(ActionButtonHeight)
                ) {
                    if (isBatchOperationInProgress) {
                        CircularProgressIndicator(
                            strokeWidth = ProgressIndicatorStrokeWidth,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(ActionIconSize)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = null,
                            modifier = Modifier.size(ActionIconSize)
                        )
                    }
                    Spacer(modifier = Modifier.width(MaterialTheme.spacing.small))
                    Text(
                        text = pluralStringResource(
                            id = R.plurals.filmography_add_remaining_to_watchlist,
                            count = stats.remainingToQueueCount,
                            stats.remainingToQueueCount
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            showCompletedPill -> {
                CompletionStatusPill(
                    icon = Icons.Rounded.Verified,
                    label = stringResource(id = R.string.filmography_all_released_watched),
                    isPositiveEmphasis = true
                )
            }

            showAllQueuedPill -> {
                CompletionStatusPill(
                    icon = Icons.Rounded.BookmarkAdded,
                    label = stringResource(id = R.string.filmography_all_unwatched_queued),
                    isPositiveEmphasis = false
                )
            }
        }

        if (hasRemoveAction) {
            TextButton(
                onClick = onRemoveQueuedFromWatchlist,
                enabled = !isBatchOperationInProgress,
                contentPadding = PaddingValues(
                    horizontal = MaterialTheme.spacing.smallMedium,
                    vertical = MaterialTheme.spacing.small
                ),
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.height(ActionButtonHeight)
            ) {
                Icon(
                    imageVector = Icons.Rounded.BookmarkRemove,
                    contentDescription = null,
                    modifier = Modifier.size(ActionIconSize)
                )
                Spacer(modifier = Modifier.width(MaterialTheme.spacing.extraSmall))
                Text(
                    text = pluralStringResource(
                        id = R.plurals.filmography_remove_from_watchlist,
                        count = stats.inWatchlistCount,
                        stats.inWatchlistCount
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CompletionStatusPill(
    icon: ImageVector,
    label: String,
    isPositiveEmphasis: Boolean
) {
    val containerColor = if (isPositiveEmphasis) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = if (isPositiveEmphasis) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = CircleShape,
        color = containerColor
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall + 2.dp),
            modifier = Modifier.padding(
                horizontal = MaterialTheme.spacing.smallMedium,
                vertical = MaterialTheme.spacing.extraSmall + 2.dp
            )
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(StatusPillIconSize)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private val CardCornerRadius = 18.dp
private val CardBorderWidth = 1.dp
private val ActionButtonHeight = 38.dp
private val ActionIconSize = 16.dp
private val StatusPillIconSize = 15.dp
private val ProgressIndicatorStrokeWidth = 2.dp
private const val ProgressAnimationDurationMillis = 550
