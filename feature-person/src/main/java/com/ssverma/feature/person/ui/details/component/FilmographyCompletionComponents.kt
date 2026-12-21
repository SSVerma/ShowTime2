package com.ssverma.feature.person.ui.details.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ssverma.core.ui.theme.spacing
import com.ssverma.feature.person.R
import com.ssverma.feature.person.ui.details.MediaTypeCompletionUiModel
import com.ssverma.shared.domain.model.MediaType
import com.ssverma.shared.domain.model.person.FilmographyCompletionBadge

@Composable
internal fun CompletionHeaderRow(stats: MediaTypeCompletionUiModel) {
    val titleResId = when {
        stats.isComplete -> R.string.filmography_complete_title
        stats.mediaType == MediaType.Tv -> R.string.filmography_tv_progress_title
        else -> R.string.filmography_movie_progress_title
    }

    val headerIcon = resolveHeaderIcon(stats.badge)
    val iconContainerColor = if (stats.isComplete) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            shape = CircleShape,
            color = iconContainerColor,
            modifier = Modifier.size(HeaderIconContainerSize)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = headerIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(HeaderIconSize)
                )
            }
        }

        Spacer(modifier = Modifier.width(MaterialTheme.spacing.smallMedium))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(id = titleResId),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            val badgeLabelResId = resolveBadgeLabelResId(stats.badge)
            if (badgeLabelResId != null) {
                Spacer(modifier = Modifier.height(BadgeTopSpacing))
                Text(
                    text = stringResource(id = badgeLabelResId),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (stats.hasReleasedTitles) {
            val percentLabel = if (stats.watchedReleasedCount > 0 && stats.progressPercent == 0) {
                stringResource(id = R.string.filmography_progress_under_one_percent)
            } else {
                stringResource(id = R.string.filmography_progress_percent, stats.progressPercent)
            }

            Surface(
                shape = CircleShape,
                color = if (stats.isComplete) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                }
            ) {
                Text(
                    text = percentLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (stats.isComplete) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.padding(
                        horizontal = MaterialTheme.spacing.smallMedium,
                        vertical = MaterialTheme.spacing.extraSmall
                    )
                )
            }
        }
    }
}

@Composable
internal fun CompletionProgressTrack(
    progressProvider: () -> Float,
    targetFraction: Float,
    modifier: Modifier = Modifier
) {
    val fillColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Box(
        modifier = modifier
            .height(ProgressTrackHeight)
            .clip(CircleShape)
            .background(trackColor)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = targetFraction,
                    range = 0f..1f
                )
            }
            .drawBehind {
                val fraction = progressProvider().coerceIn(0f, 1f)
                if (fraction > 0f) {
                    val cornerRadius = size.height / 2f
                    val drawnWidth = (size.width * fraction)
                        .coerceAtLeast(size.height)
                        .coerceAtMost(size.width)
                    drawRoundRect(
                        color = fillColor,
                        size = Size(
                            width = drawnWidth,
                            height = size.height
                        ),
                        cornerRadius = CornerRadius(x = cornerRadius, y = cornerRadius)
                    )
                }
            }
    )
}

@Composable
internal fun CompletionSummaryCaption(stats: MediaTypeCompletionUiModel) {
    val parts = buildList {
        if (stats.hasReleasedTitles) {
            val pluralResId = if (stats.mediaType == MediaType.Tv) {
                R.plurals.filmography_watched_tv_progress
            } else {
                R.plurals.filmography_watched_movies_progress
            }
            add(
                pluralStringResource(
                    id = pluralResId,
                    count = stats.totalReleasedCount,
                    stats.watchedReleasedCount,
                    stats.totalReleasedCount
                )
            )
        }

        if (stats.upcomingCount > 0) {
            add(
                pluralStringResource(
                    id = R.plurals.filmography_upcoming_count,
                    count = stats.upcomingCount,
                    stats.upcomingCount
                )
            )
        }

        if (stats.inWatchlistCount > 0 && !stats.isComplete) {
            add(
                pluralStringResource(
                    id = R.plurals.filmography_queued_count,
                    count = stats.inWatchlistCount,
                    stats.inWatchlistCount
                )
            )
        }
    }

    if (parts.isNotEmpty()) {
        Text(
            text = parts.joinToString(separator = "  \u2022  "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun resolveHeaderIcon(badge: FilmographyCompletionBadge): ImageVector {
    return when (badge) {
        FilmographyCompletionBadge.COMPLETIONIST -> Icons.Rounded.WorkspacePremium
        FilmographyCompletionBadge.SUPERFAN,
        FilmographyCompletionBadge.FAN -> Icons.Rounded.AutoAwesome

        FilmographyCompletionBadge.RISING,
        FilmographyCompletionBadge.NONE -> Icons.Rounded.Visibility
    }
}

private fun resolveBadgeLabelResId(badge: FilmographyCompletionBadge): Int? {
    return when (badge) {
        FilmographyCompletionBadge.COMPLETIONIST -> R.string.filmography_badge_completionist
        FilmographyCompletionBadge.SUPERFAN -> R.string.filmography_badge_superfan
        FilmographyCompletionBadge.FAN -> R.string.filmography_badge_fan
        FilmographyCompletionBadge.RISING -> R.string.filmography_badge_rising
        FilmographyCompletionBadge.NONE -> null
    }
}

private val HeaderIconContainerSize = 36.dp
private val HeaderIconSize = 18.dp
private val BadgeTopSpacing = 1.dp
private val ProgressTrackHeight = 8.dp
